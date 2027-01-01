package dev.companions

import dev.companions.action.MoveCatalog
import dev.companions.action.MoveSpec
import java.util.UUID
import kotlin.math.*

const val MOVE = "flamethrower"

enum class Phase {
    APPROACH,
    AIM,
    CHARGE,
    FIRE,
    REST,
    RETURN,
    DONE,
}

/**
 * Deterministic emission timings keyed to [MoveSpec].
 * Default Flamethrower cast (CHARGE + FIRE + REST) = 8 + 24 + 8 = 40 ticks (2.00 s),
 * matching `companions_charmeleon.animation.json` 1:1.
 */
object Timing {
    const val APPROACH_MAX_TICKS = 120
    const val AIM_MIN_TICKS = 4
    const val AIM_MAX_TICKS = 34
    const val RETURN_MAX_TICKS = 70

    /** A quick press ends before this and never charges. */
    const val HOLD_TAP_TICKS = 5
    const val HOLD_FULL_TICKS = 40
    /** Then the partner lets go by itself. */
    const val HOLD_MAX_TICKS = 100

    fun held(ticks: Int): Float = ((ticks - HOLD_TAP_TICKS) / HOLD_FULL_TICKS.toFloat()).coerceIn(0f, 1f)

    const val CHARGE_TICKS = 8
    const val FIRE_TICKS = 24
    const val CONTACT_OFFSET = 4
    const val REST_TICKS = 8
    const val COOLDOWN = 30
    const val END = CHARGE_TICKS + FIRE_TICKS + REST_TICKS // 40 ticks = 2.00 s

    const val EMIT = CHARGE_TICKS
    const val CONTACT = CHARGE_TICKS + CONTACT_OFFSET
    const val RELEASE = CHARGE_TICKS + FIRE_TICKS

    fun phase(age: Int, spec: MoveSpec = MoveCatalog.FLAMETHROWER): Phase = when {
        age < 0 -> Phase.DONE
        age < spec.chargeTicks -> Phase.CHARGE
        age < spec.chargeTicks + spec.emitTicks -> Phase.FIRE
        age < spec.castDurationTicks -> Phase.REST
        else -> Phase.DONE
    }

    fun phaseAge(age: Int, spec: MoveSpec = MoveCatalog.FLAMETHROWER): Int = when {
        age < 0 -> 0
        age < spec.chargeTicks -> age
        age < spec.chargeTicks + spec.emitTicks -> age - spec.chargeTicks
        age < spec.castDurationTicks -> age - spec.chargeTicks - spec.emitTicks
        else -> 0
    }

    fun reach(emitAge: Double, contactDelay: Int = CONTACT_OFFSET): Double {
        if (emitAge < 0.0) return 0.0
        val delay = max(1, contactDelay).toDouble()
        return (0.22 + 0.78 * (emitAge / delay)).coerceIn(0.0, 1.0)
    }
}

enum class RangeVerdict(val messageKey: String) {
    IN_RANGE(""),
    NEED_APPROACH(""),
    TOO_CLOSE("msg.companions.range.too_close"),
    TOO_FAR("msg.companions.range.too_far"),
    TRAINER_TOO_FAR("msg.companions.range.trainer_too_far"),
}

object RangePolicy {
    val TRAINER_AIM_RANGE: Double get() = ServerSettings.now.trainerAimBlocks
    val PARTNER_CONTROL_RANGE: Double get() = ServerSettings.now.partnerControlBlocks
    const val BLOCK_PARALLAX_TOLERANCE = 0.9

    /** Distance between two centers at which a body that lunges reaches the other. The lunge follows the width. */
    fun touch(partnerWidth: Double, targetWidth: Double, move: String = "", scale: Double = 1.0): Double {
        val lunge = (partnerWidth * 0.55).coerceIn(0.45, 1.2)
        val carried = CARRIED[move]?.let { it / 16 * scale } ?: 0.0
        return (partnerWidth + targetWidth) / 2 + if (carried > 0) carried + lunge / 2 else lunge
    }

