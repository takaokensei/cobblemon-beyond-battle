package dev.companions

/** Pure timing and style rules for jukebox dancing (120 BPM: 0.5 s per beat, 2.0 s / 40-tick bar). */
object DancePolicy {
    const val JUKEBOX_RANGE = 12
    const val JUKEBOX_RANGE_SQUARED = 144.0
    const val VIEWER_RANGE = 32.0
    const val BEAT_TICKS = 10
    const val LOOP_TICKS = 40
    const val HOLD_TICKS = 24
    const val CHECK_EVERY_TICKS = 10

    private val styles = setOf("biped", "quadruped", "flying", "floating", "serpentine")

    /** Maps a species body shape from [AttackMotion.body] to its looping dance clip in `companions_dance`. */
    fun styleForBody(bodyShape: String): String =
        if (bodyShape in styles) bodyShape else "biped"

    /** Phase offset (0..<2.0 s) so every partner hearing the same jukebox moves together on the beat. */
    fun beatOffsetSeconds(gameTime: Long, startTick: Long = 0L): Float {
        val elapsed = Math.floorMod(gameTime - startTick, LOOP_TICKS.toLong())
        return elapsed / 20f
    }

    /** Pulse a soft musical note particle once per beat on the shared 120 BPM grid. */
    fun shouldPulseNote(gameTime: Long): Boolean = Math.floorMod(gameTime, BEAT_TICKS.toLong()) == 0L
}
