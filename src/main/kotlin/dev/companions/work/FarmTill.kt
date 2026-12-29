package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.brigadier.arguments.IntegerArgumentType
import dev.companions.Gesture
import dev.companions.PartnerOrder
import dev.companions.Turn
import java.util.UUID
import kotlin.math.abs
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.commands.Commands
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.Vec3

/** Pure, Minecraft-free rules for Ground/Rock partners opening farmland around a marked field. */
object FarmTillPolicy {
    const val DEFAULT_RADIUS = 4
    const val MIN_RADIUS = 1
    const val MAX_RADIUS = 8
    const val WATER_REACH = 4

    private val TILL_TYPES = setOf("ground", "rock")
    private val SOIL_IDS = setOf(
        "minecraft:dirt",
        "minecraft:grass_block",
        "minecraft:dirt_path",
        "minecraft:coarse_dirt",
    )

    fun clampRadius(radius: Int): Int = radius.coerceIn(MIN_RADIUS, MAX_RADIUS)

    fun isTillType(types: Collection<String>): Boolean =
        types.any { it.lowercase() in TILL_TYPES }

    fun isWithinField(cx: Int, cz: Int, x: Int, z: Int, radius: Int): Boolean {
        val r = clampRadius(radius)
        return abs(x - cx) <= r && abs(z - cz) <= r
    }

    /** Vanilla farmland hydration: water within 4 blocks horizontally, same Y or 1 block higher. */
    fun isWaterInReach(wx: Int, wy: Int, wz: Int, x: Int, y: Int, z: Int): Boolean =
        abs(wx - x) <= WATER_REACH && abs(wz - z) <= WATER_REACH && (wy == y || wy == y + 1)

    fun isSoilId(blockId: String): Boolean = blockId in SOIL_IDS

    fun nextBlockId(currentBlockId: String): String? = when (currentBlockId) {
        "minecraft:coarse_dirt" -> "minecraft:dirt"
        "minecraft:dirt", "minecraft:grass_block", "minecraft:dirt_path" -> "minecraft:farmland"
        else -> null
    }
}

/**
 * Drives one Ground or Rock partner turning watered soil around a marked field into farmland,
 * one block at a time, up to the trainer's configured field radius.
 * Respects [FieldSwitch], [Farmhand.canTouch], and [FarmTeam] block reservations.
 */
