package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.isInBattle
import dev.companions.action.*
import dev.companions.work.FieldSwitch
import dev.companions.work.FieldWork
import dev.companions.work.Trip
import dev.companions.work.say
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.behavior.BlockPosTracker
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Server-authoritative lifecycle for a single companion field action.
 *
 * Key fixes over 0.1.2-m1:
 * - Decouples trainer aim range (16 m) from emitter firing range (move spec: 0.75..12 m, sustain 14 m).
 * - Uses bounded cancelable APPROACH (sidestep around trainer or walk closer) instead of instant failure.
 * - Accepts parallax block hits landing on the same blockPos (within tolerance) and updates `end` live.
 * - Drives brain LOOK_TARGET + clears WALK_TARGET in START_SERVER_TICK and steps smooth body/head/pitch
 *   rotation in END_SERVER_TICK, waiting in AIM for actual head+body convergence before CHARGE -> FIRE.
 * - Damages only monsters, through [Defense]. Keeps fire, block destruction, PP consumption, PvP, and gather mutations OFF by default.
 */
internal class Session(
    val owner: ServerPlayer,
    val partner: PokemonEntity?,
    private val slot: Int,
    private val blockHit: BlockHitResult?,
    private val victim: LivingEntity?,
    started: Long,
    spec: MoveSpec = MoveCatalog.FLAMETHROWER,
    private val policy: SafetyPolicy = SafetyPolicy.SAFE_DEFAULT,
    private val protection: ProtectionHook = VanillaProtectionHook,
) {
    companion object {
        private const val TALL_PITCH = 12f

        /** A partner in range spends at most this long to get closer before a contact move. */
        private const val CLOSER_TICKS = 40
        const val STOP_DONE = "fim"
        const val STOP_CANCELED = "cancelado"

        /**
         * Keep airborne flyers (such as Articuno, Zapdos and Moltres) hovering while holding G or
         * executing the stationary aim/charge/fire/rest phases, without lifting grounded partners.
         */
        internal fun shouldHoldAirborne(
            isFlyingPose: Boolean,
            onGround: Boolean,
            canFly: Boolean,
            holding: Boolean,
            phase: Phase,
        ): Boolean {
            val activePhase = phase == Phase.AIM || phase == Phase.CHARGE || phase == Phase.FIRE || phase == Phase.REST
            if (!holding && !activePhase) return false
            return isFlyingPose || (!onGround && canFly)
        }
    }

    val id: UUID = UUID.randomUUID()

    /** Started by the partner itself to defend its trainer. It gives up without complaining. */
    var defending = false

    /** Cobblemon also sends the partner to bump into monsters. The ordered move goes first. */
    private val fighting = victim != null && Defense.isMonster(victim, owner)

    /** The blow landed. From here on the target may be gone and the move still plays to its end. */
    private var struck = false
    private var surf: SurfRun? = null

    /** Real work on the target, done once at the contact tick. Without it the action is only an effect. */
    var work: FieldWork? = null

    /** The partner went to a far target by itself, so the distance to its trainer does not matter. */
    var far = false

    /** True when [owner] is riding [partner] when this session begins. */
    val mounted: Boolean = partner != null && owner.vehicle === partner
    private val worked get() = struck || work != null && state.attempted
    private val source: LivingEntity = partner ?: owner
    private val effect: OfficialEffect? = if (spec.officialEffect) OfficialEffect.load(source, victim, spec) else null
    val spec: MoveSpec = effect?.spec ?: spec
    val pokemonId: UUID? = partner?.pokemon?.uuid
    private val world = owner.serverLevel()
    private val initialBlockState: BlockState? = blockHit?.let { world.getBlockState(it.blockPos) }
    private val originalHitPos: Vec3 = blockHit?.location ?: requireNotNull(victim).boundingBox.center
    val state = FieldAction(
        target = victim?.uuid,
        started = started,
        spec = this.spec,
        requiresReturn = false,
    )

    var end: Vec3 = originalHitPos
        private set
    private var hitNormal: Vec3 = blockHit?.let { Vec3.atLowerCornerOf(it.direction.normal) } ?: Vec3(0.0, 1.0, 0.0)
    private var lastSent: Vec3 = end
    private var lastSentPhase: Phase = Phase.AIM
    private val seen = mutableSetOf<UUID>()
    private var desiredApproachPoint: Vec3? = null
    private var totalAge: Int = 0

    /** Ended before its time: canceled, recalled or interrupted. */
    var canceled = false
        private set
    private var castStartedSent: Boolean = false
    private var minimumAimTicks = Timing.AIM_MIN_TICKS
    private var holding = false
    private var heldTicks = 0
    private var keepingAirborne = false
    private var savedNoGravity = false
    private var hoverY = 0.0

    /** How strong the trainer let the move get, from 0 to 1. */
    val power get() = Timing.held(heldTicks)

    /** The partner aims and gathers strength until [release], and no longer than the limit. */
    fun hold() {
        if (work == null && !defending && (state.phase == Phase.APPROACH || state.phase == Phase.AIM)) {
            holding = true
            partner?.let(::updateAirborneHold)
        }
    }

    fun release() { holding = false }

    private fun updateAirborneHold(actor: PokemonEntity) {
        val pose = actor.getCurrentPoseType()
        val flyingPose = pose == PoseType.FLY || pose == PoseType.HOVER
        if (!shouldHoldAirborne(flyingPose, actor.onGround(), actor.canFly(), holding, state.phase)) return
        if (!keepingAirborne) {
            savedNoGravity = actor.isNoGravity
            hoverY = actor.y
            keepingAirborne = true
        }
        actor.isNoGravity = true
        actor.fallDistance = 0f
        val vy = ((hoverY - actor.y) * 0.15).coerceIn(-0.08, 0.08)
        actor.deltaMovement = Vec3(0.0, vy, 0.0)
    }

    private fun releaseAirborneHold(actor: PokemonEntity?) {
        if (!keepingAirborne) return
        keepingAirborne = false
        if (actor != null && !actor.isRemoved) {
            actor.isNoGravity = savedNoGravity
        }
    }

    fun invalidBase(allowWake: Boolean = false): String? {
        if (partner != null) OrderWake.refusal(owner, partner)?.let { return it }
        if (!owner.isAlive || owner.isSpectator || owner.isRemoved ||
            owner.level() !== world || source.level() !== world || !source.isAlive || source.isRemoved ||
            owner.isInBattle()
        ) return "msg.companions.session.unavailable"
        if (!far && owner.distanceTo(source) > RangePolicy.PARTNER_CONTROL_RANGE) {
            return RangeVerdict.TRAINER_TOO_FAR.messageKey
        }
        if (work != null && !worked && !(FieldSwitch.allowed(owner) && FieldSwitch.isOn(owner))) {
            return "msg.companions.session.work_disabled"
        }
        if (partner != null) {
            val mon = partner.pokemon
            if (mon.uuid != pokemonId || mon.entity !== partner || mon.getOwnerUUID() != owner.uuid) {
                return "msg.companions.session.partner_gone"
            }
            if (mounted && owner.vehicle !== partner) {
                return "msg.companions.saddle.dismounted"
            }
            if (partner.isBusy || partner.isBattling || partner.isEvolving || mon.isFainted() ||
                partner.beamMode != 0 || (partner.isVehicle && !mounted) || partner.isPassenger || (!allowWake && partner.isSleeping) ||
                !fighting && work == null && (partner.brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) || partner.target != null)
            ) return "msg.companions.session.partner_busy"
            if (slot >= 0) {
                val move = mon.moveSet[slot]
                if (move == null || move.name !in spec.cobblemonMoveNames) {
                    return "msg.companions.session.move_unequipped"
                }
            }
        }
        if (victim != null && !struck) {
            if (victim.isRemoved || !victim.isAlive || victim.level() !== world || world.getEntity(victim.uuid) !== victim) {
                return "msg.companions.session.target_gone"
            }
            val safety = Targeting.checkEntitySafety(owner, source, victim, policy)
            if (safety != EntityCheckResult.ALLOW) {
                return safety.messageKey
            }
            end = victim.boundingBox.center
        } else if (victim == null && blockHit != null && !worked) { // After the contact the block is allowed to be different.
            val pos = blockHit.blockPos
            // A crop may grow while the partner aims. The work looks at the block again on contact.
            fun changed() = world.getBlockState(pos).let { if (work != null) it.block !== initialBlockState?.block else it != initialBlockState }
            if (!world.chunkSource.hasChunk(pos.x shr 4, pos.z shr 4) || changed()) {
                return "msg.companions.session.block_changed"
            }
            if (!protection.canActAt(world, owner, pos, mutatesBlock = work != null)) {
                return "msg.companions.session.protected"
            }
        }
        return null
    }

    /**
     * Checks line-of-sight and parallax tolerance from `source` to the target.
     * Returns `(verdict, reasonIfFatal, blockedByTrainer)`.
     */
    private fun checkLineAndRange(useSustain: Boolean): Triple<RangeVerdict, String?, Boolean> {
        val start = source.eyePosition
        val maxRange = if (useSustain) spec.sustainRange else spec.maxRange
        val dist = start.distanceTo(end)
        val effectiveSpec = spec.copy(maxRange = maxRange)

        // Check if trainer is directly blocking the partner's shot.
        val exclude = buildSet { if (victim != null) add(victim); if (mounted) add(owner) }
        val blocker = if (spec == MoveCatalog.SURF) null else firstBody(source, start, end, exclude = exclude)
        val blockedByTrainer = partner != null && blocker === owner
        val blockedByOther = blocker != null && !blockedByTrainer && blocker !== victim

        if (blockedByOther && !useSustain) {
            return Triple(RangeVerdict.TOO_FAR, "msg.companions.session.line_blocked", false)
        }
        if (blockedByOther && useSustain) {
            return Triple(RangeVerdict.TOO_FAR, "msg.companions.session.line_entered", false)
        }

        // Check solid block occlusion and allow parallax on the same target block face.
        var hasLos = true
        if (blockHit == null) {
            val dir = end.subtract(start)
            if (dir.lengthSqr() > 1e-6) {
                val ray = clipBlock(source, start, end.add(dir.normalize().scale(0.02)))
                if (ray.type != HitResult.Type.MISS) {
                    hasLos = false
                }
            }
        } else {
            val pos = blockHit.blockPos
            val dir = originalHitPos.subtract(start)
            val probeEnd = if (dir.lengthSqr() > 1e-6) originalHitPos.add(dir.normalize().scale(0.08)) else originalHitPos
            val ray = clipBlock(source, start, probeEnd)
            val sameBlock = ray.type == HitResult.Type.BLOCK && ray.blockPos == pos
            val closeFace = sameBlock && (
                ray.direction == blockHit.direction ||
                    ray.location.distanceToSqr(originalHitPos) <= RangePolicy.BLOCK_PARALLAX_TOLERANCE * RangePolicy.BLOCK_PARALLAX_TOLERANCE
                )
            if (closeFace) {
                end = ray.location
                hitNormal = Vec3.atLowerCornerOf(ray.direction.normal)
            } else if (work != null && ray.type == HitResult.Type.MISS) {
                end = originalHitPos // Crops, torches, water and fire do not stop the ray.
            } else {
                // Retry toward the block center (handles grazing edge parallax cleanly).
                val center = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(blockHit.direction.normal).scale(0.5))
                val cDir = center.subtract(start)
                val cRay = if (cDir.lengthSqr() > 1e-6) clipBlock(source, start, center.add(cDir.normalize().scale(0.06))) else ray
                if (cRay.type == HitResult.Type.BLOCK && cRay.blockPos == pos) {
                    end = cRay.location
                    hitNormal = Vec3.atLowerCornerOf(cRay.direction.normal)
                } else {
                    // A partner sent far away chose its place by the block, so any side that it sees will do.
                    val side = if (work != null && far) clipBlock(source, start, Vec3.atCenterOf(pos)) else null
                    if (side?.type == HitResult.Type.BLOCK && side.blockPos == pos) {
                        end = side.location
                        hitNormal = Vec3.atLowerCornerOf(side.direction.normal)
                    } else hasLos = false
                }
            }
        }

        val verdict = RangePolicy.classify(
            partnerToTarget = dist,
            trainerToPartner = if (far) 0.0 else owner.distanceTo(source).toDouble(),
            spec = effectiveSpec,
            lineBlockedByTrainer = blockedByTrainer,
            hasLineOfSight = hasLos,
        )
        if (verdict == RangeVerdict.NEED_APPROACH && mounted) {
            val msg = if (!hasLos) "msg.companions.session.obstacle" else "msg.companions.saddle.too_far"
            return Triple(RangeVerdict.TOO_FAR, msg, false)
        }
        if (verdict == RangeVerdict.NEED_APPROACH && partner == null) {
            val msg = when {
                !hasLos -> "msg.companions.session.obstacle"
                else -> "msg.companions.session.out_of_range_plain"
            }
            return Triple(verdict, msg, false)
        }
        return Triple(verdict, verdict.messageKey.takeIf { it.isNotEmpty() }, blockedByTrainer)
    }

    /** Public initial pre-flight check (returns null if session can start cleanly, possibly via APPROACH). */
    @JvmOverloads fun invalid(allowWake: Boolean = false): String? {
        invalidBase(allowWake)?.let { return it }
        if (spec.officialEffect && effect == null) return "msg.companions.session.effect_unavailable"
        val (verdict, msg, _) = checkLineAndRange(useSustain = false)
        return when (verdict) {
            RangeVerdict.IN_RANGE, RangeVerdict.NEED_APPROACH -> null
            else -> msg ?: "msg.companions.session.out_of_range_plain"
        }
    }

    /** Where the body of a contact move touches the target. Attack clips move it forward by about this gap. */
    private fun touch(): Double? {
        if (spec.mechanism != MoveMechanism.CONTACT || partner == null || victim == null || mounted) return null
        // Eevee keeps its own run in Quick Attack, see OfficialEffect.
        val carried = if (spec.id == "quickattack" && partner.pokemon.species.showdownId() == "eevee") "" else spec.id
        val scale = (partner.pokemon.form.baseScale * partner.pokemon.scaleModifier).toDouble()
        val scene = SignatureScene.of(partner.pokemon.species.showdownId(), spec.id)
        return (scene?.let { it.room * scale } ?: RangePolicy.touch(partner.bbWidth.toDouble(), victim.bbWidth.toDouble(), carried, scale))
            .coerceIn(spec.minRange + 0.25, spec.maxRange)
    }

    private fun stepsCloser(): Boolean {
        val near = touch() ?: return false
        return end.subtract(source.position()).horizontalDistance() > near + 0.15
    }

    private var steps = 0
    private var stuck = 0
    private var lastStep: Vec3? = null

    /** A path ends up to a block early, so the last steps go straight to the target. False when it is time to attack. */
    private fun stepCloser(): Boolean {
        val actor = partner ?: return false
        if (!stepsCloser() || ++steps > CLOSER_TICKS) return false
        val at = actor.position()
        stuck = if (lastStep?.let { it.distanceToSqr(at) < 4e-4 } == true) stuck + 1 else 0
        lastStep = at
        if (stuck > 8) return false
        // It still moves during the next tick, so it stops early by that much.
        val goal = pickApproachPoint(false)
        if (goal.subtract(at).horizontalDistance() < actor.deltaMovement.horizontalDistance()) return false
        // Never off an edge: the ground has to hold halfway and at the end.
        if (!actor.isNoGravity && listOf(goal, at.lerp(goal, 0.5)).any { !actor.navigation.isStableDestination(BlockPos.containing(it)) }) return false
        actor.navigation.stop()
        actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
        actor.moveControl.setWantedPosition(goal.x, goal.y, goal.z, 1.3)
        return true
    }

    private fun pickApproachPoint(blockedByTrainer: Boolean): Vec3 {
        val toTarget = end.subtract(source.position()).let { Vec3(it.x, 0.0, it.z) }
        val horizDir = if (toTarget.lengthSqr() > 1e-4) toTarget.normalize() else Vec3(0.0, 0.0, 1.0)
        val perp = Vec3(-horizDir.z, 0.0, horizDir.x)

        if (blockedByTrainer && partner != null) {
            val left = owner.position().add(perp.scale(1.85))
            val right = owner.position().add(perp.scale(-1.85))
            val leftEye = left.add(0.0, partner.eyeHeight.toDouble(), 0.0)
            val rightEye = right.add(0.0, partner.eyeHeight.toDouble(), 0.0)
            val leftClear = clipBlock(partner, leftEye, end).let {
                if (blockHit != null) it.blockPos == blockHit.blockPos else it.type == HitResult.Type.MISS
            }
            val rightClear = clipBlock(partner, rightEye, end).let {
                if (blockHit != null) it.blockPos == blockHit.blockPos else it.type == HitResult.Type.MISS
            }
            return when {
                leftClear && (!rightClear || partner.position().distanceToSqr(left) <= partner.position().distanceToSqr(right)) -> left
                rightClear -> right
                else -> left
            }
        }

        // Move closer along the line to ~75% of maxRange (or 2.4 blocks for Cut).
        // Contact moves have little room for error, and a walk can end almost a block early.
        val share = if (spec.maxRange < 5.0) 0.55 else 0.72
        val desiredDist = touch() ?: (spec.maxRange * share).coerceAtLeast(spec.minRange + 1.0)
        return end.subtract(horizDir.scale(desiredDist)).let { Vec3(it.x, source.y, it.z) }
    }

    /** The memory keeps the partner's own AI from stopping the walk, as in [PartnerOrder]. */
    private fun walkToward(actor: PokemonEntity, goal: Vec3) {
        desiredApproachPoint = goal
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.3f, 0), 14L)
        actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.3)
    }

    /**
     * Called in START_SERVER_TICK BEFORE Cobblemon's brain/look/move ticks so AI goals don't overwrite look target.
     */
    fun beforeEntityTick() {
        if (state.stopped || partner == null || waking) return
        HideBehind.yieldToOrder(partner)
        PartnerMind.yieldToOrder(partner)
        if (fighting || work != null) Defense.holdBack(partner)
        val phase = state.phase
        if (phase == Phase.AIM || phase == Phase.CHARGE || phase == Phase.FIRE || phase == Phase.REST) {
            partner.brain.setMemoryWithExpiry(MemoryModuleType.LOOK_TARGET, BlockPosTracker(BlockPos.containing(end)), 4L)
            if (!mounted) {
                partner.navigation.stop()
                if (far) Trip.hold(partner) else partner.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
                partner.zza = 0f
                partner.xxa = 0f
                partner.setSpeed(0f)
                updateAirborneHold(partner)
            }
        } else if (holding && !mounted) {
            updateAirborneHold(partner)
        }
    }

    private fun applySmoothOrientation(startingAim: Boolean = false): Boolean {
        val actor = partner ?: return true
        val eye = actor.eyePosition
        val straight = AimGeometry.desiredOrientation(end.x - eye.x, end.y - eye.y, end.z - eye.z)
        // Attack clips already bend a tall body forward. Looking at its own feet on top of that folds it in half.
        val desired = if (actor.bbHeight > 1.5f) straight.copy(pitch = straight.pitch.coerceAtMost(TALL_PITCH)) else straight
        if (mounted) {
            if (startingAim) minimumAimTicks = Timing.AIM_MIN_TICKS
            val newHead = AimGeometry.stepAngle(actor.yHeadRot, desired.yaw, AimGeometry.MAX_HEAD_YAW_STEP)
            val newPitch = actor.xRot + (desired.pitch - actor.xRot).coerceIn(-AimGeometry.MAX_PITCH_STEP, AimGeometry.MAX_PITCH_STEP)
            actor.yHeadRot = newHead
            actor.setYHeadRot(newHead)
            actor.xRot = newPitch
            actor.lookControl.setLookAt(end.x, end.y, end.z, AimGeometry.MAX_HEAD_YAW_STEP, AimGeometry.MAX_PITCH_STEP)
            return true
        }
        if (startingAim) {
            // Estimate once per turn. AI corrections while aiming must never restart this wait.
            val turn = maxOf(
                abs(AimGeometry.angleDiff(actor.yHeadRot, desired.yaw)),
                abs(AimGeometry.angleDiff(actor.yBodyRot, desired.yaw)),
            )
            minimumAimTicks = if (turn > 2 * AimGeometry.BODY_ALIGN_TOLERANCE_DEG) {
                // The client interpolates the head over 3 ticks. Stationary BodyRotationControl
                // waits 10 ticks and turns for 10 more. The charge covers part of this, except in the
                // official effects, which start moving with the charge.
                val headTicks = ceil(turn / AimGeometry.MAX_HEAD_YAW_STEP).toInt()
                maxOf(Timing.AIM_MIN_TICKS, headTicks + 3 + 10 + 10 - if (effect == null) spec.chargeTicks else 0)
            } else Timing.AIM_MIN_TICKS
        }
        val newBody = AimGeometry.stepAngle(actor.yBodyRot, desired.yaw, AimGeometry.MAX_BODY_YAW_STEP)
        val newHead = AimGeometry.stepAngle(actor.yHeadRot, desired.yaw, AimGeometry.MAX_HEAD_YAW_STEP)
            .let { h ->
                val rel = AimGeometry.angleDiff(newBody, h).coerceIn(-65f, 65f)
                AimGeometry.wrapDegrees(newBody + rel)
            }
        val newPitch = actor.xRot + (desired.pitch - actor.xRot).coerceIn(-AimGeometry.MAX_PITCH_STEP, AimGeometry.MAX_PITCH_STEP)

        actor.yBodyRot = newBody
        actor.setYBodyRot(newBody)
        actor.yRot = newBody
        actor.yHeadRot = newHead
        actor.setYHeadRot(newHead)
        actor.xRot = newPitch
        actor.lookControl.setLookAt(end.x, end.y, end.z, AimGeometry.MAX_HEAD_YAW_STEP, AimGeometry.MAX_PITCH_STEP)

        return AimGeometry.isAligned(actor.yHeadRot, actor.yBodyRot, actor.xRot, desired)
    }

    private var waking = false

    fun begin() {
        partner?.let {
            HideBehind.yieldToOrder(it)
            PartnerMind.yieldToOrder(it)
            FindPartnerFrame.send(owner, it)
        }
        CompanionMilestones.firstOrder(owner)
        if (fighting && partner != null) Defense.holdBack(partner)
        waking = partner != null && OrderWake.waiting(partner)
        if (!waking) startMotion(state.started)
    }

    private fun startMotion(now: Long) {
        val (verdict, _, blockedByTrainer) = checkLineAndRange(useSustain = false)
        if (partner != null && (verdict == RangeVerdict.NEED_APPROACH || verdict == RangeVerdict.IN_RANGE && stepsCloser())) {
            state.enterPhase(Phase.APPROACH, now)
            walkToward(partner, pickApproachPoint(blockedByTrainer))
            trace("approach", now, "dest=$desiredApproachPoint blockedByTrainer=$blockedByTrainer")
        } else {
            state.enterPhase(Phase.AIM, now)
            applySmoothOrientation(startingAim = true)
        }
        sync(now, force = true, contact = false)
        trace("begin", now, "phase=${state.phase} move=${spec.id}")
    }

    fun advance(now: Long, onEmit: () -> Unit) {
        invalidBase()?.let { return stop(now, it) }
        if (waking && partner != null) {
            if (OrderWake.waiting(partner)) return
            waking = false
            invalid()?.let { return stop(now, it) }
            startMotion(now)
            return
        }
        totalAge++
        val previous = state.phase
        var contact = false

        when (state.phase) {
            Phase.APPROACH -> {
                val (verdict, fatal, blockedByTrainer) = checkLineAndRange(useSustain = false)
                if (verdict == RangeVerdict.TOO_CLOSE || verdict == RangeVerdict.TOO_FAR || verdict == RangeVerdict.TRAINER_TOO_FAR) {
                    return stop(now, fatal ?: "msg.companions.session.out_of_range_plain")
                }
                // The move reaches from here. Walk on to touch the target, but never lose the order over it.
                val closer = verdict == RangeVerdict.IN_RANGE && stepCloser()
                if (verdict == RangeVerdict.IN_RANGE && !closer) {
                    partner?.navigation?.stop()
                    // The last step must not slide on, into the target.
                    if (steps > 0) partner?.let {
                        it.moveControl.setWantedPosition(it.x, it.y, it.z, 0.0)
                        it.deltaMovement = Vec3(0.0, it.deltaMovement.y, 0.0)
                    }
                    state.enterPhase(Phase.AIM, now)
                    applySmoothOrientation(startingAim = true)
                    trace("AIM", now, "approach complete")
                } else {
                    val age = state.phaseAge(now)
                    if (age >= Timing.APPROACH_MAX_TICKS) {
                        val reason = when {
                            blockedByTrainer -> "msg.companions.session.step_aside"
                            else -> "msg.companions.session.no_approach"
                        }
                        return stop(now, reason)
                    }
                    if (partner != null && !closer && age % 10 == 0) {
                        walkToward(partner, pickApproachPoint(blockedByTrainer))
                    }
                }
            }

            Phase.AIM -> {
                val (verdict, fatal, blockedByTrainer) = checkLineAndRange(useSustain = true)
                if (verdict != RangeVerdict.IN_RANGE) {
                    if (verdict == RangeVerdict.NEED_APPROACH && partner != null && totalAge < Timing.APPROACH_MAX_TICKS) {
                        state.enterPhase(Phase.APPROACH, now)
                        walkToward(partner, pickApproachPoint(blockedByTrainer))
                        sync(now, force = true, contact = false)
                        return
                    }
                    return stop(now, fatal ?: "msg.companions.session.target_obstructed")
                }
                val aligned = applySmoothOrientation()
                val aimAge = state.phaseAge(now)
                val spawnSettled = partner == null || partner.tickCount > 20 || aimAge >= 24
                val ready = spawnSettled && aimAge >= minimumAimTicks
                // The hold counts while the partner turns too, so a slow turn costs the trainer nothing.
                if (holding && heldTicks < Timing.HOLD_MAX_TICKS) {
                    heldTicks++
                    if (heldTicks == Timing.HOLD_TAP_TICKS + Timing.HOLD_FULL_TICKS) {
                        CompanionMilestones.fullCharge(owner)
                    }
                    if (heldTicks % 2 == 0) sync(now, force = true, contact = false)
                    return
                }
                if (aligned && ready) {
                    state.enterPhase(Phase.CHARGE, now)
                    effect?.start(end)
                    trace("CHARGE", now, "aligned head=${partner?.yHeadRot} body=${partner?.yBodyRot} held=$heldTicks power=$power")
                } else if (aimAge - heldTicks >= Timing.AIM_MAX_TICKS) {
                    return stop(now, "msg.companions.session.align_failed")
                }
            }

            Phase.CHARGE, Phase.FIRE, Phase.REST -> {
                if (!worked) {
                    val (verdict, fatal, _) = checkLineAndRange(useSustain = true)
                    if (verdict != RangeVerdict.IN_RANGE) {
                        return stop(now, fatal ?: "msg.companions.session.obstructed_or_range")
                    }
                }
                if (surf == null) applySmoothOrientation()
                effect?.follow(end)
                val next = state.stepCast(now, victim?.uuid, true) {
                    if (surf != null) return@stepCast // Surf strikes along the moving front.
                    // Only monsters take damage, see Defense. Fire, block destruction, PP and gather mutation stay inert.
                    contact = true
                    val job = work
                    if (job != null) {
                        val done = job.apply()
                        if (done > 0 && job.step.kind in setOf("fell", "grow")) CompanionMilestones.firstTree(owner)
                        if (done > 0) owner.say("done.${job.step.says}", source.displayName ?: source.name, done) else owner.say("changed")
                        trace("contact", now, "work ${job.type.name} ${job.step.says} done=$done")
                    } else {
                        if (effect != null && initialBlockState != null && victim == null) {
                            SurfaceImpact.play(world, initialBlockState, end, hitNormal, spec)
                        } else if (effect != null && victim != null && spec.id == "hydropump") {
                            HydroImpact.play(world, end, Vec3.ZERO, null)
                        } else if (spec.id == "waterfall") {
                            HydroImpact.play(
                                world,
                                end,
                                if (victim != null) Vec3.ZERO else hitNormal,
                                initialBlockState?.takeIf { victim == null }?.soundType,
                            )
                        }
                        if (mounted && partner != null) SaddleWork.lungeIfRam(partner, spec, end)
                        val dealt = if (victim != null && partner != null && policy.allowDamage) Defense.hit(owner, partner, slot, victim, power) else null
                        if (spec.id == "waterfall" && dealt != null && victim != null && victim.isAlive) {
                            if (victim.isOnFire) victim.clearFire()
                            val lift = 0.48 + 0.24 * power
                            victim.deltaMovement = Vec3(victim.deltaMovement.x * 0.5, maxOf(victim.deltaMovement.y, lift), victim.deltaMovement.z * 0.5)
                            victim.hasImpulse = true
                        }
                        struck = dealt != null
                        val label = if (victim != null) "${victim.type.toShortString()} damage=${dealt ?: "none"}" else "block dry-run"
                        trace("contact", now, "${spec.id} $label")
                    }
                }
                if (previous != Phase.FIRE && next == Phase.FIRE) {
                    if (spec == MoveCatalog.SURF && partner != null) {
                        surf = SurfRun(partner, end, power)
                        struck = true // Lock the course even if the aimed monster moves or dies.
                    }
                    onEmit()
                }
                if (next == Phase.FIRE) surf?.let { wave ->
                    contact = wave.advance(owner, slot, policy, state.phaseAge(now))
                }
                if (next == Phase.RETURN) {
                    releaseAirborneHold(partner)
                    trace("RETURN", now, "returning to trainer")
                    partner?.navigation?.moveTo(owner.x, owner.y, owner.z, 1.15)
                }
                if (next == Phase.DONE) {
                    releaseAirborneHold(partner)
                    sync(now, force = true, contact = false)
                    trace("end", now, "fim")
                    return
                }
            }

            Phase.RETURN -> {
                val actor = partner
                val age = state.phaseAge(now)
                if (actor == null || actor.distanceTo(owner) <= 3.0 || age >= Timing.RETURN_MAX_TICKS) {
                    actor?.navigation?.stop()
                    stop(now, "fim")
                    return
                }
                if (age % 10 == 0) {
                    actor.navigation.moveTo(owner.x, owner.y, owner.z, 1.15)
                }
            }

            Phase.DONE -> return
        }

        if (!state.stopped) {
            if (state.phase != previous && !castStartedSent && state.phase == Phase.CHARGE) {
                castStartedSent = true
            }
            if (state.phase != previous) trace(state.phase.name, now)
            sync(now, force = (previous != state.phase || contact), contact = contact)
        }
    }

    fun stop(now: Long, reason: String) {
        if (!state.stopped) {
            canceled = reason != STOP_DONE
            releaseAirborneHold(partner)
            partner?.navigation?.stop()
            effect?.cancel()
            state.cancel()
            sync(now, force = true, contact = false)
            trace("end", now, reason)
            if (reason != STOP_DONE && reason != STOP_CANCELED && !defending && !owner.isRemoved) {
                owner.tellReason(reason)
            }
        }
    }

    private fun trace(event: String, now: Long, detail: String = "") {
        if (java.lang.Boolean.getBoolean("companions.trace")) {
            LOG.info(
                "FieldLab {} event={} age={} phase={} {}",
                id, event, now - state.started, state.phase, detail,
            )
        }
    }

    private fun sync(now: Long, force: Boolean, contact: Boolean) {
        val viewers = Viewers.around(source, owner).toMutableSet()

        val currentPhase = state.phase
        val phaseAge = if (currentPhase == Phase.CHARGE || currentPhase == Phase.FIRE || currentPhase == Phase.REST) {
            Timing.phaseAge(state.castAge(now), spec)
        } else {
            state.phaseAge(now)
        }
        val update = force || surf != null && currentPhase == Phase.FIRE || currentPhase != lastSentPhase || lastSent.distanceToSqr(end) > 0.01
        val frame = CastFrame(
            action = id,
            actorId = source.id,
            actorUuid = source.uuid,
            moveId = spec.id,
            phase = currentPhase,
            phaseAge = phaseAge,
            totalAge = totalAge,
            // For Surf the moving contact surface supplies both the point and its normal.
            end = surf?.front ?: end,
            hitNormal = surf?.direction ?: hitNormal,
            contact = contact,
            canceled = state.stopped,
            power = power,
        )
        val present = viewers.mapTo(mutableSetOf()) { it.uuid }
        for (uuid in seen) {
            if (uuid in present) continue
            val p = world.server.playerList.getPlayer(uuid) ?: continue
            if (ServerPlayNetworking.canSend(p, CastFrame.TYPE)) {
                val cancelFrame = frame.copy(contact = false, canceled = true)
                Viewers.onCastFrameSent?.invoke(p, cancelFrame)
                ServerPlayNetworking.send(p, cancelFrame)
            }
        }
        seen.retainAll(present)
        for (p in viewers) {
            if (!ServerPlayNetworking.canSend(p, CastFrame.TYPE)) continue
            val justJoined = seen.add(p.uuid)
            if (update || justJoined) {
                val sent = if (justJoined) frame.copy(contact = false) else frame
                Viewers.onCastFrameSent?.invoke(p, sent)
                ServerPlayNetworking.send(p, sent)
            }
        }
        if (update) {
            lastSent = end
            lastSentPhase = currentPhase
        }
    }
}
