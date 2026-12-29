package dev.companions

import kotlin.math.hypot

/** Pure, Minecraft-free rules for Water-type swim escort, breathing bubbles, and low-air rescue. */
object DivePolicy {
    const val MAX_PARTNER_DISTANCE = 22.0
    const val ESCORT_LEAD_DISTANCE = 2.6
    const val BUBBLE_INTERVAL_TICKS = 10
    const val AIR_REPLENISH_INTERVAL_TICKS = 20
    const val BUBBLE_AIR_GAIN = 45
    const val BUBBLE_RANGE = 4.5
    const val LOW_AIR_THRESHOLD = 90
    const val SAFE_AIR_THRESHOLD = 210
    const val RESCUE_UPWARD_SPEED = 0.28
    const val RESCUE_PULL_RANGE = 6.0
    const val DRY_GRACE_TICKS = 120
    const val WATER_SEARCH_RANGE = 6

    fun isWaterType(types: Collection<String>): Boolean =
        types.any { it.equals("water", ignoreCase = true) }

    fun needsRescue(airSupply: Int, maxAirSupply: Int, submerged: Boolean): Boolean =
        submerged && maxAirSupply > 0 && airSupply <= LOW_AIR_THRESHOLD

    fun shouldGiveBubble(ticksSinceLast: Int, distance: Double, submerged: Boolean): Boolean =
        submerged && ticksSinceLast >= AIR_REPLENISH_INTERVAL_TICKS && distance <= BUBBLE_RANGE

    fun shouldResetRescue(airSupply: Int, submerged: Boolean): Boolean =
        !submerged || airSupply >= SAFE_AIR_THRESHOLD

    fun nextAir(current: Int, max: Int, gain: Int = BUBBLE_AIR_GAIN): Int =
        (current + gain.coerceAtLeast(0)).coerceIn(0, max.coerceAtLeast(0))

    /** Computes a lead point ahead of the trainer along their swim direction. */
    fun computeLeadPoint(
        px: Double, py: Double, pz: Double,
        lookX: Double, lookY: Double, lookZ: Double,
        dist: Double = ESCORT_LEAD_DISTANCE,
    ): Triple<Double, Double, Double> {
        val len = hypot(hypot(lookX, lookZ), lookY)
        val (nx, ny, nz) = if (len > 1e-4) {
            Triple(lookX / len, (lookY / len).coerceIn(-0.45, 0.45), lookZ / len)
        } else {
            Triple(0.0, 0.0, 1.0)
        }
        return Triple(px + nx * dist, py + ny * dist, pz + nz * dist)
    }

    fun shouldStop(
        trainerAlive: Boolean,
        sameLevel: Boolean,
        partnerReady: Boolean,
        distance: Double,
        dryTicks: Int,
    ): Boolean =
        !trainerAlive || !sameLevel || !partnerReady || distance > MAX_PARTNER_DISTANCE || dryTicks > DRY_GRACE_TICKS
}
