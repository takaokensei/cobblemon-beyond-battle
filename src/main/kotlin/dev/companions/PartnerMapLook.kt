package dev.companions

/** The map is a brief idle curiosity, never a reason to interrupt an order or another activity. */
internal object PartnerMapLook {
    private val curiousNatures = setOf("naive", "quirky", "rash", "mild", "hasty", "impish")

    fun curious(nature: String) = nature in curiousNatures

    fun eligible(distanceSqr: Double, curious: Boolean, idle: Boolean, cooldownReady: Boolean) =
        distanceSqr <= 36.0 && curious && idle && cooldownReady
}
