package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

/** Bubbles rise from a partner's face while it is under water, faster when it swims hard. */
internal object TraceBubbles {
    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
    }

    private fun tick(server: MinecraftServer) {
        for (trainer in server.playerList.players) {
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                val moving = hurrying(actor)
                if (!BubbleTracePolicy.shouldEmit(
                        actor.isUnderWater, ready(actor, trainer), actor.tickCount, moving,
                    )) continue
                val width = actor.bbWidth.toDouble().coerceIn(0.18, 0.7)
                trainer.serverLevel().sendParticles(
                    trainer, ParticleTypes.BUBBLE, false,
                    actor.x, actor.eyeY - 0.12, actor.z,
                    BubbleTracePolicy.count(moving), width * 0.07, 0.025, width * 0.07, 0.008,
                )
            }
        }
    }

    fun eligible(actor: PokemonEntity, trainer: ServerPlayer) = actor.isUnderWater && ready(actor, trainer)

    private fun ready(actor: PokemonEntity, trainer: ServerPlayer) =
        actor.ownerUUID == trainer.uuid && actor.level() === trainer.level() &&
            actor.distanceToSqr(trainer) <= 32.0 * 32.0 && PartnerOrder.ready(trainer, actor)

    private fun hurrying(actor: PokemonEntity) = actor.isSprinting || actor.deltaMovement.lengthSqr() >= 0.0064
}

internal object BubbleTracePolicy {
    fun shouldEmit(underwater: Boolean, ready: Boolean, tick: Int, moving: Boolean) =
        underwater && ready && Math.floorMod(tick, interval(moving)) == 0
    fun interval(moving: Boolean) = if (moving) 5 else 12
    fun count(moving: Boolean) = if (moving) 4 else 2
}
