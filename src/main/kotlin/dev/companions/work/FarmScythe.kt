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
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.phys.Vec3

/** Pure, Minecraft-free rules for fast blade harvesters (like Scyther) cutting rows of ripe crops. */
object FarmScythePolicy {
    const val MAX_ROW_LENGTH = 5
    const val MIN_BLADE_SPEED = 70

    private val BLADE_SPECIES = setOf(
        "scyther", "scizor", "kleavor", "kabutops", "gallade", "sceptile",
        "leavanny", "bisharp", "kingambit", "ceruledge", "absol", "farfetchd",
        "sirfetchd", "beedrill", "kricketune", "zangoose", "weavile", "sneasler",
        "kartana", "lokix",
    )

    private val BLADE_MOVES = setOf(
        "cut", "slash", "xscissor", "nightslash", "leafblade", "furycutter",
        "razorleaf", "airslash", "aerialace", "psychocut", "sacredsword",
        "falseswipe", "solarblade", "crosspoison", "metalclaw", "shadowclaw",
        "dragonclaw",
    )

    fun isBladeHarvester(species: String, moves: Collection<String>, speed: Int = 0): Boolean {
        val cleanSpecies = species.lowercase().replace(" ", "").replace("-", "")
        if (cleanSpecies in BLADE_SPECIES) return true
        if (speed < MIN_BLADE_SPEED) return false
        return moves.any { m ->
            m.lowercase().replace(" ", "").replace("-", "").replace("_", "") in BLADE_MOVES
        }
    }

    fun isBladeActor(actor: PokemonEntity): Boolean {
        val mon = actor.pokemon
        val moves = (0..3).mapNotNull { mon.moveSet[it]?.name }
        return isBladeHarvester(mon.species.name, moves, mon.speed)
    }

    /**
     * Picks the longest contiguous straight horizontal row (E/W or N/S) of ripe `(x, z)` tiles,
     * capped at [maxLen]. Deterministic tie-break by smallest start `(x, z)`.
     */
    fun chooseBestRow(ripe: Set<Pair<Int, Int>>, maxLen: Int = MAX_ROW_LENGTH): List<Pair<Int, Int>> {
        if (ripe.isEmpty() || maxLen <= 0) return emptyList()
        var best = emptyList<Pair<Int, Int>>()
        val sorted = ripe.sortedWith(compareBy({ it.first }, { it.second }))
        for (start in sorted) {
            for ((dx, dz) in listOf(1 to 0, 0 to 1)) {
                val prev = (start.first - dx) to (start.second - dz)
                if (prev in ripe) continue
                val run = mutableListOf<Pair<Int, Int>>()
                var cur = start
                while (cur in ripe && run.size < maxLen) {
                    run += cur
                    cur = (cur.first + dx) to (cur.second + dz)
                }
                if (run.size > best.size) best = run
            }
        }
        return best
    }
}

/**
 * Drives a fast blade harvester (such as Scyther) to cut a contiguous row of ripe crops in one dash.
 * Replants using one seed from each crop's own drops (never invents seeds), honors [FieldSwitch],
 * [Farmhand.canTouch], and [FarmTeam] block reservations.
 */
