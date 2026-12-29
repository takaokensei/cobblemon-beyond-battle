package dev.companions

/** Wet impressions linger on stone and wood as a partner dries its feet. */
object TraceWetFeet {
    @JvmStatic
    fun opacity(wetness: Int, stone: Boolean, wood: Boolean): Int? {
        if (wetness <= 0 || (!stone && !wood)) return null
        return wetness.coerceIn(1, 5) * 32
    }
}