    /** Model pixels that Cobblemon itself moves the whole body forward in these moves, on top of the attack clip. */
    private val CARRIED = mapOf(
        "tackle" to 12.5, "suckerpunch" to 12.5, "quickattack" to 40.0, "flamecharge" to 25.0, "flamewheel" to 45.0,
        "seismictoss" to 30.0, "aerialace" to 7.0,
    )

    fun classify(
        partnerToTarget: Double,
        trainerToPartner: Double,
        spec: MoveSpec,
        lineBlockedByTrainer: Boolean,
        hasLineOfSight: Boolean,
    ): RangeVerdict = when {
        !partnerToTarget.isFinite() || !trainerToPartner.isFinite() -> RangeVerdict.TOO_FAR
        trainerToPartner > PARTNER_CONTROL_RANGE -> RangeVerdict.TRAINER_TOO_FAR
        partnerToTarget < spec.minRange -> RangeVerdict.TOO_CLOSE
        partnerToTarget > spec.approachMaxRange -> RangeVerdict.TOO_FAR
        partnerToTarget > spec.maxRange || lineBlockedByTrainer || !hasLineOfSight -> RangeVerdict.NEED_APPROACH
        else -> RangeVerdict.IN_RANGE
    }
}

data class Orientation(val yaw: Float, val pitch: Float)

object AimGeometry {
    const val MAX_HEAD_YAW_STEP = 26f
    const val MAX_BODY_YAW_STEP = 18f
    const val MAX_PITCH_STEP = 16f
    const val HEAD_ALIGN_TOLERANCE_DEG = 12f
    const val BODY_ALIGN_TOLERANCE_DEG = 20f
    const val PITCH_ALIGN_TOLERANCE_DEG = 18f
    const val MIN_PITCH_DEG = -45f
    const val MAX_PITCH_DEG = 45f

    fun wrapDegrees(value: Float): Float {
        var v = value % 360f
        if (v >= 180f) v -= 360f
        if (v < -180f) v += 360f
        return v
    }

    fun angleDiff(from: Float, to: Float): Float = wrapDegrees(to - from)

    fun stepAngle(current: Float, target: Float, maxStep: Float): Float {
        val diff = angleDiff(current, target)
        return wrapDegrees(current + diff.coerceIn(-maxStep, maxStep))
    }

    fun desiredOrientation(dx: Double, dy: Double, dz: Double): Orientation {
        val horiz = hypot(dx, dz)
        val yaw = wrapDegrees(Math.toDegrees(atan2(-dx, dz)).toFloat())
        val pitch = Math.toDegrees(-atan2(dy, max(1e-6, horiz))).toFloat().coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)
        return Orientation(yaw, pitch)
    }

    fun isAligned(
        headYaw: Float,
        bodyYaw: Float,
        pitch: Float,
        target: Orientation,
        headTol: Float = HEAD_ALIGN_TOLERANCE_DEG,
        bodyTol: Float = BODY_ALIGN_TOLERANCE_DEG,
        pitchTol: Float = PITCH_ALIGN_TOLERANCE_DEG,
    ): Boolean =
        abs(angleDiff(headYaw, target.yaw)) <= headTol &&
            abs(angleDiff(bodyYaw, target.yaw)) <= bodyTol &&
            abs(pitch - target.pitch) <= pitchTol
}

/**
 * Tracks a single server-authoritative action from cast initiation through APPROACH -> AIM ->
 * CHARGE -> FIRE -> REST (-> optional RETURN for utility gather) -> DONE.
 * Guarantees at-most-once contact firing and instant monotonic cancellation.
 */
