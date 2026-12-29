package dev.companions

import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import java.util.UUID
import java.util.WeakHashMap

/** A calm partner greets a nearby wild relative without approaching or distracting it for long. */
internal object LifeWild {
    private const val RANGE = 6.0
    private val cooldown = WeakHashMap<PokemonEntity, Long>()
    private val wildCooldown = mutableMapOf<UUID, Long>()
    private val answering = WeakHashMap<PokemonEntity, Pending>()

    private data class Pending(val wild: PokemonEntity, val encounter: WildGreetingEncounter)

    fun register() {
        ServerTickEvents.START_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            for ((actor, pending) in answering.toMap()) {
                val trainer = actor.pokemon.getOwnerPlayer()
                val valid = trainer != null && canContinue(trainer, actor, pending.wild)
                when (pending.encounter.advance(now, valid, pending.wild.isAlive && !pending.wild.isRemoved)) {
                    WildGreetingStep.ANSWER -> answer(trainer!!, actor, pending.wild)
                    WildGreetingStep.WAITING -> Unit
                    WildGreetingStep.ENDED, WildGreetingStep.INTERRUPTED -> answering.remove(actor)
                }
                if (pending.encounter.finished) answering.remove(actor)
            }

            if (now % 200L == 0L) wildCooldown.entries.removeIf { it.value <= now }
            for (trainer in server.playerList.players) {
                if ((now + trainer.id) % 10L != 0L) continue
                for (mon in com.cobblemon.mod.common.Cobblemon.storage.getParty(trainer)) {
                    mon.entity?.let { greetIfPossible(trainer, it, now) }
                }
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            cooldown.clear()
            wildCooldown.clear()
            answering.clear()
        }
    }

    private fun greetIfPossible(trainer: ServerPlayer, actor: PokemonEntity, now: Long) {
        if (cooldown[actor]?.let { it > now } == true || !canApproachWild(trainer, actor)) return
        val actorFamily = family(actor.pokemon.species)
        val wild = actor.level().getEntitiesOfClass(PokemonEntity::class.java, actor.boundingBox.inflate(RANGE)) {
            it !== actor && validWild(actor, it) && family(it.pokemon.species) == actorFamily &&
                (wildCooldown[it.uuid] ?: 0L) <= now && actor.distanceToSqr(it) <= RANGE * RANGE && actor.hasLineOfSight(it)
        }.minByOrNull { actor.distanceToSqr(it) } ?: return

        if (!WildGreetingRules.canStart(
                partnerReady = PartnerOrder.ready(trainer, actor),
                partnerCalm = PartnerMind.mood(actor)?.let { it == PartnerMood.CALM } ?: true,
                partnerFree = PartnerMind.activity(actor) == null,
                wildOwnerless = wild.ownerUUID == null && wild.pokemon.isWild(),
                wildCalm = wild.target == null && wild.hurtTime == 0 && !wild.isBusy && !wild.isBattling,
                sameFamily = family(wild.pokemon.species) == actorFamily,
                visible = actor.hasLineOfSight(wild),
                trainerNearby = actor.distanceToSqr(trainer) <= RANGE * RANGE,
                coolingDown = (cooldown[actor] ?: 0L) > now || (wildCooldown[wild.uuid] ?: 0L) > now,
            )) return

        if (!Turn.take(actor, 60, Gesture.HAPPY)) return
        // Give this short social beat room; it does not set a target or replace an order.
        PartnerMind.yieldToOrder(actor)
        actor.lookControl.setLookAt(wild, 35f, 25f)
        show(actor, trainer, Gesture.HAPPY)
        if (!actor.isSilent) actor.cry()

        val answers = WildGreetingRules.shouldAnswer(actor.random.nextInt(3))
        answering[actor] = Pending(wild, WildGreetingEncounter(now + 20L + actor.random.nextInt(13), answers))
        cooldown[actor] = now + 600L + actor.random.nextInt(600)
        wildCooldown[wild.uuid] = now + 1200L
    }

    private fun canApproachWild(trainer: ServerPlayer, actor: PokemonEntity) =
        PartnerOrder.ready(trainer, actor) && !Turn.ordered(actor) && !AwayPartners.contains(actor.uuid) &&
            actor.distanceToSqr(trainer) <= RANGE * RANGE &&
            actor.hasLineOfSight(trainer) &&
            (PartnerMind.mood(actor) == null || PartnerMind.mood(actor) == PartnerMood.CALM) &&
            PartnerMind.activity(actor) == null

    private fun canContinue(trainer: ServerPlayer, actor: PokemonEntity, wild: PokemonEntity) =
        canApproachWild(trainer, actor) && validWild(actor, wild) && actor.distanceToSqr(wild) <= RANGE * RANGE &&
            family(actor.pokemon.species) == family(wild.pokemon.species) && actor.hasLineOfSight(wild)

    private fun validWild(actor: PokemonEntity, wild: PokemonEntity) =
        wild.isAlive && !wild.isRemoved && wild.level() === actor.level() && wild.ownerUUID == null &&
            wild.pokemon.isWild() && !wild.isInvisible && !wild.isBusy && !wild.isBattling && !wild.isEvolving &&
            !wild.isSleeping && wild.beamMode == 0 && !wild.isPassenger && !wild.isVehicle && !wild.isNoAi &&
            wild.target == null && wild.hurtTime == 0

    private fun answer(trainer: ServerPlayer, actor: PokemonEntity, wild: PokemonEntity) {
        wild.lookControl.setLookAt(actor, 35f, 25f)
        show(wild, trainer, Gesture.HAPPY)
        if (!wild.isSilent) wild.cry()
    }

    private fun show(actor: PokemonEntity, trainer: ServerPlayer, clip: String) {
        Viewers.playGesture(actor, linkedSetOf(clip, "cry"), trainer)
    }

    private fun family(species: com.cobblemon.mod.common.pokemon.Species): ResourceLocation {
        var current = species
        val visited = mutableSetOf<ResourceLocation>()
        while (visited.add(current.resourceIdentifier)) {
            current = current.preEvolution?.species ?: return current.resourceIdentifier
        }
        return current.resourceIdentifier
    }
}

internal object WildGreetingRules {
    @JvmStatic
    fun canStart(
        partnerReady: Boolean,
        partnerCalm: Boolean,
        partnerFree: Boolean,
        wildOwnerless: Boolean,
        wildCalm: Boolean,
        sameFamily: Boolean,
        visible: Boolean,
        trainerNearby: Boolean,
        coolingDown: Boolean,
    ) = partnerReady && partnerCalm && partnerFree && wildOwnerless && wildCalm && sameFamily &&
        visible && trainerNearby && !coolingDown

    @JvmStatic fun shouldAnswer(roll: Int) = Math.floorMod(roll, 3) == 0
}

internal enum class WildGreetingStep { WAITING, ANSWER, ENDED, INTERRUPTED }

/** A pending reply ends early when the trainer gives an order or the wild neighbor leaves. */
internal class WildGreetingEncounter(private val answerAt: Long, private val willAnswer: Boolean) {
    var finished = false
        private set

    fun advance(now: Long, partnerReady: Boolean, wildPresent: Boolean): WildGreetingStep {
        if (finished) return WildGreetingStep.ENDED
        if (!partnerReady) {
            finished = true
            return WildGreetingStep.INTERRUPTED
        }
        if (!wildPresent) {
            finished = true
            return WildGreetingStep.ENDED
        }
        if (now < answerAt) return WildGreetingStep.WAITING
        finished = true
        return if (willAnswer) WildGreetingStep.ANSWER else WildGreetingStep.ENDED
    }
}
