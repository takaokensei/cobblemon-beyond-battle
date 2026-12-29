package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.FenceGateBlock
import net.minecraft.world.phys.Vec3
import java.util.UUID
import java.util.WeakHashMap
import kotlin.math.cos
import kotlin.math.sin

object PartnerGroupPolicy {
    const val MIN_PARTNER_SPACING = 1.35
    const val TRAINER_BUFFER = 1.8
    const val MAX_GROUP_RADIUS = 6.5

    // Loose arc behind the trainer: (forward, right) in blocks. Every pair is >= 2.2 blocks apart.
    private val FORMATION = listOf(
        -2.2 to -1.8,
        -2.2 to 1.8,
        -3.6 to 0.0,
        -3.8 to -2.6,
        -3.8 to 2.6,
        -5.2 to 0.0,
    )

    fun slotOffset(index: Int, yawDeg: Float): Vec3 {
        val (forwardDist, rightDist) = FORMATION[Math.floorMod(index, FORMATION.size)]
        val rad = Math.toRadians(yawDeg.toDouble())
        val fx = -sin(rad)
        val fz = cos(rad)
        val rx = -cos(rad)
        val rz = -sin(rad)
        return Vec3(fx * forwardDist + rx * rightDist, 0.0, fz * forwardDist + rz * rightDist)
    }

    fun horizontalDistance(a: Vec3, b: Vec3): Double {
        val dx = a.x - b.x
        val dz = a.z - b.z
        return kotlin.math.sqrt(dx * dx + dz * dz)
    }

    fun needsAdjustment(
        actorPos: Vec3,
        trainerPos: Vec3,
        peerPositions: List<Vec3>,
        inDoorway: Boolean,
    ): Boolean {
        if (inDoorway) return true
        val trainerDist = horizontalDistance(actorPos, trainerPos)
        if (trainerDist < TRAINER_BUFFER || trainerDist > MAX_GROUP_RADIUS) return true
        return peerPositions.any { horizontalDistance(actorPos, it) < MIN_PARTNER_SPACING }
    }

    /**
     * Picks the nearest walkable block to [ideal] that is not in a doorway, not already claimed in [occupied],
     * and stays outside [TRAINER_BUFFER] of [trainer] whenever possible.
     */
    fun findClearSlot(
        ideal: Vec3,
        trainer: Vec3,
        occupied: Set<BlockPos>,
        isWalkable: (BlockPos) -> Boolean,
        isDoorway: (BlockPos) -> Boolean,
    ): BlockPos {
        val base = BlockPos.containing(ideal)
        var fallback: BlockPos? = null
        val candidates = mutableListOf<BlockPos>()
        for (radius in 0..3) {
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (kotlin.math.abs(dx) != radius && kotlin.math.abs(dz) != radius) continue
                    for (dy in intArrayOf(0, 1, -1)) {
                        candidates += base.offset(dx, dy, dz)
                    }
                }
            }
        }
        candidates.sortBy { pos ->
            val cx = pos.x + 0.5
            val cz = pos.z + 0.5
            (cx - ideal.x) * (cx - ideal.x) + (cz - ideal.z) * (cz - ideal.z)
        }
        for (pos in candidates) {
            if (pos in occupied) continue
            if (!isWalkable(pos)) continue
            if (isDoorway(pos)) continue
            val center = Vec3(pos.x + 0.5, pos.y.toDouble(), pos.z + 0.5)
            val farFromPeers = occupied.none { other ->
                horizontalDistance(center, Vec3(other.x + 0.5, other.y.toDouble(), other.z + 0.5)) < MIN_PARTNER_SPACING
            }
            if (horizontalDistance(center, trainer) >= TRAINER_BUFFER && farFromPeers) {
                return pos
            }
            if (fallback == null) fallback = pos
        }
        return fallback ?: base
    }
}

/**
 * Keeps up to six out-of-ball partners walking in a loose group behind their trainer without
 * crowding the trainer, blocking doorways, or stacking on the same block.
 */
object PartnerGroup {
    private val walkTargets = WeakHashMap<PokemonEntity, WalkTarget>()
    private val orderQuietUntil = WeakHashMap<PokemonEntity, Int>()

    fun register() {
        ServerTickEvents.START_SERVER_TICK.register(::tick)
        ServerLifecycleEvents.SERVER_STOPPING.register { clear() }
    }

    fun clear() {
        walkTargets.clear()
        orderQuietUntil.clear()
    }

