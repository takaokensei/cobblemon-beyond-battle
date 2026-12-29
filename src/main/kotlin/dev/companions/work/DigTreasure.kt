package dev.companions.work

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.AttackMotion
import dev.companions.CarriedDrop
import dev.companions.Gesture
import dev.companions.PartnerOrder
import dev.companions.RangePolicy
import dev.companions.Turn
import dev.companions.action.ProtectionHook
import dev.companions.action.VanillaProtectionHook
import dev.companions.serverLevel
import java.util.Locale
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.commands.Commands
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.datafix.DataFixTypes
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.phys.Vec3

/**
 * Lets a Ground-type or good-nose partner sniff out a nearby natural soil spot,
 * dig with its paws, and bring back one small treasure find per Minecraft day.
 *
 * No blocks are altered. Work stays behind the two field-work switches and [ProtectionHook].
 * Canceling before the find leaves the daily quota untouched; canceling after the find
 * safely drops the real [ItemEntity] without losing or duplicating it.
 */
object DigTreasure {
    const val MIN_SPOT_DIST = 2.0
    const val SEARCH_RADIUS = 7
    const val WALK_MAX_TICKS = 140
    const val DIG_TICKS = 48
    const val RETURN_MAX_TICKS = 140
    private const val ARRIVE_SPOT_DIST = 2.5
    private const val ARRIVE_OWNER_DIST = 2.6

    /** Swappable only for automated protection checks. */
    @JvmField
    var protection: ProtectionHook = VanillaProtectionHook

    private enum class Phase { WALK, DIG, RETURN }

    private class DigTask(
        val owner: ServerPlayer,
        val actor: PokemonEntity,
        val spot: BlockPos,
        val groundState: BlockState,
        val blockId: String,
        val shape: String,
        var phase: Phase = Phase.WALK,
        var phaseTicks: Int = 0,
        var foundItem: ItemEntity? = null,
        var ended: Boolean = false,
    )

    private class DailyData : SavedData() {
        val lastDayByPokemon = mutableMapOf<UUID, Long>()

        override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
            val mapTag = CompoundTag()
            for ((id, day) in lastDayByPokemon) mapTag.putLong(id.toString(), day)
            tag.put("last_day", mapTag)
            return tag
        }

        fun pruneOld(currentDay: Long) {
            if (lastDayByPokemon.entries.removeIf { currentDay - it.value > 30L }) {
                setDirty()
            }
        }

