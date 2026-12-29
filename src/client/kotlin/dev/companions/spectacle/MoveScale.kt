package dev.companions.spectacle

import net.minecraft.world.entity.Entity

/**
 * Visual radius only. Keep the hand-tuned size on small partners. Height helps tall,
 * narrow bodies, but counts less than width so a long neck cannot fill the view.
 * Capture once per cast so changes of stance do not make a projectile pulse.
 */
internal fun Entity?.moveScale(): Double {
    if (this == null) return 1.0
    val span = maxOf(bbWidth.toDouble(), bbHeight * 0.70)
    return 1.0 + (span - 0.85).coerceIn(0.0, 1.5) * 0.40
}