internal class FarmScythe(
    val owner: ServerPlayer,
    val actor: PokemonEntity,
    val center: Vec3,
    var team: FarmTeam? = null,
) {
    private val world = owner.serverLevel()
    private val row = mutableListOf<BlockPos>()
    private var rowIndex = 0
    private var dashing = false
    private var stepTicks = 0
    private var walkTicks = 0
    private var walking = false
    private var nextScan = world.gameTime + 10
    private var ended = false

    fun tick(now: Long): Boolean {
        if (ended) return false
        if (!FieldSwitch.isOn(owner) || !FieldSwitch.allowed(owner)) {
            releaseRow()
            return false
        }
        if (row.isEmpty()) {
            if (now < nextScan) return false
            nextScan = now + 35
            val found = findBestRow(world, owner, actor.pokemon.uuid, BlockPos.containing(center), team)
            if (found.isEmpty()) return false
            val claimed = found.filter { team == null || team!!.claimBlock(actor.pokemon.uuid, it) }
            if (claimed.isEmpty()) return false
            row.addAll(claimed)
            rowIndex = 0
            dashing = false
            walkTicks = 0
            stepTicks = 0
            walk(Vec3.atCenterOf(row[0]))
            return true
        }

        if (!dashing) {
            walkTicks++
            val entry = row[0]
            val entryVec = Vec3.atCenterOf(entry)
            if (walkTicks > APPROACH_LIMIT) {
                releaseRow()
                nextScan = now + 40
                return false
            }
            if (actor.position().distanceTo(entryVec) <= 2.3 + actor.bbWidth * 0.5) {
                halt()
                dashing = true
                stepTicks = 0
                if (Turn.free(actor)) {
                    dev.companions.Viewers.playGesture(actor, linkedSetOf(Gesture.SHAKE), owner)
                }
            } else {
                walk(entryVec)
            }
            return true
        }

        // Dash cut one crop per STEP_INTERVAL ticks straight through the row.
        stepTicks++
        if (stepTicks < STEP_INTERVAL) return true
        stepTicks = 0
        if (rowIndex >= row.size) {
            releaseRow()
            nextScan = now + ROW_COOLDOWN_TICKS
            return false
        }
        val pos = row[rowIndex++]
        val dest = Vec3.atCenterOf(pos)
        actor.lookControl.setLookAt(dest)
        val delta = dest.subtract(actor.position()).let { Vec3(it.x, 0.0, it.z) }
        if (delta.lengthSqr() > 0.04) {
            val step = delta.normalize().scale(0.45)
            actor.deltaMovement = Vec3(step.x, actor.deltaMovement.y, step.z)
            actor.hasImpulse = true
        }
        cutCrop(world, owner, actor, pos)
        team?.releaseBlock(actor.pokemon.uuid, pos)
        if (rowIndex >= row.size) {
            releaseRow()
            nextScan = now + ROW_COOLDOWN_TICKS
        }
        return true
    }

    fun stop() {
        if (ended) return
        ended = true
        releaseRow()
        if (!actor.isRemoved) halt()
    }

    private fun releaseRow() {
        for (pos in row) team?.releaseBlock(actor.pokemon.uuid, pos)
        row.clear()
        rowIndex = 0
        dashing = false
        walking = false
        walkTicks = 0
        stepTicks = 0
    }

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
        if (!walking || walkTicks % 8 == 0) {
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.4f, 1), 12L)
            actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.4)
            PartnerOrder.passTrainer(actor, owner)
            walking = true
        }
    }

    companion object {
        private const val APPROACH_LIMIT = 180
        private const val STEP_INTERVAL = 4
        private const val ROW_COOLDOWN_TICKS = 36L

        fun findBestRow(
            world: ServerLevel,
            owner: ServerPlayer,
            partnerId: java.util.UUID,
            center: BlockPos,
            team: FarmTeam? = null,
        ): List<BlockPos> {
            val byXZ = mutableMapOf<Pair<Int, Int>, BlockPos>()
            for (pos in BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 2, 6))) {
                if (!world.isPositionEntityTicking(pos)) continue
                val state = world.getBlockState(pos)
                val block = state.block
                if (block !is CropBlock || !block.isMaxAge(state)) continue
                val imm = pos.immutable()
                if (team != null && !team.canClaimBlock(partnerId, imm)) continue
                if (!Farmhand.canTouch(world, owner, imm)) continue
                byXZ[imm.x to imm.z] = imm
            }
            val chosen = FarmScythePolicy.chooseBestRow(byXZ.keys)
            return chosen.mapNotNull { byXZ[it] }
        }

        fun cutCrop(world: ServerLevel, owner: ServerPlayer, actor: PokemonEntity, pos: BlockPos): Boolean {
            if (!FieldSwitch.isOn(owner) || !FieldSwitch.allowed(owner)) return false
            if (!Farmhand.canTouch(world, owner, pos)) return false
            val state = world.getBlockState(pos)
            val block = state.block
            if (block !is CropBlock || !block.isMaxAge(state)) return false
            val drops = Block.getDrops(state, world, pos, null, actor, ItemStack.EMPTY)
            val seed = drops.firstOrNull { it.`is`(block.asItem()) }
            val next = if (seed != null) block.getStateForAge(0) else Blocks.AIR.defaultBlockState()
            if (!world.setBlockAndUpdate(pos, next)) return false
            seed?.shrink(1)
            drops.filterNot { it.isEmpty }.forEach { Block.popResource(world, pos, it) }
            world.levelEvent(2001, pos, Block.getId(state))
            world.sendParticles(
                ParticleTypes.SWEEP_ATTACK,
                pos.x + 0.5, pos.y + 0.45, pos.z + 0.5,
                1, 0.0, 0.0, 0.0, 0.0,
            )
            world.playSound(null, pos, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.BLOCKS, 0.55f, 1.35f)
            return true
        }
    }
}
