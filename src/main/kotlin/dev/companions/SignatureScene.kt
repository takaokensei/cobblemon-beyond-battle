package dev.companions

/**
 * An attack clip that is a whole scene, with a leap of its own. It needs more room than a plain lunge, and the partner is
 * busy until the scene ends. [room] is the distance to the target in blocks of the model, [ticks] the length of the clip.
 */
class SignatureScene(val room: Double, val ticks: Int) {
    companion object {
        private val all = mapOf(("garchomp" to "dragonclaw") to SignatureScene(2.4, 53))

        fun of(species: String, move: String): SignatureScene? = all[species to move]
    }
}
