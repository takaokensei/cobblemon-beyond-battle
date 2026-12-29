package dev.companions

enum class PartnerStatusHint { TOO_FAR, RESTING }

/** Resting takes precedence when distance and availability both explain why an order cannot start. */
object PartnerStatusHintPolicy {
    fun choose(distanceSquared: Double, resting: Boolean): PartnerStatusHint? = when {
        resting -> PartnerStatusHint.RESTING
        distanceSquared > RangePolicy.PARTNER_CONTROL_RANGE * RangePolicy.PARTNER_CONTROL_RANGE ->
            PartnerStatusHint.TOO_FAR
        else -> null
    }
}
