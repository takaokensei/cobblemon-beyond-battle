package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.AwayPartners
import dev.companions.Gesture
import dev.companions.PartnerMind
import dev.companions.PartnerMood
import dev.companions.PartnerOrder
import dev.companions.Turn
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.component.DataComponents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import java.util.UUID

internal object PartnerBegPolicy {
    private val berryFoods = setOf(Items.APPLE, Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.MELON_SLICE)
    private val fishFoods = setOf(Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.COOKED_COD, Items.COOKED_SALMON)
    private val meatFoods = setOf(Items.BEEF, Items.CHICKEN, Items.PORKCHOP, Items.MUTTON, Items.RABBIT,
        Items.COOKED_BEEF, Items.COOKED_CHICKEN, Items.COOKED_PORKCHOP, Items.COOKED_MUTTON, Items.COOKED_RABBIT)

    fun likes(stack: ItemStack, types: Collection<String>): Boolean {
        if (stack.isEmpty || !stack.has(DataComponents.FOOD)) return false
        return when {
            types.any { it in setOf("water", "ice") } -> stack.item in fishFoods || stack.item in berryFoods
            types.any { it in setOf("grass", "bug", "fairy") } -> stack.item in berryFoods
            types.any { it in setOf("fire", "dark") } -> stack.item in meatFoods
            else -> stack.item in meatFoods || stack.item in berryFoods || stack.item == Items.BREAD || stack.item == Items.BAKED_POTATO
        }
    }

    fun canStart(ready: Boolean, calm: Boolean, free: Boolean, close: Boolean, likesFood: Boolean, offCooldown: Boolean) =
        ready && calm && free && close && likesFood && offCooldown
}

/** A nearby partner notices food its nature would eat, comes close, then politely loses interest. */
internal object PartnerBeg {
    private const val RANGE = 8.0
    private const val COOLDOWN = 500L
    private val cooldownUntil = mutableMapOf<UUID, Long>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerLifecycleEvents.SERVER_STOPPED.register { cooldownUntil.clear() }
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        cooldownUntil.entries.removeIf { it.value <= now }
        for (trainer in server.playerList.players) {
            if ((now + trainer.id) % 10L != 0L) continue
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                if (actor.level() !== trainer.level() || !actor.isAlive || actor.isRemoved) continue
                val calm = PartnerMind.mood(actor).let { it == null || it == PartnerMood.CALM }
                val food = sequenceOf(trainer.mainHandItem, trainer.offhandItem).firstOrNull {
                    PartnerBegPolicy.likes(it, actor.pokemon.types.map { type -> type.showdownId })
                } != null
                if (!PartnerBegPolicy.canStart(
                        ready = PartnerOrder.ready(trainer, actor),
                        calm = calm,
                        free = !Turn.ordered(actor) && !AwayPartners.contains(actor.uuid) && PartnerMind.activity(actor) == null,
                        close = actor.distanceToSqr(trainer) <= RANGE * RANGE,
                        likesFood = food,
                        offCooldown = now >= (cooldownUntil[actor.uuid] ?: 0L),
                    ) || !Turn.take(actor, 60, "beg")
                ) continue

                PartnerMind.yieldToOrder(actor)
                actor.lookControl.setLookAt(trainer, 35f, 25f)
                if (actor.distanceToSqr(trainer) > 7.0) {
                    val toward = actor.position().subtract(trainer.position()).normalize()
                    val stop = trainer.position().add(toward.scale(2.1))
                    actor.navigation.moveTo(stop.x, stop.y, stop.z, 0.85)
                }
                val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(trainer) }
                PlayPosableAnimationPacket(actor.id, linkedSetOf(Gesture.CURIOUS, "cry"), emptyList()).sendToPlayers(viewers)
                cooldownUntil[actor.uuid] = now + COOLDOWN
            }
        }
    }
}
