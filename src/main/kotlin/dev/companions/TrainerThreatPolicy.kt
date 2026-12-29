package dev.companions

/** Horizontal direction checks for a threat approaching from behind the trainer. */
internal object TrainerThreatPolicy {
    /** Returns true when [target] lies clearly behind the trainer's horizontal facing direction. */
    fun isBehind(forwardX: Double, forwardZ: Double, offsetX: Double, offsetZ: Double): Boolean {
        val forwardLength = kotlin.math.sqrt(forwardX * forwardX + forwardZ * forwardZ)
        val offsetLength = kotlin.math.sqrt(offsetX * offsetX + offsetZ * offsetZ)
        if (forwardLength < 1e-6 || offsetLength < 1e-6) return false
        val dot = (forwardX * offsetX + forwardZ * offsetZ) / (forwardLength * offsetLength)
        return dot < -0.25
    }
}
