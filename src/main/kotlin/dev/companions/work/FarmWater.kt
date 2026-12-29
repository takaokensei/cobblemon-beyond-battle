package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.Gesture
import dev.companions.PartnerOrder
import dev.companions.Turn
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs

/** Pure, Minecraft-free rules for wide-spray watering by Water-type farm partners. */
object FarmWaterPolicy {
    const val FIELD_RADIUS = 6
    const val SPRAY_RADIUS = 2
    const val WET_MOISTURE = 7
    const val LOW_MOISTURE_TRIGGER = 5

    fun needsWater(moisture: Int): Boolean = moisture in 0..LOW_MOISTURE_TRIGGER

    /**
     * Picks the tile in [dryTiles] whose square of radius [sprayRadius] covers the most dry tiles.
     * Deterministic tie-break by smallest `(x, z)`.
     */
    fun chooseSprayCenter(dryTiles: Set<Pair<Int, Int>>, sprayRadius: Int = SPRAY_RADIUS): Pair<Int, Int>? {
        if (dryTiles.isEmpty()) return null
        var best: Pair<Int, Int>? = null
        var bestCount = -1
        for (candidate in dryTiles.sortedWith(compareBy({ it.first }, { it.second }))) {
            val count = dryTiles.count {
                abs(it.first - candidate.first) <= sprayRadius &&
                    abs(it.second - candidate.second) <= sprayRadius
            }
            if (count > bestCount) {
                bestCount = count
                best = candidate
            }
        }
        return best
    }

    /** Returns every dry tile inside the square of radius [sprayRadius] around [center], deterministically sorted. */
    fun sprayTiles(
        center: Pair<Int, Int>,
        dryTiles: Set<Pair<Int, Int>>,
        sprayRadius: Int = SPRAY_RADIUS,
    ): List<Pair<Int, Int>> = dryTiles
        .filter { abs(it.first - center.first) <= sprayRadius && abs(it.second - center.second) <= sprayRadius }
        .sortedWith(compareBy({ it.first }, { it.second }))
}

/**
 * Keeps a marked farm field wet with wide sprays instead of hydrating one block at a time.
 * Honors [FieldSwitch], [Farmhand.canTouch], and [FarmTeam] block reservations.
 */
