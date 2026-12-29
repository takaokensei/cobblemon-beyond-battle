package dev.companions

/** A critically hurt trainer keeps a nearby partner concerned until they recover. */
internal object TrainerWorryPolicy {
    fun remainsConcerned(currentHealth: Float, maxHealth: Float): Boolean =
        maxHealth > 0f && currentHealth > 0f && currentHealth * 3f <= maxHealth
}
