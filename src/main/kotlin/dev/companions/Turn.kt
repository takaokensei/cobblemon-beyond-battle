package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.server.level.ServerLevel
import java.util.WeakHashMap

/** Server ticks, shared across actors even when they were sent out at different times. */
internal class GesturePace {
    private var quietUntil = 0L
    private var last: String? = null
    private var started = 0L
    private var pause = 0

    fun resting(now: Long) = now < quietUntil

    fun start(now: Long, ticks: Int, gesture: String, neighbors: List<GesturePace>): Boolean {
        if (resting(now) || !mark(now, gesture, neighbors)) return false
        // Ten-minute replay in TurnTest: a longer group pause leaves room for individual responses.
        pause = if (neighbors.isEmpty()) 50 else 70
        quietUntil = now + ticks + pause
        return true
    }

    fun mark(now: Long, gesture: String, neighbors: List<GesturePace>): Boolean {
        if (gesture != Gesture.DANCE && neighbors.any { it.last == gesture && now - it.started < 20 }) return false
        last = gesture
        started = now
        return true
    }

    fun finish(now: Long) { quietUntil = now + pause }
}

/** Body ownership and voluntary rest are separate. Fear, hurt and orders never wait for idle pacing. */
internal object Turn {
    private val until = WeakHashMap<PokemonEntity, Int>()
    private val pace = WeakHashMap<PokemonEntity, GesturePace>()

    /** Set once by [Companions], which owns the orders. */
    var ordered: (PokemonEntity) -> Boolean = { false }

    fun free(actor: PokemonEntity) = actor.tickCount >= (until[actor] ?: 0) && !ordered(actor)

    @JvmOverloads
    fun take(actor: PokemonEntity, ticks: Int, gesture: String, now: Long = actor.level().gameTime): Boolean {
        if (!free(actor)) return false
        val own = pace.getOrPut(actor) { GesturePace() }
        if (own.resting(now)) return false
        if (!own.start(now, ticks, gesture, neighbors(actor))) return false
        hold(actor, ticks)
        return true
    }

    /** An answer to the trainer or to danger. It needs a free body, but it does not wait for the idle pace. */
    fun answer(actor: PokemonEntity, ticks: Int): Boolean {
        if (!free(actor)) return false
        hold(actor, ticks)
        return true
    }

    /** A delayed smile needs its own check at the frame it plays, not when the walk began. */
    fun accent(actor: PokemonEntity, clip: String): Boolean =
        !ordered(actor) && pace[actor]?.mark(actor.level().gameTime, clip, neighbors(actor)) == true

    // Scan only on a real request, never on the per-tick free() path. Wild Pokémon don't count.
    private fun neighbors(actor: PokemonEntity) =
        actor.serverLevel().getEntitiesOfClass(PokemonEntity::class.java, actor.boundingBox.inflate(10.0)) {
            it !== actor && it.isAlive && it.ownerUUID != null && it.distanceToSqr(actor) <= 100.0
        }.map { pace.getOrPut(it) { GesturePace() } }

    /** Fear does not wait for its turn. */
    fun hold(actor: PokemonEntity, ticks: Int) {
        until[actor] = actor.tickCount + ticks
    }

    @JvmOverloads
    fun done(actor: PokemonEntity, now: Long = actor.level().gameTime) {
        until.remove(actor)
        pace[actor]?.finish(now)
    }

    /** A fresh start for the GameTests, without the rest after a gesture. */
    fun forget(actor: PokemonEntity) {
        until.remove(actor)
        pace.remove(actor)
    }

    fun clear() {
        until.clear()
        pace.clear()
    }
}

internal fun PokemonEntity.serverLevel() = level() as ServerLevel
