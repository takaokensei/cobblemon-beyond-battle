package dev.companions.life

import dev.companions.Gesture
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.PartnerMind
import dev.companions.PartnerMood
import dev.companions.PartnerPresence

internal object PartnerRecallGoodbye {
    private const val MAX_DISTANCE_SQUARED = 256.0

    fun beforeRecall(actor: PokemonEntity): Boolean {
        val trainer = actor.pokemon.getOwnerPlayer() ?: return false
        if (trainer.serverLevel() !== actor.level() || !actor.isAlive || actor.isRemoved) return false
        if (!PartnerRecallGoodbyePolicy.shouldShow(
                actor.distanceToSqr(trainer), trainer.hasLineOfSight(actor), PartnerMind.mood(actor), MAX_DISTANCE_SQUARED
            )) return false

        PartnerPresence(trainer, actor).lookAt(trainer.eyePosition)
        if (!actor.isSilent) {
            dev.companions.Viewers.playGesture(actor, linkedSetOf(Gesture.HAPPY, "cry"), trainer)
        }
        return true
    }
}

internal object PartnerRecallGoodbyePolicy {
    fun shouldShow(
        distanceSquared: Double,
        hasLineOfSight: Boolean,
        mood: PartnerMood?,
        maxDistanceSquared: Double = 256.0,
    ): Boolean = distanceSquared <= maxDistanceSquared && hasLineOfSight &&
        (mood == null || mood == PartnerMood.CALM)
}
