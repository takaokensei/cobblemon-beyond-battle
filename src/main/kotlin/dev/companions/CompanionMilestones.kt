package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

/** Persistent, data-driven progress marks for partner play. */
object CompanionMilestones {
    private fun award(player: ServerPlayer, path: String, criterion: String = "done"): Boolean {
        val advancement = player.server.advancements.get(ResourceLocation.fromNamespaceAndPath("companions", path)) ?: return false
        return player.advancements.award(advancement, criterion)
    }

    @JvmStatic
    fun firstOrder(player: ServerPlayer) = award(player, "first_order", "ordered")

    @JvmStatic
    fun firstTree(player: ServerPlayer) = award(player, "first_tree")

    @JvmStatic
    fun fullCharge(player: ServerPlayer) = award(player, "full_charge")

    @JvmStatic
    fun firstDefense(player: ServerPlayer) = award(player, "first_defense")

    /** Each type is an advancement criterion, so progress survives changing party members and server restarts. */
    @JvmStatic
    fun observeTypes(player: ServerPlayer, types: Iterable<String>): Int =
        CompanionMilestoneRules.typeCriteria(types).count { award(player, "every_type", it) }

    @JvmStatic
    fun isComplete(player: ServerPlayer, path: String): Boolean {
        val advancement = player.server.advancements.get(ResourceLocation.fromNamespaceAndPath("companions", path)) ?: return false
        return player.advancements.getOrStartProgress(advancement).isDone
    }

    @JvmStatic
    fun register() {
        ServerEntityEvents.ENTITY_LOAD.register { entity, level ->
            if (entity !is PokemonEntity) return@register
            val trainer = entity.pokemon.getOwnerPlayer() ?: return@register
            if (trainer.level() !== level || trainer.isSpectator || !trainer.isAlive) return@register
            if (Cobblemon.storage.getParty(trainer).none { it === entity.pokemon }) return@register
            observeTypes(trainer, entity.pokemon.types.map { it.showdownId })
        }
    }
}

internal object CompanionMilestoneRules {
    val allTypes = setOf(
        "bug", "dark", "dragon", "electric", "fairy", "fighting", "fire", "flying", "ghost",
        "grass", "ground", "ice", "normal", "poison", "psychic", "rock", "steel", "water",
    )

    fun typeCriteria(types: Iterable<String>) = types.map(String::lowercase).filter(allTypes::contains).toSet()

    fun isFullCharge(heldTicks: Int) = Timing.held(heldTicks) >= 1f
}
