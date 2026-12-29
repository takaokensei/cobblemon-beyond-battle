package dev.companions

import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.isInBattle
import dev.companions.work.Helping
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/** One trainer, one live partner. Only the server picks the point and the drops. */
class PartnerOrder private constructor(
    val owner: ServerPlayer,
    val actor: PokemonEntity,
    val command: PartnerCommand,
    val point: Vec3,
    private val queue: ArrayDeque<ItemEntity>,
    private val voluntary: Boolean = false,
) {
    companion object {
        private const val RADIUS = 3.0
        private const val MAX_TRIPS = 8
        private const val LEG_LIMIT = 240

        fun ready(p: ServerPlayer, a: PokemonEntity) =
            !a.isSleeping && a.pokemon.status?.status != Statuses.SLEEP && availableForOrder(p, a)

        internal fun availableForOrder(p: ServerPlayer, a: PokemonEntity) =
            p.isAlive && !p.isRemoved && !p.isSpectator && !p.isInBattle() &&
                a.isAlive && !a.isRemoved && a.level() === p.level() && a.pokemon.entity === a &&
                a.pokemon.getOwnerUUID() == p.uuid && !a.pokemon.isFainted() &&
                !a.isBusy && !a.isBattling && !a.isEvolving && a.beamMode == 0 &&
                !a.isVehicle && !a.isPassenger && a.target == null &&
                !a.brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)

        /**
         * A partner that touches its trainer can stand on the same block, and then its path starts at the middle of it.
         * It would push against a trainer who stands still and never leave, so it goes for the next point.
         */
        fun passTrainer(a: PokemonEntity, p: ServerPlayer) {
            val path = a.navigation.path ?: return
            if (!path.isDone && path.nextNodeIndex + 1 < path.nodeCount && path.nextNodePos == p.blockPosition() &&
                a.boundingBox.inflate(0.1).intersects(p.boundingBox)) path.advance()
        }

        private fun available(item: ItemEntity, p: ServerPlayer, point: Vec3): Boolean {
            if (!item.isAlive || item.item.isEmpty || item.isPassenger ||
                item.level() !== p.level() || item.distanceToSqr(point) > RADIUS * RADIUS) return false
            val drop = item as CarriedDrop
            return !drop.companionsCarried() && drop.companionsAllows(p.uuid)
        }

        /** Fetch just one visible, settled stack. Never sweep up a second trainer's throw. */
        internal fun nearby(p: ServerPlayer, actor: PokemonEntity, center: Vec3): PartnerOrder? {
            val fire = actor.pokemon.types.any { it.showdownId == "fire" }
            // A harvest at the edge of the patch pops up to two blocks away from its crop.
            val items = p.serverLevel().getEntitiesOfClass(ItemEntity::class.java, AABB(center, center).inflate(8.0, 2.5, 8.0)) {
                it.onGround() && !it.hasPickUpDelay() && it.age >= 12 && (it.owner == null || it.owner === p) &&
                    !(fire && it.owner === p && Helping.ingredient(it.item)) &&
                    available(it, p, it.position()) && CarriedDrop.fits(p, it.item) &&
                    clipBlock(actor, actor.eyePosition, it.boundingBox.center).type == HitResult.Type.MISS
            }
            val item = items.minByOrNull { it.distanceToSqr(actor) } ?: return null
            return PartnerOrder(p, actor, PartnerCommand.FETCH, item.position(), ArrayDeque(listOf(item)))
        }

        // A single settled throw from this trainer. Never expand it into a radius pickup.
        internal fun toy(p: ServerPlayer, item: ItemEntity) =
            item.owner === p && item.onGround() && item.age in 40..240 && item.distanceToSqr(p) in 4.0..25.0 &&
                available(item, p, item.position()) && CarriedDrop.fits(p, item.item) &&
                clipBlock(p, p.eyePosition, item.boundingBox.center).type == HitResult.Type.MISS

        internal fun returnToy(p: ServerPlayer, actor: PokemonEntity, item: ItemEntity): PartnerOrder? =
            if (toy(p, item)) PartnerOrder(p, actor, PartnerCommand.FETCH, item.position(), ArrayDeque(listOf(item)), true)
            else null

        /** Without [at], items are the ones near the crosshair. With it, a partner that finds none stays quiet. */
        fun plan(
            p: ServerPlayer, a: PokemonEntity, command: PartnerCommand, at: Vec3? = null,
            beforeStart: (() -> Unit)? = null,
        ): PartnerOrder? {
            if (beforeStart != null) OrderWake.refusal(p, a)?.let { p.tellKey(it); return null }
            val available = if (beforeStart != null) availableForOrder(p, a) else ready(p, a)
            if (!available || a.distanceTo(p) > RangePolicy.PARTNER_CONTROL_RANGE) {
                if (at == null) p.tellKey("msg.companions.partner.come_closer")
                return null
            }
            val queue = ArrayDeque<ItemEntity>()
            var point = at?.takeIf { command == PartnerCommand.STAY } ?: a.position()
            if (command == PartnerCommand.FETCH) {
                point = at ?: run {
                    val hit = p.pick(RangePolicy.TRAINER_AIM_RANGE, 1f, false)
                    if (hit.type != HitResult.Type.BLOCK) {
                        p.tellKey("msg.companions.partner.aim_ground")
                        return null
                    }
                    hit.location
                }
                val drops = p.serverLevel().getEntitiesOfClass(ItemEntity::class.java, AABB(point, point).inflate(RADIUS)) {
                    available(it, p, point) && (at != null || it.distanceTo(p) <= RangePolicy.TRAINER_AIM_RANGE &&
                        clipBlock(p, p.eyePosition, it.boundingBox.center).type == HitResult.Type.MISS)
                }
                queue.addAll(drops.sortedBy { it.distanceToSqr(point) }.take(MAX_TRIPS))
                if (queue.isEmpty()) {
                    if (at == null) p.tellKey("msg.companions.partner.no_items")
                    return null
                }
            }
            // Construction releases any idle pose, so wake only after planning succeeds.
            beforeStart?.invoke()
            return PartnerOrder(p, a, command, point, queue)
        }
    }

    private val level = owner.level()
    private val presence = PartnerPresence(owner, actor)
    internal val napping get() = presence.napping
    private var cargo: ItemEntity? = null
    private var ticks = 0
    private var walking = false
    private var delivered = 0
    private var ended = false

    init {
        if (!voluntary) {
            HideBehind.yieldToOrder(actor)
            PartnerMind.yieldToOrder(actor)
        }
    }

    fun status(): Component = Component.translatable(
        when (command) {
            PartnerCommand.FETCH -> if (cargo != null) "msg.companions.partner.returning_item" else "msg.companions.partner.fetching_items"
            PartnerCommand.COME -> "msg.companions.partner.coming"
            PartnerCommand.STAY -> "msg.companions.partner.staying"
            PartnerCommand.FOLLOW -> "msg.companions.partner.following"
        },
    )

    private fun halt() {
        actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
        actor.navigation.stop()
        actor.moveControl.setWantedPosition(actor.x, actor.y, actor.z, 0.0)
        actor.zza = 0f
        actor.xxa = 0f
        actor.speed = 0f
        walking = false
    }

    private fun walk(goal: Vec3) {
        presence.release()
        if (!walking || ticks % 8 == 0) {
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.3f, 0), 12L)
            actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.3)
            passTrainer(actor, owner)
            walking = true
        }
    }

    private fun near(pos: Vec3, radius: Double) =
        actor.position().distanceTo(pos) <= radius + actor.bbWidth * 0.5

    // Keep the original, saveable ItemEntity in the world. No shadow stack or respawn path.
    private fun carry(item: ItemEntity) {
        item.setPos(actor.x, actor.boundingBox.maxY + 0.65, actor.z)
        item.deltaMovement = Vec3.ZERO
        item.hasImpulse = true
    }

    private fun release() {
        val item = cargo ?: return
        cargo = null
        (item as CarriedDrop).companionsCarry(false)
        if (!item.isRemoved) {
            if (!item.hasPickUpDelay()) item.setPickUpDelay(20)
            item.hasImpulse = true
        }
    }

    fun stop() {
        if (ended) return
        ended = true
        presence.release()
        release()
        if (!actor.isRemoved) halt()
    }

    private fun finish(key: String, vararg args: Any): Boolean {
        if (command == PartnerCommand.FETCH && java.lang.Boolean.getBoolean("companions.trace")) LOG.info(
            "FieldLab fetch {} ends {} ticks={} delivered={} left={} cargo={} actor={} trainer={} target={} busy={}",
            actor.pokemon.species.name, key, ticks, delivered, queue.size, cargo?.item, actor.position(), owner.position(), actor.target, actor.isBusy,
        )
        stop()
        if (!voluntary && owner.isAlive && !owner.isRemoved) owner.tellKey(key, *args)
        return false
    }

    private fun deliver(item: ItemEntity): Boolean {
        val stack = item.item
        if (!CarriedDrop.fits(owner, stack)) return finish("msg.companions.partner.inventory_full")
        val count = stack.count
        (item as CarriedDrop).companionsCarry(false)
        item.playerTouch(owner)
        if (!item.isRemoved) return finish("msg.companions.partner.deliver_partial")
        cargo = null
        delivered += count
        if (queue.isEmpty()) {
            if (!voluntary) PartnerMind.completed(owner, actor, command)
            presence.celebrate(delivery = true)
        }
        halt()
        ticks = 0
        if (queue.isEmpty()) {
            return if (delivered == 1) finish("msg.companions.partner.delivered_one")
            else finish("msg.companions.partner.delivered_many", delivered)
        }
        owner.tellKey("msg.companions.partner.delivered_next", delivered)
        return true
    }

    /** Returns false after the last transition. Called on the server thread before entity AI. */
    fun tick(): Boolean {
        if (ended) return false
        if (!voluntary) {
            HideBehind.yieldToOrder(actor)
            PartnerMind.yieldToOrder(actor)
        }
        if (owner.level() !== level || !ready(owner, actor)) return finish("msg.companions.partner.interrupted")
        if (OrderWake.waiting(actor)) return true
        // Only an existing stay/follow order may outlive the normal control radius.
        if (actor.distanceTo(owner) > RangePolicy.PARTNER_CONTROL_RANGE) {
            if (command != PartnerCommand.STAY && command != PartnerCommand.FOLLOW) return finish("msg.companions.partner.interrupted")
            if (!owner.serverLevel().isPositionEntityTicking(actor.blockPosition())) {
                presence.release()
                return true
            }
        }
        ticks++
        if (ticks == 1 && (command == PartnerCommand.COME || command == PartnerCommand.FOLLOW)) {
            presence.called()
        }
        when (command) {
            PartnerCommand.STAY, PartnerCommand.FOLLOW -> {
                val stay = command == PartnerCommand.STAY
                val goal = if (stay) point else PartnerGroup.followGoal(owner, actor)
                val radius = if (stay) 0.5 else if (walking) 1.6 else 3.2
                if (near(goal, radius)) {
                    halt()
                    presence.besideTrainer()
                } else {
                    // Take short legs even if the trainer has travelled well beyond navigation range.
                    val delta = goal.subtract(actor.position())
                    walk(if (delta.lengthSqr() > 16 * 16) actor.position().add(delta.normalize().scale(16.0)) else goal)
                }
            }
            PartnerCommand.COME -> {
                if (near(owner.position(), 1.5)) {
                    PartnerMind.completed(owner, actor, command)
                    presence.celebrate(delivery = false)
                    return finish("msg.companions.partner.arrived")
                }
                if (ticks > LEG_LIMIT) return finish("msg.companions.partner.no_path_owner")
                walk(owner.position())
            }
            PartnerCommand.FETCH -> {
                if (ticks > LEG_LIMIT) return finish("msg.companions.partner.path_blocked")
                val item = cargo
                if (item != null) {
                    if (!item.isAlive || item.item.isEmpty || item.level() !== owner.level() ||
                        !(item as CarriedDrop).companionsAllows(owner.uuid)
                    ) return finish("msg.companions.partner.item_unavailable")
                    carry(item)
                    if (near(owner.position(), 1.6) && actor.hasLineOfSight(owner)) return deliver(item)
                    walk(owner.position())
                } else {
                    while (queue.isNotEmpty() && !available(queue.first(), owner, point)) queue.removeFirst()
                    val next = queue.firstOrNull() ?: return finish("msg.companions.partner.no_more_items")
                    if (voluntary && !toy(owner, next)) return finish("msg.companions.partner.item_unavailable")
                    if (near(next.position(), 1.1) &&
                        clipBlock(actor, actor.eyePosition, next.boundingBox.center).type == HitResult.Type.MISS
                    ) {
                        halt()
                        cargo = queue.removeFirst()
                        (next as CarriedDrop).companionsCarry(true)
                        carry(next)
                        ticks = 0
                        if (!voluntary) owner.tellKey("msg.companions.partner.carrying", next.item.count, next.item.hoverName)
                    } else walk(next.position())
                }
            }
        }
        return true
    }
}
