package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/** A nearby partner greets its trainer once when they wake from a Minecraft bed. */
internal object GoodMorning {
    private val sleeping = mutableMapOf<UUID, Boolean>()

    fun register() {
        ServerTickEvents.START_SERVER_TICK.register { server ->
            for (trainer in server.playerList.players) {
                val asleep = trainer.isSleeping
                val wasAsleep = sleeping.put(trainer.uuid, asleep) ?: false
                if (wasAsleep && !asleep) greet(trainer)
            }
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> sleeping.remove(handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPED.register { sleeping.clear() }
    }

    private fun greet(trainer: ServerPlayer) {
        val partner = Cobblemon.storage.getParty(trainer).asSequence()
            .mapNotNull { it.entity }
            .filter { it.level() === trainer.level() && it.isAlive && !it.isBusy && !it.isBattling && !it.isEvolving }
            .filter { it.distanceToSqr(trainer) <= 64.0 && PartnerOrder.ready(trainer, it) }
            .minByOrNull { it.distanceToSqr(trainer) } ?: return

        val clip = if (Math.floorMod(partner.tickCount + partner.id, 3) == 0) Gesture.HAPPY else "cry"
        if (!Turn.take(partner, 50, clip)) return
        // Look up and answer with a familiar Cobblemon clip; no custom sound or asset is needed.
        partner.lookAt(trainer, 35f, 35f)
        if (partner.distanceToSqr(trainer) > 6.25) partner.navigation.moveTo(trainer, 0.85)
        Viewers.playGesture(partner, setOf(clip), trainer)
    }
}
