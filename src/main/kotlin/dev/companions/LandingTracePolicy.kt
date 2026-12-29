package dev.companions

/** Pure gate for a landing trace; an active order always suppresses this ambient cue. */
object LandingTracePolicy {
    @JvmStatic
    fun shouldEmit(airTicks: Int, drop: Double, largeFlyer: Boolean, orderActive: Boolean): Boolean =
        largeFlyer && !orderActive && airTicks >= MIN_AIR_TICKS && drop.isFinite() && drop >= MIN_DROP

    private const val MIN_AIR_TICKS = 4
    private const val MIN_DROP = 0.9
}
