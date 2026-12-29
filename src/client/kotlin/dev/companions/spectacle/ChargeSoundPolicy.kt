package dev.companions.spectacle

/** Keeps charge cues rising, with one final tick instead of a high-note loop at full power. */
object ChargeSoundPolicy {
    fun shouldPulse(age: Int, gathering: Boolean, full: Boolean): Boolean =
        gathering && !full && age >= 0 && age % 6 == 0

    fun shouldPlayFullTick(power: Float, alreadyPlayed: Boolean): Boolean =
        power >= 1f && !alreadyPlayed

    fun pitch(power: Float): Float = 0.6f + 1.1f * power.coerceIn(0f, 1f)
}
