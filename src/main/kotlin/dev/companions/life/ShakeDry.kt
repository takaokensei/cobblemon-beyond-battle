package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.AwayPartners
import dev.companions.Gesture
import dev.companions.PartnerMind
import dev.companions.PartnerOrder
import dev.companions.Turn
import dev.companions.serverLevel
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.WeakHashMap

internal object ShakeDryPolicy {
    fun shouldReact(wasWet: Boolean, wetNow: Boolean, waterType: Boolean, turnFree: Boolean, cooldownReady: Boolean) =
        wasWet && !wetNow && !waterType && turnFree && cooldownReady
}

/** A short shared shake and a few droplets when a non-Water partner dries off. */
internal object ShakeDry {
    private const val SCAN_TICKS = 10L
    private const val COOLDOWN_TICKS = 400
    private val wasWet = WeakHashMap<PokemonEntity, Boolean>()
    private val readyAt = WeakHashMap<PokemonEntity, Int>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) forget(entity)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            wasWet.clear()
            readyAt.clear()
        }
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        if (now % SCAN_TICKS != 0L) return
        for (owner in server.playerList.players) {
            for (pokemon in Cobblemon.storage.getParty(owner)) {
                val actor = pokemon.entity ?: continue
                if (actor.level() !== owner.level() || !actor.isAlive || actor.isRemoved) continue
                reactIfDry(owner, actor)
            }
        }
    }

    private fun reactIfDry(owner: ServerPlayer, actor: PokemonEntity) {
        val waterType = actor.pokemon.types.any { it.showdownId == "water" }
        if (waterType) {
            wasWet.remove(actor)
            return
        }
        val wetNow = actor.isInWater || actor.level().isRainingAt(actor.blockPosition())
        if (wetNow) {
            wasWet[actor] = true
            return
        }
        val soaked = wasWet[actor] == true
        if (!ShakeDryPolicy.shouldReact(
                soaked, wetNow, waterType,
                Turn.free(actor) && PartnerMind.activity(actor) == null,
                actor.tickCount >= (readyAt[actor] ?: 0),
            ) || !PartnerOrder.ready(owner, actor) || AwayPartners.contains(actor.uuid) ||
            actor.distanceToSqr(owner) > 24.0 * 24.0
        ) return
        if (!Turn.take(actor, 36, Gesture.SHAKE)) return

        wasWet.remove(actor)
        readyAt[actor] = actor.tickCount + COOLDOWN_TICKS + actor.random.nextInt(200)
        val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(owner) }
        PlayPosableAnimationPacket(actor.id, setOf(Gesture.SHAKE), emptyList()).sendToPlayers(viewers)
        actor.serverLevel().sendParticles(
            ParticleTypes.SPLASH,
            actor.x, actor.y + actor.bbHeight * 0.55, actor.z,
            12, actor.bbWidth * 0.45, actor.bbHeight * 0.3, actor.bbWidth * 0.45, 0.08,
        )
    }

    private fun forget(actor: PokemonEntity) {
        wasWet.remove(actor)
        readyAt.remove(actor)
    }
}
