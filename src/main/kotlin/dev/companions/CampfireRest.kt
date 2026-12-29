package dev.companions

/** Keeps a resting partner close enough to share the fire without standing on it. */
internal object CampfireRest {
    private const val MIN_DISTANCE = 1.5
    private const val MAX_DISTANCE = 3.0

    fun isSafeDistance(distance: Double) = distance in MIN_DISTANCE..MAX_DISTANCE
}