internal class FarmWater(
    val owner: ServerPlayer,
    val actor: PokemonEntity,
    val center: Vec3,
    var team: FarmTeam? = null,
) {
    private val world = owner.serverLevel()
    private val patch = mutableListOf<BlockPos>()
    private var sprayCenter: BlockPos? = null
    private var walking = false
    private var walkTicks = 0
    private var nextScan = world.gameTime + 12
    private var ended = false

    fun tick(now: Long): Boolean {
        if (ended) return false
        if (!FieldSwitch.isOn(owner) || !FieldSwitch.allowed(owner)) {
            releasePatch()
            return false
        }
        if (patch.isEmpty()) {
            if (now < nextScan) return false
            nextScan = now + SCAN_INTERVAL
            val found = findSprayPatch(world, owner, actor.pokemon.uuid, BlockPos.containing(center), team)
            if (found.isEmpty()) return false
            val claimed = found.filter { team == null || team!!.claimBlock(actor.pokemon.uuid, it) }
            if (claimed.isEmpty()) return false
            patch.addAll(claimed)
            sprayCenter = claimed[claimed.size / 2]
            walkTicks = 0
            walk(Vec3.atCenterOf(sprayCenter!!))
            return true
        }

        val target = sprayCenter ?: run {
            releasePatch()
            return false
        }
        val targetVec = Vec3.atCenterOf(target)
        walkTicks++
        if (walkTicks > APPROACH_LIMIT) {
            releasePatch()
            nextScan = now + RETRY_COOLDOWN
            return false
        }
        if (actor.position().distanceTo(targetVec) <= SPRAY_STAND_RANGE + actor.bbWidth * 0.5) {
            halt()
            actor.lookControl.setLookAt(targetVec)
            if (Turn.free(actor)) {
                dev.companions.Viewers.playGesture(actor, linkedSetOf(Gesture.HAPPY), owner)
            }
            sprayPatch(world, owner, target, patch)
            releasePatch()
            nextScan = now + SPRAY_COOLDOWN
            return true
        }
        walk(targetVec)
        return true
    }

    fun stop() {
        if (ended) return
        ended = true
        releasePatch()
        if (!actor.isRemoved) halt()
    }

    private fun releasePatch() {
        for (pos in patch) team?.releaseBlock(actor.pokemon.uuid, pos)
        patch.clear()
        sprayCenter = null
        walking = false
        walkTicks = 0
    }

    private fun halt() {
        actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
        actor.navigation.stop()
        actor.moveControl.setWantedPosition(actor.x, actor.y, actor.z, 0.0)
        actor.zza = 0f
        actor.xxa = 0f
        actor.setSpeed(0f)
        walking = false
    }

    private fun walk(goal: Vec3) {
        if (!walking || walkTicks % 10 == 0) {
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.15f, 2), 14L)
            actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.15)
            PartnerOrder.passTrainer(actor, owner)
            walking = true
        }
    }

    companion object {
        private const val SCAN_INTERVAL = 40L
        private const val SPRAY_COOLDOWN = 45L
        private const val RETRY_COOLDOWN = 50L
        private const val APPROACH_LIMIT = 180
        private const val SPRAY_STAND_RANGE = 4.5

        fun findSprayPatch(
            world: ServerLevel,
            owner: ServerPlayer,
            partnerId: UUID,
            center: BlockPos,
            team: FarmTeam? = null,
        ): List<BlockPos> {
            val r = FarmWaterPolicy.FIELD_RADIUS
            val dryByXZ = mutableMapOf<Pair<Int, Int>, BlockPos>()
            for (pos in BlockPos.betweenClosed(center.offset(-r, -2, -r), center.offset(r, 2, r))) {
                if (!world.isPositionEntityTicking(pos)) continue
                val state = world.getBlockState(pos)
                if (!state.`is`(Blocks.FARMLAND)) continue
                val moisture = state.getValue(FarmBlock.MOISTURE)
                if (!FarmWaterPolicy.needsWater(moisture)) continue
                val imm = pos.immutable()
                if (team != null && !team.canClaimBlock(partnerId, imm)) continue
                if (!Farmhand.canTouch(world, owner, imm)) continue
                dryByXZ[imm.x to imm.z] = imm
            }
            val chosenCenter = FarmWaterPolicy.chooseSprayCenter(dryByXZ.keys) ?: return emptyList()
            val tiles = FarmWaterPolicy.sprayTiles(chosenCenter, dryByXZ.keys)
            return tiles.mapNotNull { dryByXZ[it] }
        }

        fun sprayPatch(
            world: ServerLevel,
            owner: ServerPlayer,
            sprayCenter: BlockPos,
            targets: List<BlockPos>,
        ): Int {
            if (!FieldSwitch.isOn(owner) || !FieldSwitch.allowed(owner)) return 0
            var wetted = 0
            for (pos in targets) {
                if (!Farmhand.canTouch(world, owner, pos)) continue
                val state = world.getBlockState(pos)
                if (!state.`is`(Blocks.FARMLAND)) continue
                val moisture = state.getValue(FarmBlock.MOISTURE)
                if (moisture >= FarmWaterPolicy.WET_MOISTURE) continue
                if (world.setBlockAndUpdate(pos, state.setValue(FarmBlock.MOISTURE, FarmWaterPolicy.WET_MOISTURE))) {
                    wetted++
                    world.sendParticles(
                        ParticleTypes.SPLASH,
                        pos.x + 0.5, pos.y + 1.05, pos.z + 0.5,
                        6, 0.35, 0.12, 0.35, 0.08,
                    )
                    world.sendParticles(
                        ParticleTypes.DRIPPING_WATER,
                        pos.x + 0.5, pos.y + 1.25, pos.z + 0.5,
                        3, 0.30, 0.08, 0.30, 0.0,
                    )
                }
            }
            if (wetted > 0) {
                world.sendParticles(
                    ParticleTypes.CLOUD,
                    sprayCenter.x + 0.5, sprayCenter.y + 1.4, sprayCenter.z + 0.5,
                    10, 1.2, 0.25, 1.2, 0.03,
                )
                world.playSound(null, sprayCenter, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.65f, 1.15f)
            }
            return wetted
        }
    }
}
