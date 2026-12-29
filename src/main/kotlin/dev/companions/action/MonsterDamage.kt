package dev.companions.action

/** A level 20 partner needs about three good moves for a zombie, and a level 50 one needs one or two. */
object MonsterDamage {
    /** What a move held to the limit adds. */
    private const val HELD = 0.6f

    /** [power] goes from 0 for a tap to 1 for the longest hold. */
    fun held(amount: Float, power: Float): Float = amount * (1 + HELD * power.coerceIn(0f, 1f))

    fun of(power: Double, stat: Int): Float = (2.0 + power.coerceIn(40.0, 120.0) / 80.0 * stat / 10.0).coerceAtMost(30.0).toFloat()
}