    fun yieldToOrder(actor: PokemonEntity) {
        val prev = walkTargets.remove(actor)
        if (prev != null && !actor.isRemoved && actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, prev)) {
            actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
        }
        orderQuietUntil[actor] = actor.tickCount + 20
    }

    fun isDoorBlock(level: ServerLevel, pos: BlockPos): Boolean {
        if (!level.hasChunkAt(pos)) return false
        val state = level.getBlockState(pos)
        return state.block is DoorBlock || state.block is FenceGateBlock
    }

    /** True if [pos] is a door/gate itself or directly adjacent to one (the doorway threshold). */
    fun isDoorway(level: ServerLevel, pos: BlockPos): Boolean {
        if (isDoorBlock(level, pos) || isDoorBlock(level, pos.above())) return true
        for (dir in Direction.Plane.HORIZONTAL) {
            val adj = pos.relative(dir)
            if (isDoorBlock(level, adj) || isDoorBlock(level, adj.above())) return true
        }
        return false
    }

    fun isWalkable(level: ServerLevel, pos: BlockPos): Boolean {
        if (!level.hasChunkAt(pos)) return false
        val below = pos.below()
        if (level.getBlockState(below).getCollisionShape(level, below).isEmpty) return false
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty) return false
        return level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty
    }

    /** For a single partner outside a doorway, follow the trainer directly; for 2+, use loose group slots. */
    fun followGoal(owner: ServerPlayer, actor: PokemonEntity): Vec3 {
        val partners = outPartners(owner)
        if (partners.size <= 1 && !isDoorway(owner.serverLevel(), actor.blockPosition())) return owner.position()
        val slots = assignSlots(owner, partners)
        return slots[actor.uuid] ?: owner.position()
    }

    /** Computes the loose-group slot for [actor] among [owner]'s active out-of-ball partners. */
    fun slotFor(owner: ServerPlayer, actor: PokemonEntity): Vec3 {
        val partners = outPartners(owner)
        val slots = assignSlots(owner, partners)
        return slots[actor.uuid] ?: owner.position().add(PartnerGroupPolicy.slotOffset(0, owner.yRot))
    }

    /** Assigns unique, non-doorway, non-stacked slots for all given [partners] around [owner]. */
    fun assignSlots(owner: ServerPlayer, partners: List<PokemonEntity>): Map<UUID, Vec3> {
        val level = owner.serverLevel()
        val ordered = partners.sortedBy { it.uuid }
        val occupied = mutableSetOf<BlockPos>()
        val result = linkedMapOf<UUID, Vec3>()
        for ((idx, partner) in ordered.withIndex()) {
            val ideal = owner.position().add(PartnerGroupPolicy.slotOffset(idx, owner.yRot))
            val clear = PartnerGroupPolicy.findClearSlot(
                ideal = ideal,
                trainer = owner.position(),
                occupied = occupied,
                isWalkable = { isWalkable(level, it) },
                isDoorway = { isDoorway(level, it) },
            )
            occupied += clear
            result[partner.uuid] = Vec3(clear.x + 0.5, clear.y.toDouble(), clear.z + 0.5)
        }
        return result
    }

    /** Arranges idle/following partners into their loose group; returns the assigned slot map. */
    fun arrange(owner: ServerPlayer, partners: List<PokemonEntity>): Map<UUID, Vec3> {
        if (partners.isEmpty()) return emptyMap()
        val level = owner.serverLevel()
        val slots = assignSlots(owner, partners)
        for (partner in partners) {
            if (!PartnerOrder.ready(owner, partner) || Turn.ordered(partner)) continue
            val quiet = orderQuietUntil[partner]
            if (quiet != null) {
                if (partner.tickCount < quiet) continue
                orderQuietUntil.remove(partner)
            }
            val peers = partners.filter { it !== partner }.map { it.position() }
            val inDoor = isDoorway(level, partner.blockPosition())
            if (!PartnerGroupPolicy.needsAdjustment(partner.position(), owner.position(), peers, inDoor)) continue

            val dest = slots[partner.uuid] ?: continue
            val walk = WalkTarget(dest, 1.05f, 0)
            partner.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, walk, 16L)
            partner.navigation.moveTo(dest.x, dest.y, dest.z, 1.05)
            walkTargets[partner] = walk
        }
        return slots
    }

    private fun outPartners(owner: ServerPlayer): List<PokemonEntity> =
        Cobblemon.storage.getParty(owner)
            .mapNotNull { it.entity }
            .filter {
                it.isAlive && !it.isRemoved && it.level() === owner.level() &&
                    it.distanceTo(owner) <= RangePolicy.PARTNER_CONTROL_RANGE
            }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        if (now % 5L != 0L) return
        for (owner in server.playerList.players) {
            if (!owner.isAlive || owner.isRemoved || owner.isSpectator) continue
            val partners = outPartners(owner)
            if (partners.isEmpty()) continue
            val level = owner.serverLevel()
            if (partners.size >= 2 || isDoorway(level, partners[0].blockPosition())) {
                arrange(owner, partners)
            }
        }
    }
}
