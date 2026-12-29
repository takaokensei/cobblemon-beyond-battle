package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerPlayer

internal enum class BoredGame(val gesture: String) {
    TAIL_CHASE(Gesture.DANCE),
    DIG(Gesture.SHAKE),
    PEBBLE(Gesture.CURIOUS),
}

/** Three tiny idle games, shown with the shared body gestures and particles only. */
internal object BoredGames {
    const val TURN_TICKS = 54

    fun choose(nature: String, seed: Int): BoredGame {
        val roll = Math.floorMod(seed, BoredGame.entries.size)
        return when (nature) {
            "jolly", "hasty", "naive", "rash" -> if (roll == 2) BoredGame.PEBBLE else BoredGame.TAIL_CHASE
            "relaxed", "lax", "quiet", "calm" -> if (roll == 2) BoredGame.TAIL_CHASE else BoredGame.DIG
            "brave", "adamant", "naughty" -> if (roll == 2) BoredGame.DIG else BoredGame.PEBBLE
            else -> BoredGame.entries[roll]
        }
    }

    fun show(trainer: ServerPlayer, actor: PokemonEntity) {
        val game = choose(actor.pokemon.nature.name.path, actor.id + actor.tickCount / 80)
        Viewers.playGesture(actor, setOf(game.gesture), trainer)
        val level = trainer.serverLevel()
        val look = actor.lookAngle
        when (game) {
            BoredGame.TAIL_CHASE -> level.sendParticles(trainer, ParticleTypes.POOF, false,
                actor.x, actor.y + 0.18, actor.z, 3, actor.bbWidth * 0.32, 0.035, actor.bbWidth * 0.32, 0.01)
            BoredGame.DIG -> level.sendParticles(trainer, ParticleTypes.CLOUD, false,
                actor.x + look.x * 0.28, actor.y + 0.04, actor.z + look.z * 0.28,
                4, 0.16, 0.015, 0.16, 0.01)
            BoredGame.PEBBLE -> level.sendParticles(trainer, ParticleTypes.CRIT, false,
                actor.x + look.x * 0.48, actor.y + 0.16, actor.z + look.z * 0.48,
                3, 0.045, 0.025, 0.045, 0.015)
        }
    }
}
