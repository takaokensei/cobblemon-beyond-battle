package dev.companions

import java.util.UUID
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import dev.companions.work.FieldSwitch
import dev.companions.work.Trip
import dev.companions.life.PartnerWelcome
import dev.companions.life.DeepDark
import dev.companions.life.PartnerFlowers
import dev.companions.behavior.NightWatch
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.animal.Bee
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Items
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.level.block.CampfireBlock
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.pathfinder.Path
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

/** Voluntary attention is always the lowest priority. The order tick runs before this one. */
internal object PartnerMind {
    private val idle = mutableMapOf<PokemonEntity, Pause>()
    private val quietUntil = WeakHashMap<PokemonEntity, Int>()
    private data class SharedFind(val owner: UUID, val until: Int)
    private val sharedFinds = WeakHashMap<PokemonEntity, SharedFind>()
    private val mapLookReady = WeakHashMap<ServerPlayer, Int>()
    private val memories = WeakHashMap<Pokemon, Needs>()

    private val feelings = WeakHashMap<PokemonEntity, MoodMemory>()
    private val trainerRest = TrainerRest()
    private val nights = WeakHashMap<PokemonEntity, Long>()

    fun feelings(a: PokemonEntity) = feelings.getOrPut(a) { MoodMemory(a.pokemon.currentHealth) }

    private fun memory(actor: PokemonEntity, owner: ServerPlayer): Needs {
        val old = memories[actor.pokemon]
        if (old != null && old.owner == owner.uuid) return old
        return Needs(owner.uuid).also { memories[actor.pokemon] = it }
    }

    fun completed(p: ServerPlayer, a: PokemonEntity, command: PartnerCommand) =
        memory(a, p).completed(command, p.level().gameTime)

    fun pet(p: ServerPlayer, a: PokemonEntity) {
        memory(a, p).pet(p.level().gameTime)
        feelings(a).apply {
            observe(a.tickCount, a.pokemon.currentHealth, false)
            comfort(a.tickCount, p.lastHurtByMobTimestamp)
        }
        val pause = idle[a]
        if (pause != null && pause.trainer === p && pause.mood != PartnerMood.CALM) pause.comfort()
        else yieldToOrder(a)
    }

    fun yieldToOrder(a: PokemonEntity) {
        idle.remove(a)?.release()
        sharedFinds.remove(a)
        NewBiomeWonder.cancel(a)
        HotFloorRest.cancel(a)
        ChestCuriosity.cancel(a)
        quietUntil[a] = a.tickCount + 50
    }

    /** A short point-of-interest reaction pauses only a calm idle mind and never survives an order. */
    fun beginSharedFind(a: PokemonEntity, owner: UUID): Boolean {
        if (a.tickCount < (quietUntil[a] ?: 0)) return false
        val pause = idle[a]
        if (pause != null && (pause.activity != null || pause.mood != PartnerMood.CALM)) return false
        idle.remove(a)?.release()
        sharedFinds[a] = SharedFind(owner, a.tickCount + 30)
        return true
    }

    fun continuesSharedFind(a: PokemonEntity) = sharedFinds[a]?.let { a.tickCount <= it.until } == true
    fun endSharedFind(a: PokemonEntity) { sharedFinds.remove(a) }

    fun cancel(p: ServerPlayer) {
        idle.filterValues { it.trainer === p }.keys.forEach(::yieldToOrder)
        sharedFinds.filterValues { it.owner == p.uuid }.keys.toList().forEach(::yieldToOrder)
    }

    fun hasSharedFind(p: ServerPlayer) = sharedFinds.values.any { it.owner == p.uuid }

