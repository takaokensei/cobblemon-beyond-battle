package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import com.cobblemon.mod.common.pokemon.Pokemon
import dev.companions.work.Trip
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.WeakHashMap

internal enum class FullMoonReaction { NONE, HOWL, SPIN }

/** A visible full moon gets a small, species-specific answer from nearby calm partners. */
internal object FullMoonGestures {
    private const val RANGE_SQUARED = 225.0
    private const val TURN_TICKS = 60
    private const val SPIN_TICKS = 40
    private val wolfLike = setOf(
        "arcanine", "growlithe", "houndoom", "houndour", "lucario", "lycanroc", "mightyena",
        "poochyena", "rockruff", "zacian", "zamazenta", "zoroark", "zorua",
    )
    private data class Schedule(val day: Long, val at: Long)
    private data class Spin(val trainer: ServerPlayer, val began: Int, val yaw: Float)
    private val schedules = WeakHashMap<Pokemon, Schedule>()
    private val reactedDay = WeakHashMap<Pokemon, Long>()
    private val spins = WeakHashMap<PokemonEntity, Spin>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server -> tick(server) }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) {
                spins.remove(entity)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            schedules.clear()
            reactedDay.clear()
            spins.clear()
        }
    }

    fun action(species: String, fairy: Boolean, eligible: Boolean): FullMoonReaction = when {
        !eligible -> FullMoonReaction.NONE
        fairy -> FullMoonReaction.SPIN
        species.lowercase() in wolfLike -> FullMoonReaction.HOWL
        else -> FullMoonReaction.NONE
    }

    /** Shared by the night scan and GameTests; an order or another gesture can still take the turn first. */
    fun perform(trainer: ServerPlayer, actor: PokemonEntity, day: Long, reaction: FullMoonReaction): Boolean {
        val mon = actor.pokemon
        if (reaction == FullMoonReaction.NONE || reactedDay[mon] == day || !Turn.take(actor, TURN_TICKS, if (reaction == FullMoonReaction.SPIN) Gesture.DANCE else Gesture.CURIOUS)) return false
        reactedDay[mon] = day
        val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(trainer) }
        when (reaction) {
            FullMoonReaction.HOWL -> {
                actor.lookControl.setLookAt(actor.x + 0.2, actor.y + 8.0, actor.z + 0.2, 30f, 25f)
                PlayPosableAnimationPacket(actor.id, setOf(Gesture.CURIOUS), emptyList()).sendToPlayers(viewers)
                if (!actor.isSilent) actor.cry()
            }
            FullMoonReaction.SPIN -> {
                spins[actor] = Spin(trainer, actor.tickCount, actor.yBodyRot)
                PlayPosableAnimationPacket(actor.id, setOf(Gesture.DANCE), emptyList()).sendToPlayers(viewers)
            }
            FullMoonReaction.NONE -> return false
        }
        return true
    }

    private fun tick(server: MinecraftServer) {
        advanceSpins()
        val level = server.overworld()
        if (level.gameTime % 10L != 0L || !level.isNight || level.dayTime / 24000L % 8L != 0L || level.isRaining) return
        val day = level.dayTime / 24000L
        for (trainer in server.playerList.players) {
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                if (actor.level() !== trainer.level() || actor.distanceToSqr(trainer) > RANGE_SQUARED ||
                    !actor.isAlive || actor.isBattling || actor.isBusy || actor.isSleeping || actor.beamMode != 0 ||
                    !PartnerOrder.ready(trainer, actor) || AwayPartners.contains(actor.uuid) ||
                    !actor.navigation.isDone || !level.isPositionEntityTicking(actor.blockPosition()) ||
                    !level.canSeeSky(actor.blockPosition().above()) ||
                    PartnerMind.mood(actor)?.let { it != PartnerMood.CALM } == true || PartnerMind.activity(actor) != null
                ) continue

                val reaction = action(
                    actor.pokemon.species.resourceIdentifier.path,
                    actor.pokemon.types.any { it.showdownId == "fairy" },
                    eligible = true,
                )
                if (reaction == FullMoonReaction.NONE || reactedDay[actor.pokemon] == day) continue
                val schedule = schedules[actor.pokemon]?.takeIf { it.day == day }
                    ?: Schedule(day, level.gameTime + actor.random.nextInt(900)).also { schedules[actor.pokemon] = it }
                if (level.gameTime >= schedule.at && perform(trainer, actor, day, reaction)) schedules.remove(actor.pokemon)
            }
        }
    }

    fun isSpinning(actor: PokemonEntity) = actor in spins

    private fun advanceSpins() {
        for ((actor, spin) in spins.toMap()) {
            if (!actor.isAlive || !PartnerOrder.ready(spin.trainer, actor)) {
                spins.remove(actor)
                continue
            }
            Trip.hold(actor)
            val elapsed = actor.tickCount - spin.began
            if (elapsed >= SPIN_TICKS) {
                actor.setYRot(spin.yaw)
                actor.setYBodyRot(spin.yaw)
                actor.setYHeadRot(spin.yaw)
                spins.remove(actor)
                continue
            }
            val yaw = spin.yaw + 360f * elapsed / SPIN_TICKS
            actor.setYRot(yaw)
            actor.setYBodyRot(yaw)
            actor.setYHeadRot(yaw)
        }
    }
}
