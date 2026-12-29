package dev.companions

import net.minecraft.server.level.ServerPlayer
import java.util.WeakHashMap

/** Detects a trainer settling down without a new global entity scan or saved state. */
internal class TrainerRest {
    private val stillness = WeakHashMap<ServerPlayer, TrainerStillness>()

    fun prefersNap(trainer: ServerPlayer, now: Long, choices: Set<Pastime>): Boolean {
        val state = stillness.getOrPut(trainer) { TrainerStillness() }
        val allowed = Pastime.NAP in choices && Pastime.ALERT !in choices && Pastime.WATCH !in choices &&
            Pastime.BEE !in choices && Pastime.FETCH !in choices
        return state.prefersNap(now, trainer.x, trainer.z, trainer.isPassenger, allowed)
    }

    fun clear() = stillness.clear()

    companion object {
        /** One minute. After a few seconds, a partner that only naps would never play. */
        const val SETTLE_TICKS = 1200L
    }
}

/** Pure stillness rule, sampled during the partner's existing idle decision. */
internal class TrainerStillness {
    private var since: Long? = null
    private var x = 0.0
    private var z = 0.0

    fun prefersNap(now: Long, nextX: Double, nextZ: Double, riding: Boolean, allowed: Boolean): Boolean {
        if (!allowed) {
            since = null
            return false
        }
        if (riding) {
            since = null
            return true
        }
        val movedX = nextX - x
        val movedZ = nextZ - z
        if (since == null || movedX * movedX + movedZ * movedZ > MOVED_SQR) since = now
        x = nextX
        z = nextZ
        return now - since!! >= TrainerRest.SETTLE_TICKS
    }

    companion object { private const val MOVED_SQR = 0.04 }
}
