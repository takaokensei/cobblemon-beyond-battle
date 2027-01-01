package dev.companions

/** Attack clips that are a whole scene, as species and move, with their length in ticks. The partner is busy until the end. */
object SignatureScene {
    private val all = mapOf(("lucario" to "aurasphere") to 88)

    fun ticks(species: String, move: String): Int = all[species to move] ?: 0
}