        companion object {
            private val factory = Factory(::DailyData, { tag, _ ->
                DailyData().apply {
                    val mapTag = tag.getCompound("last_day")
                    for (key in mapTag.allKeys) {
                        runCatching { UUID.fromString(key) }.getOrNull()?.let { id ->
                            lastDayByPokemon[id] = mapTag.getLong(key)
                        }
                    }
                }
            }, DataFixTypes.LEVEL)

            fun of(world: ServerLevel): DailyData =
                world.dataStorage.computeIfAbsent(factory, "companions_dig_treasure")
        }
    }

    private sealed interface SpotResult {
        data class Found(val pos: BlockPos, val state: BlockState, val id: String) : SpotResult
        data object ProtectedOnly : SpotResult
        data object None : SpotResult
    }

    private val active = mutableMapOf<UUID, DigTask>()

    fun register() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(
                Commands.literal("companions").then(
                    Commands.literal("dig")
                        .executes { start(it.source.playerOrException) }
                        .then(Commands.literal("cancel").executes { cancel(it.source.playerOrException) }),
                ),
            )
        }
        ServerTickEvents.END_SERVER_TICK.register { _ ->
            val iter = active.entries.iterator()
            while (iter.hasNext()) {
                val (_, task) = iter.next()
                if (!tick(task)) iter.remove()
            }
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            stopForOwner(handler.player.uuid, notify = false)
        }
        CobblemonEvents.POKEMON_RECALL_PRE.subscribe { e ->
            active.values.firstOrNull { it.actor.pokemon.uuid == e.pokemon.uuid }?.let {
                stopTask(it, notifyKey = if (it.foundItem != null) "interrupted_dropped" else "interrupted")
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            active.values.forEach { cleanup(it) }
            active.clear()
        }
    }

    fun isActive(actor: PokemonEntity): Boolean =
        active.values.any { !it.ended && it.actor === actor }

    fun hasActive(owner: ServerPlayer): Boolean =
        active.values.any { !it.ended && it.owner.uuid == owner.uuid }

    /** Starts a treasure dig using an eligible sent-out partner (or the one named by [named]). */
    @JvmOverloads
    fun start(owner: ServerPlayer, named: String? = null): Int {
        if (!FieldSwitch.isOn(owner) && FieldSwitch.choose(owner, true) != 1) return 0
        val world = owner.serverLevel()
        val candidates = Cobblemon.storage.getParty(owner).mapNotNull { it.entity }
            .filter { it.isAlive && !it.isRemoved && it.level() === world }
        if (candidates.isEmpty()) {
            tell(owner, "no_partner")
            return 0
        }
        val scoped = if (named != null) {
            candidates.filter {
                it.pokemon.species.name.equals(named, ignoreCase = true) ||
                    it.pokemon.nickname?.string?.equals(named, ignoreCase = true) == true
            }.ifEmpty { candidates }
        } else {
            candidates
        }
        val eligible = scoped.filter(::isEligible)
        if (eligible.isEmpty()) {
            tell(owner, "not_eligible", scoped.first().displayName ?: scoped.first().name)
            return 0
        }
        val currentDay = DigPolicy.dayOf(world.dayTime)
        val daily = DailyData.of(world)
        daily.pruneOld(currentDay)
        val readyToday = eligible.filter { DigPolicy.canDigToday(daily.lastDayByPokemon[it.pokemon.uuid], currentDay) }
        if (readyToday.isEmpty()) {
            val first = eligible.minBy { it.distanceToSqr(owner) }
            playClip(first, setOf(Gesture.SHAKE), owner)
            tell(owner, "already_dug", first.displayName ?: first.name)
            return 0
        }
        val actor = readyToday.minByOrNull { it.distanceToSqr(owner) } ?: return 0
        if (actor.pokemon.uuid in active) {
            tell(owner, "busy")
            return 0
        }
        if (!PartnerOrder.ready(owner, actor) || actor.distanceTo(owner) > RangePolicy.PARTNER_CONTROL_RANGE) {
            tell(owner, "too_far")
            return 0
        }

        val spotResult = findDigSpot(world, owner, actor)
        when (spotResult) {
            is SpotResult.ProtectedOnly -> {
                playClip(actor, setOf(Gesture.SHAKE), owner)
                tell(owner, "protected")
                return 0
            }
            is SpotResult.None -> {
                playClip(actor, setOf(Gesture.SHAKE), owner)
                tell(owner, "no_spot")
                return 0
            }
            is SpotResult.Found -> {
                // Cancel any prior dig owned by this trainer so one partner digs at a time.
                stopForOwner(owner.uuid, notify = false)
                val shape = AttackMotion.body(actor.pokemon.species.name.lowercase(Locale.ROOT))
                val task = DigTask(
                    owner = owner,
                    actor = actor,
                    spot = spotResult.pos,
                    groundState = spotResult.state,
                    blockId = spotResult.id,
                    shape = shape,
                )
                active[actor.pokemon.uuid] = task
                val goal = Vec3(spotResult.pos.x + 0.5, spotResult.pos.y + 1.0, spotResult.pos.z + 0.5)
                actor.lookControl.setLookAt(goal.x, spotResult.pos.y + 0.8, goal.z)
                walkTo(actor, owner, goal)
                Turn.hold(actor, 36)
                playClip(actor, setOf(Gesture.CURIOUS), owner)
                world.playSound(null, actor.x, actor.y, actor.z, SoundEvents.SNIFFER_SNIFFING, SoundSource.NEUTRAL, 0.7f, 1.05f)
                world.sendParticles(ParticleTypes.CLOUD, actor.x, actor.eyeY - 0.1, actor.z, 4, 0.2, 0.08, 0.2, 0.01)
                trace("start actor=${actor.pokemon.species.name} spot=${spotResult.pos.toShortString()} dist=${"%.2f".format(actor.position().distanceTo(goal))}")
                tell(owner, "started", actor.displayName ?: actor.name)
                return 1
            }
        }
    }

    /** Cancels an active dig for [owner]. Before the find, the daily quota is preserved. */
    @JvmOverloads
    fun cancel(owner: ServerPlayer, notify: Boolean = true): Int {
        val tasks = active.values.filter { !it.ended && it.owner.uuid == owner.uuid }
        if (tasks.isEmpty()) {
            if (notify) tell(owner, "no_active")
            return 0
        }
        var droppedName: Component? = null
        var droppedActor: Component? = null
        var droppedCount = 0
        for (task in tasks) {
            val item = task.foundItem?.takeIf { !it.isRemoved }
            if (item != null && droppedName == null) {
                droppedName = item.item.hoverName.copy()
                droppedCount = item.item.count
                droppedActor = task.actor.displayName ?: task.actor.name
            }
            cleanup(task)
            active.remove(task.actor.pokemon.uuid)
        }
        if (notify) {
            if (droppedName != null && droppedActor != null) {
                tell(owner, "interrupted_dropped", droppedActor, droppedCount, droppedName)
            } else {
                tell(owner, "canceled")
            }
        }
        return 1
    }

    private fun stopForOwner(ownerId: UUID, notify: Boolean) {
        val tasks = active.values.filter { it.owner.uuid == ownerId }
        for (task in tasks) {
            stopTask(task, notifyKey = if (notify) { if (task.foundItem != null) "interrupted_dropped" else "interrupted" } else null)
        }
    }

    private fun stopTask(task: DigTask, notifyKey: String?) {
        val droppedStack = task.foundItem?.takeIf { !it.isRemoved }?.item?.copy()
        cleanup(task)
        active.remove(task.actor.pokemon.uuid)
        if (notifyKey != null && task.owner.isAlive && !task.owner.isRemoved) {
            if (droppedStack != null && notifyKey == "interrupted_dropped") {
                tell(task.owner, notifyKey, task.actor.displayName ?: task.actor.name, droppedStack.count, droppedStack.hoverName)
            } else {
                tell(task.owner, notifyKey)
            }
        }
    }

    private fun cleanup(task: DigTask) {
        if (task.ended) return
        task.ended = true
        stopWalk(task.actor)
        Turn.done(task.actor)
        val item = task.foundItem ?: return
        (item as CarriedDrop).companionsCarry(false)
        if (!item.isRemoved) {
            item.isNoGravity = false
            item.setPickUpDelay(10)
            item.hasImpulse = true
        }
    }

    private fun tick(task: DigTask): Boolean {
        if (task.ended) return false
        val owner = task.owner
        val actor = task.actor
        val world = owner.serverLevel()
        if (!owner.isAlive || owner.isRemoved || owner.level() !== world ||
            !actor.isAlive || actor.isRemoved || actor.level() !== world ||
            !PartnerOrder.ready(owner, actor) || actor.distanceTo(owner) > RangePolicy.PARTNER_CONTROL_RANGE ||
            !FieldSwitch.isOn(owner) || !FieldSwitch.allowed(owner)
        ) {
            trace("abort phase=${task.phase} tick=${task.phaseTicks} ready=${PartnerOrder.ready(owner, actor)} fieldOn=${FieldSwitch.isOn(owner)} fieldAllow=${FieldSwitch.allowed(owner)} dist=${"%.2f".format(actor.distanceTo(owner))}")
            val droppedStack = task.foundItem?.takeIf { !it.isRemoved }?.item?.copy()
            cleanup(task)
            if (owner.isAlive && !owner.isRemoved) {
                if (droppedStack != null) {
                    tell(owner, "interrupted_dropped", actor.displayName ?: actor.name, droppedStack.count, droppedStack.hoverName)
                } else {
                    tell(owner, "interrupted")
                }
            }
            return false
        }

        task.phaseTicks++
        return when (task.phase) {
            Phase.WALK -> tickWalk(task, world)
            Phase.DIG -> tickDig(task, world)
            Phase.RETURN -> tickReturn(task, world)
        }
    }

    private fun tickWalk(task: DigTask, world: ServerLevel): Boolean {
        val actor = task.actor
        val owner = task.owner
        val target = Vec3(task.spot.x + 0.5, task.spot.y + 1.0, task.spot.z + 0.5)
        if (!protection.canActAt(world, owner, task.spot, true)) {
            trace("walk protected spot=${task.spot.toShortString()}")
            cleanup(task)
            tell(owner, "protected")
            return false
        }
        val dist = actor.position().distanceTo(target)
        if (dist <= ARRIVE_SPOT_DIST) {
            stopWalk(actor)
            task.phase = Phase.DIG
            task.phaseTicks = 0
            facePoint(actor, target)
            trace("dig start actor=${actor.pokemon.species.name} spot=${task.spot.toShortString()} dist=${"%.2f".format(dist)}")
            tell(owner, "digging", actor.displayName ?: actor.name)
            return true
        }
        if (task.phaseTicks % 8 == 0) {
            walkTo(actor, owner, target)
        }
        if (task.phaseTicks >= WALK_MAX_TICKS) {
            trace("walk timeout actor=${actor.position()} target=$target dist=${"%.2f".format(dist)}")
            cleanup(task)
            tell(owner, "interrupted")
            return false
        }
        return true
    }

    private fun tickDig(task: DigTask, world: ServerLevel): Boolean {
        val actor = task.actor
        val owner = task.owner
        val center = Vec3(task.spot.x + 0.5, task.spot.y + 1.02, task.spot.z + 0.5)
        stopWalk(actor)
        facePoint(actor, center)
        actor.lookControl.setLookAt(center.x, task.spot.y + 0.4, center.z)

        // Reuse the repository's 4-shape contact lunge clip so every species visibly digs with its body.
        if (task.phaseTicks == 1 || task.phaseTicks == 17 || task.phaseTicks == 33) {
            val clip = "companions_body:animation.companions_body.${task.shape}_contact"
            Turn.hold(actor, 16)
            playClip(actor, setOf(clip), owner)
        }

        // Kick up matching soil/sand/gravel chunks and play the block's dig sound on each paw stroke.
        if (task.phaseTicks % 8 == 0) {
            val particle = BlockParticleOption(ParticleTypes.BLOCK, task.groundState)
            world.sendParticles(particle, center.x, center.y, center.z, 12, 0.28, 0.14, 0.28, 0.08)
            world.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 0.08, center.z, 2, 0.2, 0.05, 0.2, 0.01)
            val sound = task.groundState.soundType.breakSound
            world.playSound(null, center.x, center.y, center.z, sound, SoundSource.BLOCKS, 0.75f, 0.88f + world.random.nextFloat() * 0.25f)
        }

        if (task.phaseTicks >= DIG_TICKS) {
            if (!protection.canActAt(world, owner, task.spot, true)) {
                cleanup(task)
                tell(owner, "protected")
                return false
            }
            val currentDay = DigPolicy.dayOf(world.dayTime)
            val daily = DailyData.of(world)
            if (!DigPolicy.canDigToday(daily.lastDayByPokemon[actor.pokemon.uuid], currentDay)) {
                cleanup(task)
                tell(owner, "already_dug", actor.displayName ?: actor.name)
                return false
            }
            // Record the daily find atomically right before spawning the single item entity.
            daily.lastDayByPokemon[actor.pokemon.uuid] = currentDay
            daily.setDirty()

            val entry = DigPolicy.rollTreasure(task.blockId, world.random.nextDouble())
            val itemType = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(entry.itemId)).orElse(Items.FLINT)
            val stack = ItemStack(itemType, entry.count)
            val drop = ItemEntity(world, center.x, center.y + 0.35, center.z, stack)
            (drop as CarriedDrop).companionsCarry(true)
            drop.isNoGravity = true
            drop.deltaMovement = Vec3.ZERO
            drop.hasImpulse = true
            world.addFreshEntity(drop)
            task.foundItem = drop

            val burst = BlockParticleOption(ParticleTypes.BLOCK, task.groundState)
            world.sendParticles(burst, center.x, center.y + 0.1, center.z, 18, 0.35, 0.22, 0.35, 0.12)
            world.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.x, center.y + 0.45, center.z, 6, 0.25, 0.2, 0.25, 0.04)
            world.playSound(null, center.x, center.y, center.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.55f, 1.15f)

            task.phase = Phase.RETURN
            task.phaseTicks = 0
            walkTo(actor, owner, owner.position())
            trace("found item=${entry.itemId} x${entry.count}")
            tell(owner, "found", actor.displayName ?: actor.name, stack.count, stack.hoverName)
        }
        return true
    }

    private fun tickReturn(task: DigTask, world: ServerLevel): Boolean {
        val actor = task.actor
        val owner = task.owner
        val item = task.foundItem
        if (item == null || item.isRemoved || !item.isAlive || item.item.isEmpty) {
            trace("return item gone")
            cleanup(task)
            tell(owner, "interrupted")
            return false
        }

        // Keep the real found item floating visibly in front of the partner's chest/mouth while running back.
        val yawRad = Math.toRadians(actor.yBodyRot.toDouble())
        val forwardX = -sin(yawRad) * 0.65
        val forwardZ = cos(yawRad) * 0.65
        val bob = sin(task.phaseTicks * 0.35) * 0.05
        item.setPos(actor.x + forwardX, actor.y + actor.bbHeight * 0.52 + 0.15 + bob, actor.z + forwardZ)
        item.deltaMovement = Vec3.ZERO
        item.hasImpulse = true

        if (task.phaseTicks % 8 == 0) {
            walkTo(actor, owner, owner.position())
        }

        if (actor.distanceTo(owner) <= ARRIVE_OWNER_DIST || task.phaseTicks >= RETURN_MAX_TICKS) {
            deliver(task, item, world)
            return false
        }
        return true
    }

    private fun deliver(task: DigTask, item: ItemEntity, world: ServerLevel) {
        val owner = task.owner
        val actor = task.actor
        val count = item.item.count
        val name = item.item.hoverName.copy()
        task.ended = true
        stopWalk(actor)
        Turn.done(actor)
        (item as CarriedDrop).companionsCarry(false)
        item.isNoGravity = false

        if (CarriedDrop.fits(owner, item.item)) {
            item.setPos(owner.x, owner.y + 0.4, owner.z)
            item.setNoPickUpDelay()
            item.playerTouch(owner)
            if (item.isRemoved) {
                trace("delivered x$count ${item.item.item}")
                Turn.hold(actor, 32)
                playClip(actor, linkedSetOf(Gesture.HAPPY, "cry"), owner)
                world.sendParticles(ParticleTypes.HAPPY_VILLAGER, actor.x, actor.eyeY + 0.2, actor.z, 8, 0.3, 0.25, 0.3, 0.05)
                world.playSound(null, owner.x, owner.y, owner.z, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.65f, 1.2f)
                tell(owner, "done", actor.displayName ?: actor.name, count, name)
                return
            }
        }
        // Inventory full: set the item safely at the trainer's feet; never lose it.
        trace("dropped full inv x$count ${item.item.item}")
        item.setPos(owner.x, owner.y + 0.25, owner.z)
        item.setPickUpDelay(10)
        item.hasImpulse = true
        Turn.hold(actor, 24)
        playClip(actor, setOf(Gesture.CURIOUS), owner)
        tell(owner, "inventory_full_dropped", actor.displayName ?: actor.name, count, name)
    }

    private fun isEligible(actor: PokemonEntity): Boolean {
        val pokemon = actor.pokemon
        return DigPolicy.canDig(
            types = pokemon.types.map { it.showdownId },
            species = pokemon.species.name,
            ability = pokemon.ability.name,
            moves = pokemon.moveSet.getMoves().map { it.name },
        )
    }

    private fun findDigSpot(world: ServerLevel, owner: ServerPlayer, actor: PokemonEntity): SpotResult {
        val center = actor.blockPosition()
        var sawProtected = false
        var best: SpotResult.Found? = null
        var bestScore = Double.MAX_VALUE

        for (dy in -2..2) {
            for (dx in -SEARCH_RADIUS..SEARCH_RADIUS) {
                for (dz in -SEARCH_RADIUS..SEARCH_RADIUS) {
                    val pos = center.offset(dx, dy, dz)
                    val state = world.getBlockState(pos)
                    val id = BuiltInRegistries.BLOCK.getKey(state.block).toString()
                    if (!DigPolicy.isDiggableBlockId(id)) continue
                    val above = pos.above()
                    if (!world.isEmptyBlock(above) || !world.getFluidState(above).isEmpty) continue
                    val distToActor = pos.distToCenterSqr(actor.x, actor.y, actor.z)
                    val distToOwner = pos.distToCenterSqr(owner.x, owner.y, owner.z)
                    if (distToOwner < MIN_SPOT_DIST * MIN_SPOT_DIST) continue
                    if (distToOwner > (SEARCH_RADIUS + 4) * (SEARCH_RADIUS + 4)) continue
                    if (!protection.canActAt(world, owner, pos, true)) {
                        sawProtected = true
                        continue
                    }
                    // Prefer spots roughly 3–5 blocks from the trainer so the walk and dig read clearly on screen.
                    val score = kotlin.math.abs(kotlin.math.sqrt(distToActor) - 3.5) +
                        kotlin.math.abs(kotlin.math.sqrt(distToOwner) - 4.0) * 0.5
                    if (score < bestScore) {
                        bestScore = score
                        best = SpotResult.Found(pos.immutable(), state, id)
                    }
                }
            }
        }
        return best ?: if (sawProtected) SpotResult.ProtectedOnly else SpotResult.None
    }

    private fun facePoint(actor: PokemonEntity, target: Vec3) {
        val dx = target.x - actor.x
        val dz = target.z - actor.z
        val yaw = Math.toDegrees(atan2(-dx, dz)).toFloat()
        actor.yBodyRot = yaw
        actor.yHeadRot = yaw
        actor.yRot = yaw
    }

    private fun walkTo(actor: PokemonEntity, owner: ServerPlayer, goal: Vec3) {
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.3f, 0), 12L)
        actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.3)
        PartnerOrder.passTrainer(actor, owner)
    }

    private fun stopWalk(actor: PokemonEntity) {
        actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
        actor.navigation.stop()
    }

    private fun trace(message: String) {
        if (java.lang.Boolean.getBoolean("companions.trace")) {
            dev.companions.LOG.info("FieldLab dig {}", message)
        }
    }

    private fun playClip(actor: PokemonEntity, clips: Set<String>, owner: ServerPlayer) {
        dev.companions.Viewers.playGesture(actor, clips, owner)
    }

    private fun tell(owner: ServerPlayer, key: String, vararg args: Any) {
        owner.displayClientMessage(Component.translatable("dig.companions.$key", *args), true)
    }
}
