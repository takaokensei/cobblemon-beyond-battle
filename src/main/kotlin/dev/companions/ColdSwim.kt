package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import java.util.WeakHashMap

/** A short, voluntary shiver after a cold-water swim. */
internal object ColdSwim {
    private const val REACTION_TICKS = 70
    private const val COOLDOWN_TICKS = 600
    private val states = WeakHashMap<PokemonEntity, State>()

    private class State(var inColdWater: Boolean) {
        var until = 0
        var cooldownUntil = 0
        var nextFlurry = 0
    }

    fun tick(trainer: ServerPlayer, actor: PokemonEntity): Boolean {
        if (!PartnerOrder.ready(trainer, actor) || AwayPartners.contains(actor.uuid)) {
            states.remove(actor)
            return false
        }

        val now = actor.tickCount
        val inColdWater = actor.isInWater && actor.level().getBiome(actor.blockPosition()).value()
            .coldEnoughToSnow(actor.blockPosition())
        val state = states.getOrPut(actor) { State(inColdWater) }
        val emerged = ColdSwimPolicy.emerged(state.inColdWater, inColdWater)
        state.inColdWater = inColdWater
        if (emerged) begin(trainer, actor)

        if (now >= state.until || state.until == 0) return false
        if (!PartnerOrder.ready(trainer, actor) || actor.level() !== trainer.level()) {
            states.remove(actor)
            return false
        }
        if (actor.distanceToSqr(trainer) > 2.25) {
            actor.navigation.moveTo(trainer, 0.8)
        } else {
            actor.navigation.stop()
        }
        actor.lookControl.setLookAt(trainer, 30f, 30f)
        if (now >= state.nextFlurry) {
            state.nextFlurry = now + 10
            val pos = actor.position().add(0.0, actor.bbHeight * 0.65, 0.0)
            trainer.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE,
                pos.x, pos.y, pos.z, 4, 0.16, 0.18, 0.16, 0.015)
        }
        return true
    }

    fun begin(trainer: ServerPlayer, actor: PokemonEntity): Boolean {
        if (!ColdSwimPolicy.dislikesCold(actor.pokemon.types.map { it.showdownId })) return false
        val now = actor.tickCount
        val state = states.getOrPut(actor) { State(false) }
        if (now < state.cooldownUntil) return false
        state.until = now + REACTION_TICKS
        state.cooldownUntil = now + COOLDOWN_TICKS
        state.nextFlurry = now
        Turn.hold(actor, REACTION_TICKS)
        PartnerMind.yieldToOrder(actor)
        Viewers.playGesture(actor, setOf(Gesture.SHAKE), trainer)
        val species = actor.pokemon.species.resourceIdentifier
        val cry = SoundEvent.createVariableRangeEvent(species.withPath("pokemon.${species.path}.cry"))
        if (!actor.isSilent) trainer.playNotifySound(cry, SoundSource.NEUTRAL, 0.28f, 0.72f)
        return true
    }
}

internal object ColdSwimPolicy {
    fun dislikesCold(types: List<String>) = types.any { it in setOf("fire", "grass", "ground", "bug") } &&
        "water" !in types && "ice" !in types

    fun emerged(previouslyCold: Boolean, currentlyCold: Boolean) = previouslyCold && !currentlyCold
}
