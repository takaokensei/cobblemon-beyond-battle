package dev.companions

import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvent

/** Local event names retain translated subtitles. sounds.json delegates both to Cobblemon. */
object CompanionsSounds {
    val ACTOR = register("move.flamethrower.actor")
    val TARGET = register("move.flamethrower.target")
    val ALL = listOf(ACTOR, TARGET)

    private fun register(path: String): SoundEvent {
        val id = ResourceLocation.fromNamespaceAndPath("companions", path)
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id))
    }

    fun registerAll() {
        // Trigger class initialization during mod init.
        ALL.size
    }
}
