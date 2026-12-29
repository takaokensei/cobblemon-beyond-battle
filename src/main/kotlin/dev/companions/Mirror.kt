package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.work.Trip
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.FluidTags
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

internal enum class MirrorPhase { APPROACHING, GAZING }

internal enum class MirrorReaction { CURIOUS, PLEASED, STARTLED }

/** Pure rules for choosing when and how a partner visits the water's edge. */
internal object MirrorPolicy {
    const val SCAN_RADIUS = 8
    const val TRAINER_RANGE_SQR = 100.0
    const val APPROACH_LIMIT_TICKS = 140
    const val MIN_STAY_TICKS = 140
    const val MAX_STAY_TICKS = 220
    const val COOLDOWN_TICKS = 500
    const val ARRIVAL_DISTANCE = 0.9
    const val LEAN_INTERVAL_TICKS = 48
    const val REACTION_TICK = 48

    private val CURIOUS_NATURES = setOf("naive", "quirky", "mild", "rash", "hasty", "sassy", "impish", "lax")
    private val PLEASED_NATURES = setOf("calm", "gentle", "modest", "relaxed", "quiet", "jolly", "careful", "docile", "serious")

    fun canStart(
        ready: Boolean,
        inWater: Boolean,
        away: Boolean,
        hasActivity: Boolean,
        turnFree: Boolean,
        cooldownReady: Boolean,
    ) = ready && !inWater && !away && !hasActivity && turnFree && cooldownReady

    fun stayTicks(roll: Double): Int {
        val clamped = roll.coerceIn(0.0, 1.0)
        return MIN_STAY_TICKS + ((MAX_STAY_TICKS - MIN_STAY_TICKS) * clamped).roundToInt()
    }

    fun reachedEdge(horizontalDistance: Double, verticalDelta: Double, halfWidth: Double) =
        horizontalDistance <= ARRIVAL_DISTANCE + halfWidth && verticalDelta <= 1.25

    fun shouldGiveUpApproach(approachTicks: Int) = approachTicks >= APPROACH_LIMIT_TICKS

    fun isDoneGazing(gazeTicks: Int, stayDuration: Int) = gazeTicks >= stayDuration

    fun shouldReact(gazeTicks: Int) = gazeTicks == REACTION_TICK

    fun shouldLean(gazeTicks: Int) =
        gazeTicks == 0 || (gazeTicks > REACTION_TICK && (gazeTicks - REACTION_TICK) % LEAN_INTERVAL_TICKS == 0)

    fun reaction(natureId: String): MirrorReaction = when (natureId.lowercase()) {
        in CURIOUS_NATURES -> MirrorReaction.CURIOUS
        in PLEASED_NATURES -> MirrorReaction.PLEASED
        else -> MirrorReaction.STARTLED
    }

    fun gestureFor(reaction: MirrorReaction): String = when (reaction) {
        MirrorReaction.CURIOUS -> Gesture.CURIOUS
        MirrorReaction.PLEASED -> Gesture.HAPPY
        MirrorReaction.STARTLED -> Gesture.SHAKE
    }
}

/**
 * A partner notices calm water nearby, walks to the dry bank, leans over to look at its reflection,
 * reacts by nature, and stays for several seconds. Trainer orders always win immediately.
 */
internal object Mirror {
    private const val SCAN_TICKS = 20L
    private const val MAX_PATH_PROBES = 8
    private const val WALK_SPEED = 0.95

    private data class EdgeSpot(val stand: BlockPos, val water: BlockPos)

