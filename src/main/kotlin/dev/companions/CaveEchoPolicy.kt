package dev.companions

enum class CaveEchoKind { CRY, STRONG_HIT }

/** Decides which nearby partner sounds get one small repeat in a stone-covered space. */
object CaveEchoPolicy {
    private const val MAX_ROOF_DISTANCE = 12.0
    private const val ECHO_GAIN = 0.30f

    fun kind(namespace: String, path: String, volume: Float): CaveEchoKind? = when {
        namespace == "cobblemon" && path.startsWith("pokemon.") && path.endsWith(".cry") -> CaveEchoKind.CRY
        namespace == "cobblemon" && path.startsWith("impact.") -> CaveEchoKind.STRONG_HIT
        namespace == "cobblemon" && path.startsWith("move.") && path.endsWith(".target") && volume >= 0.6f ->
            CaveEchoKind.STRONG_HIT
        namespace == "companions" && path.startsWith("impact.") -> CaveEchoKind.STRONG_HIT
        else -> null
    }

    fun shouldEcho(kind: CaveEchoKind?, partnerNearby: Boolean, roofDistance: Double?) =
        kind != null && partnerNearby && roofDistance?.let { it in 0.0..MAX_ROOF_DISTANCE } == true

    fun delayTicks(roofDistance: Double) = (4.0 + roofDistance).toInt().coerceIn(4, 16)
    fun echoVolume(original: Float) = original.coerceAtLeast(0f) * ECHO_GAIN
}
