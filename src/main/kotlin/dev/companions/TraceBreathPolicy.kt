package dev.companions

/** Decides which quiet elemental trace can show without interrupting partner activity. */
object TraceBreathPolicy {
    @JvmStatic
    fun kind(types: Set<String>, isNight: Boolean): String? = when {
        "ice" in types -> COLD
        "ghost" in types -> GHOST
        "fire" in types && isNight -> FIRE
        else -> null
    }

    @JvmStatic
    fun shouldEmit(onGround: Boolean, stationary: Boolean, orderActive: Boolean) =
        onGround && stationary && !orderActive

    const val FIRE = "fire"
    const val COLD = "cold"
    const val GHOST = "ghost"
}
