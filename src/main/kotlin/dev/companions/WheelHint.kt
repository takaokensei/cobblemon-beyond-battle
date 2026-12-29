package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.life.HeatRest
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

/** Show the wheel binding once per trainer and world, without adding a chat or item interaction. */
class WheelHint : ModInitializer {
    override fun onInitialize() {
        Petting.register()
        PartnerMind.register()
        LifeWild.register()
        WinterGestures.register()
        FullMoonGestures.register()
        Perch.register()
        HeatRest.register()
        dev.companions.work.Telekinesis.register()
        dev.companions.work.DigTreasure.register()
        val hint = ResourceLocation.fromNamespaceAndPath("companions", "wheel_hint")
        ServerEntityEvents.ENTITY_LOAD.register { entity, level ->
            if (entity !is PokemonEntity || entity.isBattling) return@register
            val trainer = entity.pokemon.getOwnerPlayer() ?: return@register
            if (trainer.level() !== level || trainer.isSpectator || !trainer.isAlive) return@register
            if (Cobblemon.storage.getParty(trainer).none { it === entity.pokemon }) return@register

            // A hidden criterion keeps this private across recalls, relogs and server restarts.
            val marker = level.server.advancements.get(hint) ?: return@register
            if (trainer.advancements.award(marker, "sent_out")) {
                val key = Component.keybind("key.companions.wheel").withStyle(ChatFormatting.GOLD)
                trainer.displayClientMessage(Component.translatable("wheel.companions.first_use", key), true)
            }
        }
    }
}