    fun register() {
        HotFloorRest.register()
        DanceToMusic.register()
        PartnerWelcome.register()
        UseItemCallback.EVENT.register { player, world, hand ->
            if (!world.isClientSide && player is ServerPlayer && player.getItemInHand(hand).`is`(Items.FILLED_MAP)) {
                mapOpened(player)
            }
            InteractionResultHolder.pass(player.getItemInHand(hand))
        }
        NewBiomeWonder.register()
        LifeFireworks.register(::canReactToFireworks)
        ServerLivingEntityEvents.AFTER_DAMAGE.register { hurt, source, _, taken, blocked ->
            val actor = hurt as? PokemonEntity ?: return@register
            val owner = actor.pokemon.getOwnerPlayer() ?: return@register
            source.entity?.let { memory(actor, owner).hurt(it.uuid, owner.level().gameTime) }
            if (!blocked && taken > 0) feelings(actor).hurt(actor.tickCount)
        }
        ServerTickEvents.START_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            // Discover only party slots, staggered across ten ticks. No world-wide entity scan.
            for (p in server.playerList.players) {
                if ((now + p.id) % 10L != 0L) continue
                for (mon in Cobblemon.storage.getParty(p)) mon.entity?.let { discover(p, it) }
            }
            // Delivery invokes vanilla pickup hooks, which can recall or unload a partner.
            for (pause in idle.values.toList()) {
                if (idle[pause.actor] === pause && !pause.tick() && idle.remove(pause.actor, pause)) pause.release()
            }
        }
        CobblemonEvents.POKEMON_RECALL_PRE.subscribe { e -> e.pokemon.entity?.let(::yieldToOrder) }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) {
                feelings.remove(entity)
                idle.remove(entity)?.release()
                sharedFinds.remove(entity)
            }
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> cancel(handler.player) }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            idle.values.forEach { it.release() }
            idle.clear()
            quietUntil.clear()
            mapLookReady.clear()
            memories.clear()
            feelings.clear()
            trainerRest.clear()
            nights.clear()
            Turn.clear()
            sharedFinds.clear()
        }
    }

    private fun discover(p: ServerPlayer, a: PokemonEntity) {
        if (a in sharedFinds || AwayPartners.contains(a.uuid) || !PartnerOrder.ready(p, a)) return
        if (ColdSwim.tick(p, a)) return
        if (AwayPartners.contains(a.uuid) || !PartnerOrder.ready(p, a)) return
        val distance = a.distanceToSqr(p)
        val state = feelings(a)
        state.observe(a.tickCount, a.pokemon.currentHealth, distance >= 49)
        if (a !in idle && a.tickCount >= (quietUntil[a] ?: 0) &&
            (distance <= 36 || distance <= 100 && state.sad(a.tickCount))) {
            idle[a] = Pause(p, a, memory(a, p))
        }
    }

    fun napping(a: PokemonEntity) = idle[a]?.presence?.napping == true
    fun activity(a: PokemonEntity) = idle[a]?.activity
    fun mood(a: PokemonEntity) = idle[a]?.mood
    fun canWonder(a: PokemonEntity) = idle[a]?.canWonder() == true

    /** Let one nearby, curious idle partner inspect the map without claiming its item-use action. */
    fun mapOpened(p: ServerPlayer): Boolean {
        val now = p.tickCount
        val ready = now >= (mapLookReady[p] ?: 0)
        val actor = idle.keys.asSequence().filter { it.pokemon.getOwnerUUID() == p.uuid }
            .filter { a -> PartnerMapLook.eligible(
                a.distanceToSqr(p), PartnerMapLook.curious(a.pokemon.nature.name.path),
                idle[a]?.isAvailableForMap() == true, ready,
            ) }
            .minByOrNull { it.distanceToSqr(p) } ?: return false
        val point = p.eyePosition.add(p.lookAngle.scale(0.55)).add(0.0, -0.28, 0.0)
        if (!idle.getValue(actor).lookAtMap(point)) return false
        mapLookReady[p] = now + 100
        return true
    }

    private fun canReactToFireworks(a: PokemonEntity) = idle[a]?.canReactToFireworks() == true

    private data class Focus(val point: Vec3, val entity: Entity? = null, val block: BlockPos? = null)

    private class Pause(val trainer: ServerPlayer, val actor: PokemonEntity, val needs: Needs) {
        val presence = PartnerPresence(trainer, actor)
        private var thinkAt = actor.tickCount + 20 + Math.floorMod(actor.id, 15)
        private var habitAt = actor.tickCount + Habits.pause(actor)
        private var focus = Focus(Vec3.ZERO)
        private var start = Vec3.ZERO
        private var age = 0
        private var arrived = false
        private var napTicks = 0
        private var path: Path? = null
        private var walk: WalkTarget? = null
        private var fetch: PartnerOrder? = null
        private var nightWatchActive = false
        var activity: Pastime? = null
            private set

        var mood = PartnerMood.CALM
            private set
        fun canWonder() = activity == null && mood == PartnerMood.CALM && fetch == null
        private var comfortUntil = 0
        private var concernUntil = 0
        private var nextScan = actor.tickCount + Math.floorMod(actor.id, MoodPolicy.IDLE_SCAN_TICKS)
        private var mapFocus: Vec3? = null
        private var mapUntil = 0

        fun isAvailableForMap() = activity == null && mood == PartnerMood.CALM && fetch == null

        fun lookAtMap(point: Vec3): Boolean {
            if (!isAvailableForMap()) return false
            mapFocus = point
            mapUntil = actor.tickCount + 30
            return true
        }

        fun canReactToFireworks() = mood == PartnerMood.CALM && activity == null && fetch == null && !nightWatchActive

        private fun stopWalking() {
            walk?.let {
                if (actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, it))
                    actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
            }
            walk = null
            if (path != null && actor.navigation.path === path) actor.navigation.stop()
            path = null
        }

        fun release() {
            if (activity == Pastime.BEE) Turn.done(actor)
            mood = PartnerMood.CALM
            mapFocus = null
            PortalUnease.release(actor)
            DeepDark.release(actor)
            presence.release()
            stopWalking()
            fetch?.stop()
            fetch = null
            activity = null
        }

        fun comfort() {
            release()
            comfortUntil = actor.tickCount + MoodPolicy.COMFORT_TICKS
            thinkAt = actor.tickCount + 40
            presence.lookAt(trainer.eyePosition)
        }

        /** Pause ordinary play, but never take a delivery or a player's order away from the partner. */
        private fun attend(): Boolean {
            val now = actor.tickCount
            if (now >= nextScan) {
                nextScan = now + MoodPolicy.IDLE_SCAN_TICKS
                val next = if (actor.hasLineOfSight(trainer))
                    presence.senseMood(now < comfortUntil)
                else PartnerMood.CALM
                if (next != mood) {
                    // Keep the threat sighted this tick so the first head turn follows the wake-up.
                    if (next == PartnerMood.CALM) presence.release()
                    stopWalking()
                    activity = null
                    if (next != PartnerMood.CALM) DeepDark.release(actor)
                    mood = next
                    thinkAt = now + 20
                    if (next == PartnerMood.SAD) concernUntil = now + MoodPolicy.CONCERN_TICKS
                    if (java.lang.Boolean.getBoolean("companions.trace"))
                        LOG.info("FieldLab mood {} {}", actor.pokemon.species.name, mood)
                }
            }
            if (mood == PartnerMood.CALM) return false
            if (mood == PartnerMood.SAD && now >= concernUntil &&
                !TrainerWorryPolicy.remainsConcerned(trainer.health, trainer.maxHealth)) {
                // A low-health partner still gets to explore between check-ins.
                comfortUntil = now + MoodPolicy.COMFORT_TICKS
                release()
                return false
            }
            if (mood == PartnerMood.SAD) {
                if (actor.distanceToSqr(trainer) <= 3.5) stopWalking()
                else if ((concernUntil - now) % 10 == 0) approach(trainer.position(), 0.58f)
            }
            presence.attend(mood)
            return true
        }

        private fun approach(goal: Vec3, speed: Float = 0.95f) {
            if (!actor.onGround() || (walk == null && !actor.navigation.isDone)) return
            val step = WalkTarget(goal, speed, 0)
            walk = step
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, step, 12L)
            if (actor.navigation.moveTo(goal.x, goal.y, goal.z, speed.toDouble())) path = actor.navigation.path
        }

        private fun sees(point: Vec3) =
            clipBlock(actor, actor.eyePosition, point).type == HitResult.Type.MISS

        private fun canFetch() = FieldSwitch.isOn(trainer) && FieldSwitch.allowed(trainer) &&
            needs.trained(trainer.level().gameTime)

        private fun lightTarget(): Vec3 {
            val level = trainer.serverLevel()
            val center = trainer.blockPosition()
            var best: BlockPos? = null
            var bestScore = Double.MAX_VALUE
            for (pos in BlockPos.betweenClosed(center.offset(-4, -1, -4), center.offset(4, 2, 4))) {
                if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir ||
                    !level.getBlockState(pos.above()).isAir || !level.getBlockState(pos.below()).blocksMotion() ||
                    level.getBrightness(LightLayer.BLOCK, pos) < 8) continue
                val point = Vec3.atBottomCenterOf(pos)
                if (!sees(point)) continue
                val score = actor.distanceToSqr(point) + trainer.distanceToSqr(point)
                if (score < bestScore) {
                    best = pos.immutable()
                    bestScore = score
                }
            }
            return best?.let(Vec3::atBottomCenterOf) ?: trainer.eyePosition
        }

        private fun startNightWatch(): Boolean {
            val level = trainer.serverLevel()
            val action = NightWatch.action(level.isNight, actor.pokemon.types.map { it.showdownId }) ?: return false
            val day = level.dayTime / 24000L
            if (nights[actor] == day) return false
            nights[actor] = day
            release()
            if (action == NightWatch.Action.WATCH_SKY) {
                focus = Focus(Vec3(actor.x, actor.eyeY + 3.0, actor.z))
                activity = Pastime.WATCH
            } else {
                focus = Focus(lightTarget())
                activity = Pastime.VISIT
            }
            age = 0
            arrived = false
            nightWatchActive = true
            return true
        }

        /** A trained partner gets up for the item that its trainer throws. */
        private fun toyInSight() = canFetch() && trainer.serverLevel()
            .getEntitiesOfClass(ItemEntity::class.java, actor.boundingBox.inflate(4.0, 2.0, 4.0)) {
                it.isAlive && PartnerOrder.toy(trainer, it) && sees(it.boundingBox.center)
            }.isNotEmpty()

        private fun think() {
            thinkAt = actor.tickCount + 80 + Math.floorMod(actor.id, 19)
            val level = trainer.serverLevel()
            val now = level.gameTime
            val choices = linkedMapOf<Pastime, Focus>()
            if (actor.hasLineOfSight(trainer)) choices[Pastime.VISIT] = Focus(trainer.eyePosition, trainer)
            if (actor.onGround() && actor.getCurrentPoseType() == PoseType.STAND && actor.navigation.isDone)
                choices[Pastime.NAP] = Focus(actor.position())

            val box = actor.boundingBox.inflate(4.0, 2.0, 4.0)
            val trained = canFetch() && idle.values.none { it.trainer === trainer && it.fetch != null }
            for (other in level.getEntities(actor, box) {
                it.isAlive && !it.isInvisible && (it is Mob || (trained && it is ItemEntity) || needs.remembers(it.uuid, now))
            }) {
                val kind = when {
                    needs.remembers(other.uuid, now) -> Pastime.ALERT
                    other is ItemEntity && PartnerOrder.toy(trainer, other) -> Pastime.FETCH
                    other is PokemonEntity && other.ownerUUID == trainer.uuid ->
                        if (idle[other]?.mood == PartnerMood.CALM && PartnerOrder.ready(trainer, other)) Pastime.PLAY else continue
                    other is Bee -> Pastime.BEE
                    other is Mob -> Pastime.WATCH
                    else -> continue
                }
                val point = other.boundingBox.center
                if (choices[kind]?.point?.distanceToSqr(actor.position())?.let { it <= actor.distanceToSqr(other) } == true) continue
                if (sees(point)) choices[kind] = Focus(point, other)
            }
            // Bound the scan to 147 loaded cells. A fire is a view from a safe distance, never a walk target.
            val origin = actor.blockPosition()
            for (pos in BlockPos.betweenClosed(origin.offset(-3, -1, -3), origin.offset(3, 1, 3))) {
                if (!level.hasChunkAt(pos)) continue
                val state = level.getBlockState(pos)
                val kind = when {
                    state.`is`(BlockTags.SMALL_FLOWERS) -> Pastime.SNIFF
                    CampfireBlock.isLitCampfire(state) &&
                        CampfireRest.isSafeDistance(actor.position().distanceTo(Vec3.atCenterOf(pos))) -> Pastime.WARM
                    else -> continue
                }
                val point = Vec3.atCenterOf(pos)
                if (choices[kind]?.point?.let { actor.distanceToSqr(it) <= actor.distanceToSqr(point) } == true) continue
                if (sees(point)) choices[kind] = Focus(point, block = pos.immutable())
            }
            if (Pastime.PLAY !in choices && actor.onGround() && actor.getCurrentPoseType() == PoseType.STAND &&
                actor.navigation.isDone) choices[Pastime.PLAY] = Focus(actor.eyePosition)
            val mon = actor.pokemon
            val pick = if (trainerRest.prefersNap(trainer, now, choices.keys)) Pastime.NAP
                else needs.choose(now, mon.nature.name.path, mon.friendship, level.isNight, choices.keys,
                    PartnerFlowers.typeBias(mon.types.map { it.showdownId })) ?: return
            if (pick == Pastime.BEE && !Turn.take(actor, PartnerFlowers.BEE_WATCH_TICKS, "watch_bee")) return
            focus = choices.getValue(pick)
            if (pick == Pastime.FETCH)
                fetch = PartnerOrder.returnToy(trainer, actor, focus.entity as ItemEntity) ?: return
            activity = pick
            age = 0
            arrived = false
            // 45 to 90 seconds. Danger, petting, an order, a thrown toy or a trainer that walks away ends it sooner.
            napTicks = 900 + actor.random.nextInt(900)
            start = actor.position()
            if (java.lang.Boolean.getBoolean("companions.trace"))
                LOG.info("FieldLab idle {} {} {}", mon.species.name, mon.nature.name.path, pick)
        }

        fun tick(): Boolean {
            if (!PartnerOrder.ready(trainer, actor) || AwayPartners.contains(actor.uuid) ||
                actor.distanceToSqr(trainer) > (if (feelings(actor).sad(actor.tickCount)) 100 else 49) || !trainer.serverLevel().isPositionEntityTicking(actor.blockPosition())) return false
            if (fetch == null && attend()) return true
            val mapPoint = mapFocus
            if (mapPoint != null) {
                if (actor.tickCount >= mapUntil || !isAvailableForMap()) {
                    mapFocus = null
                } else {
                    actor.navigation.stop()
                    presence.lookAt(mapPoint)
                    return true
                }
            }
            if (activity == null && actor.tickCount >= habitAt && actor.navigation.isDone && actor.onGround() &&
                actor.getCurrentPoseType() == PoseType.STAND) {
                habitAt = actor.tickCount + Habits.pause(actor)
                Habits.play(trainer, actor)?.let { thinkAt = maxOf(thinkAt, actor.tickCount + it) }
            }
            if (nightWatchActive && !trainer.serverLevel().isNight) {
                nightWatchActive = false
                release()
                thinkAt = actor.tickCount + 80
            }
            if (activity == null && DeepDark.tick(trainer, actor)) return true
            // Another gesture has the body. Wait for it.
            if (activity == null && !Turn.free(actor)) return true
            if (activity == null) startNightWatch()
            if (activity == null && PortalUnease.tick(trainer, actor, presence)) return true
            if (canWonder() && !nightWatchActive && KitchenSniff.tick(trainer, actor, presence)) return true
            if (activity == null && actor.tickCount >= thinkAt) think()
            val kind = activity ?: return true
            age++
            val order = fetch
            if (order != null) {
                if (!canFetch() || age > 140) return false
                if (!order.tick()) {
                    needs.enjoyed(kind)
                    release()
                }
                return true
            }
            val other = focus.entity
            if (other != null && (!other.isAlive || other.level() !== actor.level() ||
                    other.distanceToSqr(actor) > 49 || other.isInvisible)) return false
            if (kind == Pastime.PLAY && other != null && other !in idle) return false
            val target = other?.boundingBox?.center ?: focus.point
            if (kind == Pastime.NAP) {
                if (!actor.onGround() || actor.distanceToSqr(start) > 0.25) return false
                // Cobblemon's own idle strolls would end the nap after a few seconds.
                actor.navigation.stop()
                Trip.hold(actor)
                if (age % 20 == 0 && toyInSight()) {
                    release()
                    thinkAt = actor.tickCount + 10
                    return true
                }
            }
            if (age % 10 == 0) {
                if (kind != Pastime.NAP && !sees(target)) return false
                focus.block?.let { pos ->
                    val state = actor.level().getBlockState(pos)
                    if (kind == Pastime.SNIFF && !state.`is`(BlockTags.SMALL_FLOWERS)) return false
                    if (kind == Pastime.WARM && !CampfireBlock.isLitCampfire(state)) return false
                }
            }
            val approach = kind == Pastime.SNIFF || kind == Pastime.VISIT || kind == Pastime.PLAY
            val near = !approach || actor.distanceToSqr(other?.position() ?: target) < (if (kind == Pastime.SNIFF) 1.75 else 3.5)
            if (!near && !arrived && age % 10 == 1) approach(other?.position() ?: target)
            if (near && !arrived) {
                if (kind == Pastime.PLAY && !Turn.take(actor, BoredGames.TURN_TICKS, "play")) return false
                arrived = true
                stopWalking()
                presence.idleReaction(kind)
                needs.enjoyed(kind)
            }
            if (kind == Pastime.WARM && age % 20 == 0) presence.idleReaction(kind)
            if (kind != Pastime.NAP) {
                val y = if (kind == Pastime.SNIFF) target.y - 0.35 else target.y
                if (arrived) presence.lookAt(Vec3(target.x, y, target.z))
            }
            if (age >= (if (kind == Pastime.NAP) napTicks else 54)) {
                if (nightWatchActive) {
                    nightWatchActive = false
                    release()
                    thinkAt = actor.tickCount + 80
                } else release()
            }
            return true
        }
    }
}
