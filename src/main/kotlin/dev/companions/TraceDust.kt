package dev.companions

/** Visual accent for a brisk step. It never changes the block or the partner's movement. */
object TraceDust {
    enum class Kind { DIRT, PETALS, SPARKS }

    const val RUN_SPEED = 0.14

    fun kind(horizontalSpeed: Double, flowers: Boolean, electric: Boolean, dirt: Boolean): Kind? {
        if (!horizontalSpeed.isFinite() || horizontalSpeed < RUN_SPEED) return null
        return when {
            flowers -> Kind.PETALS
            electric -> Kind.SPARKS
            dirt -> Kind.DIRT
            else -> null
        }
    }
}
