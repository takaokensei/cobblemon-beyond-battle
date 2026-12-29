package dev.companions.work

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CarriedDrop
import dev.companions.PartnerOrder
import dev.companions.RangePolicy
import dev.companions.ServerSettings
import dev.companions.action.VanillaProtectionHook
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.commands.Commands
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/**
 * Lets a Psychic partner levitate an aimed or nearby drop across gaps or lava's edge straight to its trainer.
 * Moves the real [ItemEntity] with gravity temporarily disabled and always restores it on finish, cancel, recall,
 * disconnect, timeout, or server stop. Never creates or deletes stacks.
 */
object Telekinesis {
    const val SEARCH_RANGE = 16.0
    const val LIFT_HEIGHT = 1.6
    const val MAX_TICKS = 160
    private const val ARRIVE_DIST = 1.5
    private const val STEP_SPEED = 0.28
    private const val AIM_DOT_MIN = 0.85

    private class Lift(
        val owner: ServerPlayer,
        val actor: PokemonEntity,
        val item: ItemEntity,
        val start: Vec3,
        val hadNoGravity: Boolean,
        val totalTicks: Int,
        var ticks: Int = 0,
        var ended: Boolean = false,
    )

    private val active = mutableMapOf<UUID, Lift>()

    fun register() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(
                Commands.literal("companions").then(
                    Commands.literal("lift")
                        .executes { start(it.source.playerOrException) }
                        .then(Commands.literal("cancel").executes { cancel(it.source.playerOrException) }),
                ),
            )
        }
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val iter = active.entries.iterator()
            while (iter.hasNext()) {
                val (_, lift) = iter.next()
                if (!tick(lift)) iter.remove()
            }
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            stop(handler.player.uuid, notify = false)
        }
        CobblemonEvents.POKEMON_RECALL_PRE.subscribe { e ->
            active.values.firstOrNull { it.actor.pokemon.uuid == e.pokemon.uuid }?.let {
                stop(it.owner.uuid, notify = true)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            active.values.forEach { release(it) }
            active.clear()
        }
    }

    /** Starts lifting an aimed or nearest eligible drop using an out-of-party Psychic partner. */
    fun start(owner: ServerPlayer): Int {
        if (!ServerSettings.isWorkTypeAllowed("telekinesis")) { owner.say("not_allowed"); return 0 }
        if (!FieldSwitch.isOn(owner) && FieldSwitch.choose(owner, true) != 1) return 0
        val candidates = Cobblemon.storage.getParty(owner).mapNotNull { it.entity }
            .filter { it.isAlive && !it.isRemoved && it.level() === owner.level() }
        if (candidates.isEmpty()) {
            tell(owner, "no_partner")
            return 0
        }
        val actor = candidates.filter(::isPsychic).minByOrNull { it.distanceToSqr(owner) }
        if (actor == null) {
            tell(owner, "not_psychic", candidates.first().displayName ?: candidates.first().name)
            return 0
        }
        if (actor.pokemon.uuid in active) {
            tell(owner, "busy")
            return 0
        }
        if (!PartnerOrder.ready(owner, actor) || actor.distanceTo(owner) > RangePolicy.PARTNER_CONTROL_RANGE) {
            tell(owner, "too_far")
            return 0
        }
        val world = owner.serverLevel()
        val drop = findDrop(world, owner)
        if (drop == null) {
            tell(owner, "no_item")
            return 0
        }
        if (!CarriedDrop.fits(owner, drop.item)) {
            tell(owner, "inventory_full")
            return 0
        }
        val startPos = drop.position()
        val dist = startPos.distanceTo(owner.position().add(0.0, 1.1, 0.0))
        val plannedTicks = max(24, (dist / STEP_SPEED).toInt() + 10).coerceAtMost(MAX_TICKS - 10)
        val lift = Lift(
            owner = owner,
            actor = actor,
            item = drop,
            start = startPos,
            hadNoGravity = drop.isNoGravity,
            totalTicks = plannedTicks,
        )
        (drop as CarriedDrop).companionsCarry(true)
        drop.isNoGravity = true
        drop.deltaMovement = Vec3.ZERO
        drop.hasImpulse = true
        active[actor.pokemon.uuid] = lift

        actor.lookControl.setLookAt(drop)
        world.playSound(null, drop.x, drop.y, drop.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.25f)
        world.sendParticles(ParticleTypes.PORTAL, drop.x, drop.y + 0.2, drop.z, 12, 0.2, 0.2, 0.2, 0.15)
        tell(owner, "started", actor.displayName ?: actor.name, drop.item.hoverName)
        return 1
    }

    /** Cancels an active lift for [owner], releasing the item safely where it is. */
    fun cancel(owner: ServerPlayer): Int {
        val keys = active.entries.filter { it.value.owner === owner }.map { it.key }
        if (keys.isEmpty()) {
            if (!stop(owner.uuid, notify = false)) {
                tell(owner, "no_active")
                return 0
            }
        } else {
            keys.forEach { id -> active.remove(id)?.let(::release) }
        }
        tell(owner, "canceled")
        return 1
    }

    private fun stop(ownerId: UUID, notify: Boolean): Boolean {
        val keys = active.entries.filter { it.value.owner.uuid == ownerId || it.key == ownerId }.map { it.key }
        if (keys.isEmpty()) return false
        var firstOwner: ServerPlayer? = null
        for (id in keys) {
            val lift = active.remove(id) ?: continue
            release(lift)
            if (firstOwner == null) firstOwner = lift.owner
        }
        if (notify && firstOwner != null && firstOwner.isAlive && !firstOwner.isRemoved) {
            tell(firstOwner, "interrupted")
        }
        return true
    }

    private fun release(lift: Lift) {
        if (lift.ended) return
        lift.ended = true
        val item = lift.item
        (item as CarriedDrop).companionsCarry(false)
        if (!item.isRemoved) {
            item.isNoGravity = lift.hadNoGravity
            if (!item.hasPickUpDelay()) item.setPickUpDelay(20)
            item.hasImpulse = true
        }
    }

    private fun tick(lift: Lift): Boolean {
        val owner = lift.owner
        val actor = lift.actor
        val item = lift.item
        val world = owner.serverLevel()
        if (lift.ended || !owner.isAlive || owner.isRemoved ||
            owner.level() !== item.level() || !item.isAlive || item.item.isEmpty ||
            !PartnerOrder.ready(owner, actor) || actor.distanceTo(owner) > RangePolicy.PARTNER_CONTROL_RANGE ||
            !FieldSwitch.isOn(owner) || !FieldSwitch.allowed(owner)
        ) {
            release(lift)
            if (owner.isAlive && !owner.isRemoved) tell(owner, "interrupted")
            return false
        }
        lift.ticks++
        if (lift.ticks > MAX_TICKS) {
            release(lift)
            tell(owner, "interrupted")
            return false
        }
        val goal = owner.position().add(0.0, 1.1, 0.0)
        val (nx, ny, nz) = arcPoint(
            lift.start.x, lift.start.y, lift.start.z,
            goal.x, goal.y, goal.z,
            lift.ticks.toDouble() / lift.totalTicks.toDouble(),
            LIFT_HEIGHT,
        )
        item.setPos(nx, ny, nz)
        item.deltaMovement = Vec3.ZERO
        item.hasImpulse = true
        actor.lookControl.setLookAt(item)

        if (lift.ticks % 3 == 0) {
            world.sendParticles(ParticleTypes.PORTAL, nx, ny + 0.15, nz, 4, 0.12, 0.12, 0.12, 0.05)
            val eye = actor.eyePosition
            val midX = (eye.x + nx) * 0.5
            val midY = (eye.y + ny) * 0.5
            val midZ = (eye.z + nz) * 0.5
            world.sendParticles(ParticleTypes.WITCH, midX, midY, midZ, 1, 0.05, 0.05, 0.05, 0.0)
        }

        val nearTrainer = item.position().distanceTo(goal) <= ARRIVE_DIST || lift.ticks >= lift.totalTicks
        if (nearTrainer) {
            if (!CarriedDrop.fits(owner, item.item)) {
                release(lift)
                tell(owner, "inventory_full")
                return false
            }
            val count = item.item.count
            val name = item.item.hoverName
            lift.ended = true
            (item as CarriedDrop).companionsCarry(false)
            item.isNoGravity = lift.hadNoGravity
            item.setNoPickUpDelay()
            item.playerTouch(owner)
            if (!item.isRemoved) {
                item.setPickUpDelay(20)
                item.hasImpulse = true
                tell(owner, "inventory_full")
                return false
            }
            world.playSound(null, owner.x, owner.y, owner.z, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1.2f)
            tell(owner, "done", actor.displayName ?: actor.name, count, name)
            return false
        }
        return true
    }

    private fun findDrop(world: ServerLevel, owner: ServerPlayer): ItemEntity? {
        val eye = owner.eyePosition
        val look = owner.lookAngle.normalize()
        val box = AABB(owner.position(), owner.position()).inflate(SEARCH_RANGE, 8.0, SEARCH_RANGE)
        val drops = world.getEntitiesOfClass(ItemEntity::class.java, box) { item ->
            item.isAlive && !item.item.isEmpty && !item.isPassenger && item.level() === world &&
                (item.owner == null || item.owner === owner) &&
                !(item as CarriedDrop).companionsCarried() &&
                item.companionsAllows(owner.uuid) &&
                VanillaProtectionHook.canActAt(world, owner, item.blockPosition(), mutatesBlock = false) &&
                item.distanceTo(owner) <= SEARCH_RANGE
        }
        if (drops.isEmpty()) return null
        // Prefer a drop near the crosshair first.
        val aimed = drops.mapNotNull { item ->
            val dir = item.boundingBox.center.subtract(eye)
            val len = dir.length()
            if (len < 0.5) return@mapNotNull null
            val dot = dir.scale(1.0 / len).dot(look)
            if (dot >= AIM_DOT_MIN) item to dot else null
        }.maxByOrNull { it.second }?.first
        if (aimed != null) return aimed

        // Otherwise pick the best drop: prefer items near lava or over air gaps, then closest.
        return drops.sortedWith(
            compareByDescending<ItemEntity> { nearHazardOrGap(world, it) }
                .thenBy { it.distanceToSqr(owner) },
        ).firstOrNull()
    }

    private fun nearHazardOrGap(world: ServerLevel, item: ItemEntity): Boolean {
        val pos = item.blockPosition()
        val below = world.getFluidState(pos.below())
        if (below.`is`(Fluids.LAVA) || world.getFluidState(pos).`is`(Fluids.LAVA)) return true
        return world.isEmptyBlock(pos.below()) && world.isEmptyBlock(pos.below(2))
    }

    fun isPsychic(actor: PokemonEntity): Boolean =
        isPsychicTypes(actor.pokemon.types.map { it.showdownId })

    fun isPsychicTypes(types: Collection<String>): Boolean =
        types.any { it.equals("psychic", ignoreCase = true) }

    /**
     * Pure lifted-arc interpolation from start `(sx,sy,sz)` to goal `(gx,gy,gz)`.
     * `progress` is clamped to `[0.0, 1.0]`. Adds a smooth vertical sine bump so items clear lava edges and gaps.
     */
    fun arcPoint(
        sx: Double, sy: Double, sz: Double,
        gx: Double, gy: Double, gz: Double,
        progress: Double,
        liftHeight: Double = LIFT_HEIGHT,
    ): Triple<Double, Double, Double> {
        val t = progress.coerceIn(0.0, 1.0)
        val eased = t * t * (3.0 - 2.0 * t) // smoothstep
        val baseY = sy + (gy - sy) * eased
        val arc = sin(t * Math.PI) * liftHeight.coerceAtLeast(0.0)
        val x = sx + (gx - sx) * eased
        val z = sz + (gz - sz) * eased
        return Triple(x, baseY + arc, z)
    }

    /** Distance helper kept pure for unit tests. */
    fun horizontalDist(x1: Double, z1: Double, x2: Double, z2: Double): Double {
        val dx = x1 - x2
        val dz = z1 - z2
        return sqrt(dx * dx + dz * dz)
    }

    private fun tell(owner: ServerPlayer, key: String, vararg args: Any) {
        owner.displayClientMessage(Component.translatable("telekinesis.companions.$key", *args), true)
    }
}
