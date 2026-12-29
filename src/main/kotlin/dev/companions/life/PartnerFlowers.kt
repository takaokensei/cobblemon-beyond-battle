package dev.companions.life

/** Small utility bias for idle partners noticing flowers or following bees. */
internal object PartnerFlowers {
    const val BEE_WATCH_TICKS = 54
    const val TYPE_BIAS = 40

    fun typeBias(types: Collection<String>): Int =
        if (types.any { it == "bug" || it == "grass" }) TYPE_BIAS else 0
}