internal class FarmTill(
    val owner: ServerPlayer,
    val actor: PokemonEntity,
    val center: Vec3,
    var team: FarmTeam? = null,
) {
    private val world = owner.serverLevel()
    private var target: BlockPos? = null
    private var ticks = 0
    private var nextScan = world.gameTime + 10
    private var walking = false
    private var ended = false

    fun tick(now: Long): Boolean {
        if (ended) return false
        if (!FieldSwitch.isOn(owner) || !FieldSwitch.allowed(owner)) {
            releaseTarget()
            return false
        }
        val current = target
        if (current != null) {
            ticks++
            if (ticks > LEG_LIMIT || !stillTillable(world, owner, current)) {
                releaseTarget()
                nextScan = now + 20
                return false
            }
            val dest = Vec3.atCenterOf(current)
            if (actor.position().distanceTo(dest) <= 2.3 + actor.bbWidth * 0.5) {
                halt()
                actor.lookControl.setLookAt(dest)
                if (tillBlock(world, owner, actor, current)) {
                    releaseTarget()
                    nextScan = now + STEP_DELAY_TICKS
                    return true
                }
                releaseTarget()
                nextScan = now + 40
                return false
            }
            walk(dest)
            return true
        }
        if (now < nextScan) return false
        nextScan = now + 40
        val radius = radiusFor(owner.uuid)
        val next = findNextSoil(world, owner, actor.pokemon.uuid, BlockPos.containing(center), radius, team)
            ?: return false
        if (team != null && !team!!.claimBlock(actor.pokemon.uuid, next)) return false
        target = next
        ticks = 0
        walk(Vec3.atCenterOf(next))
        return true
    }

    fun stop() {
        if (ended) return
        ended = true
        releaseTarget()
        if (!actor.isRemoved) halt()
    }

    private fun releaseTarget() {
        val t = target ?: return
        target = null
        team?.releaseBlock(actor.pokemon.uuid, t)
        ticks = 0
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
        if (!walking || ticks % 8 == 0) {
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.15f, 1), 14L)
            actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.15)
            PartnerOrder.passTrainer(actor, owner)
            walking = true
        }
    }

    companion object {
        private const val LEG_LIMIT = 180
        private const val STEP_DELAY_TICKS = 24L
        private val radii = mutableMapOf<UUID, Int>()

        fun radiusFor(ownerId: UUID): Int = radii[ownerId] ?: FarmTillPolicy.DEFAULT_RADIUS

        fun setRadius(owner: ServerPlayer, radius: Int): Int {
            val clamped = FarmTillPolicy.clampRadius(radius)
            radii[owner.uuid] = clamped
            owner.displayClientMessage(
                Component.translatable("work.companions.farm_size", clamped * 2 + 1, clamped * 2 + 1),
                true,
            )
            return 1
        }

        fun register() {
            CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
                dispatcher.register(
                    Commands.literal("companionsfarm").then(
                        Commands.literal("size").then(
                            Commands.argument("radius", IntegerArgumentType.integer(FarmTillPolicy.MIN_RADIUS, FarmTillPolicy.MAX_RADIUS))
                                .executes { setRadius(it.source.playerOrException, IntegerArgumentType.getInteger(it, "radius")) },
                        ),
                    ),
                )
            }
            ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
                radii.remove(handler.player.uuid)
            }
            ServerLifecycleEvents.SERVER_STOPPED.register {
                radii.clear()
            }
        }

        private fun isSoilBlock(world: ServerLevel, pos: BlockPos): Boolean {
            val block = world.getBlockState(pos).block
            return block === Blocks.DIRT ||
                block === Blocks.GRASS_BLOCK ||
                block === Blocks.DIRT_PATH ||
                block === Blocks.COARSE_DIRT
        }

        fun hasWaterNear(world: ServerLevel, pos: BlockPos): Boolean {
            for (dy in 0..1) {
                for (dx in -FarmTillPolicy.WATER_REACH..FarmTillPolicy.WATER_REACH) {
                    for (dz in -FarmTillPolicy.WATER_REACH..FarmTillPolicy.WATER_REACH) {
                        val check = pos.offset(dx, dy, dz)
                        if (!world.isPositionEntityTicking(check)) continue
                        if (world.getFluidState(check).`is`(Fluids.WATER)) return true
                    }
                }
            }
            return false
        }

        private fun touchesFarmland(world: ServerLevel, pos: BlockPos): Boolean =
            listOf(pos.north(), pos.south(), pos.east(), pos.west()).any {
                world.getBlockState(it).block is FarmBlock
            }

        private fun stillTillable(world: ServerLevel, owner: ServerPlayer, pos: BlockPos): Boolean =
            world.isPositionEntityTicking(pos) &&
                isSoilBlock(world, pos) &&
                world.getBlockState(pos.above()).isAir &&
                hasWaterNear(world, pos) &&
                Farmhand.canTouch(world, owner, pos)

        fun findNextSoil(
            world: ServerLevel,
            owner: ServerPlayer,
            partnerId: UUID,
            centerCropPos: BlockPos,
            radius: Int = FarmTillPolicy.DEFAULT_RADIUS,
            team: FarmTeam? = null,
        ): BlockPos? {
            val r = FarmTillPolicy.clampRadius(radius)
            val soilY = centerCropPos.y - 1
            val candidates = mutableListOf<BlockPos>()
            for (dx in -r..r) {
                for (dz in -r..r) {
                    val pos = BlockPos(centerCropPos.x + dx, soilY, centerCropPos.z + dz)
                    if (!FarmTillPolicy.isWithinField(centerCropPos.x, centerCropPos.z, pos.x, pos.z, r)) continue
                    if (team != null && !team.canClaimBlock(partnerId, pos)) continue
                    if (stillTillable(world, owner, pos)) candidates += pos
                }
            }
            return candidates.sortedWith(
                compareByDescending<BlockPos> { touchesFarmland(world, it) }
                    .thenBy { it.distSqr(BlockPos(centerCropPos.x, soilY, centerCropPos.z)) },
            ).firstOrNull()
        }

        fun tillBlock(world: ServerLevel, owner: ServerPlayer, actor: PokemonEntity, pos: BlockPos): Boolean {
            if (!stillTillable(world, owner, pos)) return false
            val oldState = world.getBlockState(pos)
            val next = if (oldState.block === Blocks.COARSE_DIRT) {
                Blocks.DIRT.defaultBlockState()
            } else {
                Blocks.FARMLAND.defaultBlockState()
            }
            if (!world.setBlockAndUpdate(pos, next)) return false
            world.playSound(null, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 0.85f, 0.9f)
            world.sendParticles(
                BlockParticleOption(ParticleTypes.BLOCK, oldState),
                pos.x + 0.5, pos.y + 1.05, pos.z + 0.5,
                10, 0.25, 0.08, 0.25, 0.05,
            )
            if (Turn.free(actor)) {
                dev.companions.Viewers.playGesture(actor, linkedSetOf(Gesture.SHAKE), owner)
            }
            return true
        }
    }
}