    private val moments = WeakHashMap<PokemonEntity, Moment>()
    private val nextAt = WeakHashMap<PokemonEntity, Int>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            for ((actor, moment) in moments.toMap()) {
                if (!valid(moment.trainer, actor) || AwayPartners.contains(actor.uuid) || !moment.tick()) {
                    finish(actor, moment)
                }
            }
            for (trainer in server.playerList.players) {
                if ((now + trainer.id) % SCAN_TICKS != 0L) continue
                for (pokemon in Cobblemon.storage.getParty(trainer)) {
                    val actor = pokemon.entity ?: continue
                    tryStart(trainer, actor)
                }
            }
        }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) cancel(entity)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            moments.keys.toList().forEach(::cancel)
            nextAt.clear()
        }
    }

    /** Triggers a water-edge visit immediately when conditions allow (used by GameTests). */
    fun notice(trainer: ServerPlayer, actor: PokemonEntity): Boolean = tryStart(trainer, actor)

    fun isActive(actor: PokemonEntity) = actor in moments

    fun phase(actor: PokemonEntity): MirrorPhase? = moments[actor]?.phase

    fun cancel(actor: PokemonEntity) {
        val moment = moments[actor] ?: return
        finish(actor, moment)
    }

    private fun tryStart(trainer: ServerPlayer, actor: PokemonEntity): Boolean {
        if (actor in moments || !valid(trainer, actor)) return false
        val calm = PartnerMind.mood(actor).let { it == null || it == PartnerMood.CALM }
        if (!calm) return false
        if (!MirrorPolicy.canStart(
                ready = true,
                inWater = actor.isInWater,
                away = AwayPartners.contains(actor.uuid),
                hasActivity = PartnerMind.activity(actor) != null,
                turnFree = Turn.free(actor),
                cooldownReady = actor.tickCount >= (nextAt[actor] ?: 0),
            )
        ) return false

        val spot = findWaterEdge(actor) ?: return false
        val stayDuration = MirrorPolicy.stayTicks(actor.random.nextDouble())
        if (!Turn.take(actor, MirrorPolicy.APPROACH_LIMIT_TICKS + stayDuration, "reflection")) return false
        PartnerMind.yieldToOrder(actor)

        val moment = Moment(trainer, actor, spot.stand, spot.water, stayDuration)
        moments[actor] = moment
        if (!moment.tick()) {
            finish(actor, moment)
            return false
        }
        return true
    }

    private fun valid(trainer: ServerPlayer, actor: PokemonEntity) =
        PartnerOrder.ready(trainer, actor) && !Turn.ordered(actor) &&
            actor.distanceToSqr(trainer) <= MirrorPolicy.TRAINER_RANGE_SQR

    private fun isCalmWater(level: Level, pos: BlockPos): Boolean {
        if (!level.hasChunkAt(pos)) return false
        val fluid = level.getFluidState(pos)
        return fluid.`is`(FluidTags.WATER) && fluid.isSource && level.getBlockState(pos.above()).isAir
    }

    private fun isSafeBank(level: Level, stand: BlockPos): Boolean {
        if (!level.hasChunkAt(stand)) return false
        val floor = stand.below()
        val floorState = level.getBlockState(floor)
        if (floorState.getCollisionShape(level, floor).isEmpty || floorState.`is`(Blocks.MAGMA_BLOCK)) return false
        if (!level.getFluidState(floor).isEmpty || !level.getFluidState(stand).isEmpty) return false
        if (!level.getBlockState(stand).getCollisionShape(level, stand).isEmpty) return false
        if (!level.getBlockState(stand.above()).getCollisionShape(level, stand.above()).isEmpty) return false
        return true
    }

    private fun findWaterEdge(actor: PokemonEntity): EdgeSpot? {
        val level = actor.level()
        val center = actor.blockPosition()
        val candidates = LinkedHashMap<BlockPos, EdgeSpot>()
        val radius = MirrorPolicy.SCAN_RADIUS

        for (pos in BlockPos.betweenClosed(center.offset(-radius, -2, -radius), center.offset(radius, 1, radius))) {
            if (!isCalmWater(level, pos)) continue
            val water = pos.immutable()
            for (dir in Direction.Plane.HORIZONTAL) {
                for (dy in intArrayOf(1, 0)) {
                    val stand = water.relative(dir).above(dy)
                    if (stand in candidates || !isSafeBank(level, stand)) continue
                    val eyeFromBank = Vec3(stand.x + 0.5, stand.y + 0.65, stand.z + 0.5)
                    val waterTop = Vec3(water.x + 0.5, water.y + 0.9, water.z + 0.5)
                    if (clipBlock(actor, eyeFromBank, waterTop).type != HitResult.Type.MISS) continue
                    candidates[stand] = EdgeSpot(stand, water)
                }
            }
        }
        if (candidates.isEmpty()) return null

        val sorted = candidates.values.sortedBy { actor.distanceToSqr(Vec3.atBottomCenterOf(it.stand)) }
        var probes = 0
        for (spot in sorted) {
            val standCenter = Vec3.atBottomCenterOf(spot.stand)
            val horiz = hypot(actor.x - standCenter.x, actor.z - standCenter.z)
            if (MirrorPolicy.reachedEdge(horiz, abs(actor.y - standCenter.y), actor.bbWidth * 0.5)) return spot
            if (probes >= MAX_PATH_PROBES) break
            probes++
            val path = actor.navigation.createPath(spot.stand, 0)
            if (path != null && path.canReach()) return spot
        }
        return null
    }

    private fun finish(actor: PokemonEntity, moment: Moment) {
        if (!moments.remove(actor, moment)) return
        moment.release(keepMovement = Turn.ordered(actor))
        Turn.done(actor)
        nextAt[actor] = actor.tickCount + MirrorPolicy.COOLDOWN_TICKS
    }

    private class Moment(
        val trainer: ServerPlayer,
        private val actor: PokemonEntity,
        private val stand: BlockPos,
        private val water: BlockPos,
        private val stayDuration: Int,
    ) {
        private val standCenter = Vec3.atBottomCenterOf(stand)
        private val waterSurface = Vec3(water.x + 0.5, water.y + 0.85, water.z + 0.5)
        private val presence = PartnerPresence(trainer, actor)
        var phase = MirrorPhase.APPROACHING
            private set
        private var approachTicks = 0
        private var gazeTicks = 0

        fun tick(): Boolean {
            if (actor.isRemoved || trainer.isRemoved || trainer.level() !== actor.level()) return false
            if (actor.isInWater || !isCalmWater(actor.level(), water)) return false

            return when (phase) {
                MirrorPhase.APPROACHING -> tickApproach()
                MirrorPhase.GAZING -> tickGaze()
            }
        }

        private fun tickApproach(): Boolean {
            val horiz = hypot(actor.x - standCenter.x, actor.z - standCenter.z)
            val vert = abs(actor.y - standCenter.y)
            if (MirrorPolicy.reachedEdge(horiz, vert, actor.bbWidth * 0.5)) {
                phase = MirrorPhase.GAZING
                actor.navigation.stop()
                Trip.hold(actor)
                Turn.hold(actor, stayDuration)
                return tickGaze()
            }
            if (MirrorPolicy.shouldGiveUpApproach(approachTicks)) return false
            if (approachTicks == 0 || approachTicks % 8 == 0 || actor.navigation.isDone) {
                actor.brain.setMemoryWithExpiry(
                    MemoryModuleType.WALK_TARGET,
                    WalkTarget(standCenter, WALK_SPEED.toFloat(), 0),
                    10L,
                )
                actor.navigation.moveTo(standCenter.x, standCenter.y, standCenter.z, WALK_SPEED)
            }
            actor.lookControl.setLookAt(waterSurface.x, waterSurface.y, waterSurface.z, 20f, 20f)
            approachTicks++
            return true
        }

        private fun tickGaze(): Boolean {
            if (MirrorPolicy.isDoneGazing(gazeTicks, stayDuration)) return false
            actor.navigation.stop()
            Trip.hold(actor)
            presence.lookAt(waterSurface)
            actor.lookControl.setLookAt(waterSurface.x, waterSurface.y, waterSurface.z, 30f, 30f)

            when {
                MirrorPolicy.shouldLean(gazeTicks) -> {
                    playGesture(Gesture.CURIOUS)
                    ripples(ParticleTypes.BUBBLE, 2)
                }
                MirrorPolicy.shouldReact(gazeTicks) -> {
                    val reaction = MirrorPolicy.reaction(actor.pokemon.nature.name.path)
                    playGesture(MirrorPolicy.gestureFor(reaction))
                    if (!actor.isSilent) actor.cry()
                    when (reaction) {
                        MirrorReaction.CURIOUS -> ripples(ParticleTypes.BUBBLE, 4)
                        MirrorReaction.PLEASED -> {
                            ripples(ParticleTypes.BUBBLE, 2)
                            actor.serverLevel().sendParticles(
                                ParticleTypes.NOTE,
                                actor.x, actor.eyeY + 0.25, actor.z,
                                2, 0.15, 0.05, 0.15, 0.6,
                            )
                        }
                        MirrorReaction.STARTLED -> ripples(ParticleTypes.SPLASH, 5)
                    }
                }
            }
            gazeTicks++
            return true
        }

        private fun playGesture(clip: String) {
            if (!Turn.accent(actor, clip)) return
            val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(trainer) }
            PlayPosableAnimationPacket(actor.id, setOf(clip), emptyList()).sendToPlayers(viewers)
        }

        private fun ripples(particle: net.minecraft.core.particles.SimpleParticleType, count: Int) {
            actor.serverLevel().sendParticles(
                particle,
                water.x + 0.5, water.y + 0.95, water.z + 0.5,
                count, 0.18, 0.03, 0.18, 0.01,
            )
        }

        fun release(keepMovement: Boolean) {
            presence.release()
            if (!keepMovement && !actor.isRemoved) {
                actor.navigation.stop()
                actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
            }
        }
    }
}
