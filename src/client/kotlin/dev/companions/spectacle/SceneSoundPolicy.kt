package dev.companions.spectacle

import net.minecraft.resources.ResourceLocation

/** Which sounds a scene takes the place of: those of its own move, and the chimes that gather and release it. */
object SceneSoundPolicy {
    private val chimes = setOf("block.amethyst_block.chime", "block.amethyst_block.resonate", "block.beacon.power_select")

    fun replaces(move: String, sound: ResourceLocation): Boolean = when (sound.namespace) {
        "cobblemon" -> sound.path.startsWith("move.$move.") || sound.path.startsWith("impact.")
        "minecraft" -> sound.path in chimes
        else -> false
    }
}
