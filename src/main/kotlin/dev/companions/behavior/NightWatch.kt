package dev.companions.behavior

/** Small, deterministic policy for the dusk behavior. */
internal object NightWatch {
    enum class Action { WATCH_SKY, SEEK_LIGHT }

    fun action(isNight: Boolean, typeIds: Iterable<String>): Action? {
        if (!isNight) return null
        return if (typeIds.any { it == "dark" || it == "ghost" }) Action.WATCH_SKY else Action.SEEK_LIGHT
    }
}
