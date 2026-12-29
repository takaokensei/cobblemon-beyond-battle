package dev.companions

object PartnerFindPolicy {
    private const val CENTER_DOT = 0.72

    fun shouldShow(hasActor: Boolean, hasLineOfSight: Boolean, viewDot: Double): Boolean =
        !hasActor || !hasLineOfSight || !viewDot.isFinite() || viewDot <= CENTER_DOT
}
