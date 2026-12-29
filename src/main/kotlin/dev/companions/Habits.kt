package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.google.gson.JsonParser
import net.minecraft.server.level.ServerPlayer
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

/** Species-specific idle gestures, loaded when their animation resource exists. */
object Habits {
    class Habit(val clip: String, val ticks: Int)

    private const val REST = 400
    private const val SPREAD = 500
    private val known = ConcurrentHashMap<String, Optional<Habit>>()

    fun of(species: String): Habit? = known.getOrPut(species) {
        val group = "companions_habit_$species"
        val name = "animation.$group.habit"
        val found = Habits::class.java.getResourceAsStream("/assets/companions/bedrock/animations/$group.animation.json")
            ?.reader()?.use { JsonParser.parseReader(it).asJsonObject.getAsJsonObject("animations").getAsJsonObject(name) }
        Optional.ofNullable(found?.let { Habit(Gesture.habit(species), (it["animation_length"].asDouble * 20).toInt()) })
    }.orElse(null)

    /** 20 to 45 seconds, so that it stays a surprise. */
    fun pause(actor: PokemonEntity) = REST + actor.random.nextInt(SPREAD)

    /** Plays the gesture for the trainer. Returns its length in ticks, or null when this species has none. */
    fun play(trainer: ServerPlayer, actor: PokemonEntity): Int? {
        val habit = of(actor.pokemon.species.showdownId()) ?: return null
        if (!Turn.take(actor, habit.ticks, habit.clip)) return null
        Viewers.playGesture(actor, setOf(habit.clip), trainer)
        return habit.ticks
    }
}