class FieldAction(
    val target: UUID?,
    val started: Long,
    val spec: MoveSpec = MoveCatalog.FLAMETHROWER,
    val requiresReturn: Boolean = false,
) {
    var stopped = false
        private set
    var attempted = false
        private set
    var phase: Phase = Phase.AIM
        private set
    var phaseStartTick: Long = started
        private set
    var castStartTick: Long = -1L
        private set
    private var last = started

    fun cancel() {
        stopped = true
        phase = Phase.DONE
    }

    fun phaseAge(now: Long): Int = (now - phaseStartTick).coerceAtLeast(0L).toInt()

    fun castAge(now: Long): Int =
        if (castStartTick < 0L) 0 else (now - castStartTick).coerceAtLeast(0L).toInt()

    fun enterPhase(next: Phase, now: Long) {
        if (stopped || next == phase) return
        phase = next
        phaseStartTick = now
        if (next == Phase.CHARGE && castStartTick < 0L) {
            castStartTick = now
        }
        if (next == Phase.DONE) {
            stopped = true
        }
    }

    fun stepCast(now: Long, current: UUID?, valid: Boolean, impact: () -> Unit): Phase {
        if (now < last || stopped || !valid || current != target) {
            cancel()
            return Phase.DONE
        }
        last = now
        if (castStartTick < 0L) {
            castStartTick = now
            phaseStartTick = now
        }
        val age = castAge(now)
        val castPhase = Timing.phase(age, spec)
        if (castPhase == Phase.DONE) {
            if (requiresReturn) {
                enterPhase(Phase.RETURN, now)
                return Phase.RETURN
            }
            cancel()
            return Phase.DONE
        }
        if (castPhase != phase) {
            phase = castPhase
            phaseStartTick = now
        }
        if (!attempted && castPhase == Phase.FIRE && phaseAge(now) >= spec.contactDelayTicks) {
            attempted = true // Consume before invoking any callback, even on rejection/reentry.
            impact()
        }
        return if (stopped) Phase.DONE else phase
    }
}

// Each server connection has its own sequence space. Stop dominates every pending request.
class OrderGate {
    private var highWater = 0L
    private var replyDue = 0L
    private var pending: Long? = null

    fun open(seq: Long, tick: Long): Boolean {
        if (seq <= highWater) return false
        highWater = seq
        pending = seq
        replyDue = tick + 100
        return true
    }

    fun cancel(upTo: Long) {
        highWater = maxOf(highWater, upTo)
        if ((pending ?: Long.MAX_VALUE) <= upTo) pending = null
    }

    fun take(seq: Long, tick: Long): Boolean {
        if (pending != seq) return false
        pending = null
        return tick <= replyDue
    }
}

// Older snapshots cannot resurrect a finished cast or replay a spectator's contact.
class Playback {
    var phase: Phase = Phase.AIM
        private set
    var phaseAge: Int = -1
        private set
    var totalAge: Int = -1
        private set
    var ended: Boolean = false
        private set
    private var flashed = false

    fun update(nextPhase: Phase, nextPhaseAge: Int, nextTotalAge: Int, stop: Boolean, contact: Boolean): Boolean {
        if (stop || nextPhase == Phase.DONE) ended = true
        if (ended || nextTotalAge < 0 || nextTotalAge < totalAge) return false
        val first = totalAge == -1
        phase = nextPhase
        phaseAge = nextPhaseAge
        totalAge = nextTotalAge
        if (!contact || flashed || nextPhase != Phase.FIRE) return false
        flashed = true
        return !first
    }
}

data class Spark(val along: Double, val across: Double, val up: Double, val hot: Boolean)

object Jet {
    fun sample(phase: Phase, emitAge: Int, count: Int = 24, contactDelay: Int = Timing.CONTACT_OFFSET): List<Spark> {
        if (phase != Phase.FIRE) return emptyList()
        val reach = Timing.reach(emitAge.toDouble(), contactDelay)
        val clamped = count.coerceIn(0, 64)
        val power = min(1.0, (Timing.FIRE_TICKS - emitAge) / 5.0).coerceAtLeast(0.15)
        return List(clamped) { i ->
            val t = (i + 0.5) / max(1, clamped) * reach
            val angle = i * 2.399963 + emitAge * 0.72 - t * 8.5
            val hot = i % 3 == 0
            val radius = (0.035 + 0.21 * t) * power * (if (hot) 0.24 else 0.72 + 0.28 * sin(6.0 * t - emitAge))
            Spark(t, cos(angle) * radius, sin(angle) * radius, hot)
        }
    }
}
