package dev.companions

/** Keeps the extra footfall cue for large partners on a plant-covered surface. */
object HeavyStepTrace {
    const val MIN_WIDTH = 1.2

    fun shouldEmit(width: Double, grassy: Boolean, flowers: Boolean): Boolean =
        width >= MIN_WIDTH && (grassy || flowers)
}
