package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.AwayPartners
import dev.companions.Gesture
import dev.companions.PartnerMind
import dev.companions.PartnerOrder
import dev.companions.PartnerMood
import dev.companions.Turn
import dev.companions.clipBlock
import dev.companions.serverLevel
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.level.Level
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal object SunsetPolicy {
    const val DAY_TICKS = 24_000L
    const val DUSK_START = 12_000L
    const val DUSK_END = 12_600L

    fun shouldWatch(dayTime: Long, westIsOpen: Boolean, available: Boolean, watchedToday: Boolean): Boolean {
        val time = Math.floorMod(dayTime, DAY_TICKS)
        return time in DUSK_START until DUSK_END && westIsOpen && available && !watchedToday
    }
}

/** An idle partner turns toward the western sky for a few seconds at sunset. */
internal object PartnerSunset {
    private const val SCAN_TICKS = 20L
    private const val RADIUS_SQUARED = 144.0
    private const val WEST_DISTANCE = 16.0
    private const val LOOK_TICKS = 50
    private val watchedDay = WeakHashMap<PokemonEntity, Long>()
    private val moments = WeakHashMap<PokemonEntity, Moment>()

    private data class Moment(val trainer: ServerPlayer, val focus: Vec3, val endsAt: Int)

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) {
                moments.remove(entity)
                watchedDay.remove(entity)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            moments.clear()
            watchedDay.clear()
        }
    }

    fun watching(actor: PokemonEntity) = actor in moments

    private fun tick(server: MinecraftServer) {
        for ((actor, moment) in moments.toMap()) {
            if (!eligible(moment.trainer, actor) || !westIsOpen(actor)) {
                finish(actor)
                continue
            }
            if (actor.tickCount >= moment.endsAt) finish(actor)
            else lookWest(actor, moment.focus)
        }

        val now = server.overworld().gameTime
        for (trainer in server.playerList.players) {
            if ((now + trainer.id) % SCAN_TICKS != 0L) continue
            val level = trainer.serverLevel()
            if (level.dimension() != Level.OVERWORLD) continue
            val day = level.dayTime / SunsetPolicy.DAY_TICKS
            if (Math.floorMod(level.dayTime, SunsetPolicy.DAY_TICKS) !in SunsetPolicy.DUSK_START until SunsetPolicy.DUSK_END)
                continue

            val partner = Cobblemon.storage.getParty(trainer).asSequence()
                .mapNotNull { it.entity }
                .filter { it !in moments && it.distanceToSqr(trainer) <= RADIUS_SQUARED && eligible(trainer, it) }
                .filter { SunsetPolicy.shouldWatch(level.dayTime, westIsOpen(it), true, watchedDay[it] == day) }
                .minByOrNull { it.distanceToSqr(trainer) } ?: continue
            if (!Turn.take(partner, LOOK_TICKS, "sunset")) continue

            val focus = westFocus(partner)
            watchedDay[partner] = day
            moments[partner] = Moment(trainer, focus, partner.tickCount + LOOK_TICKS)
            lookWest(partner, focus)
            dev.companions.Viewers.playGesture(partner, setOf(Gesture.CURIOUS), trainer)
        }
    }

    private fun eligible(trainer: ServerPlayer, actor: PokemonEntity): Boolean =
        PartnerOrder.ready(trainer, actor) && actor.distanceToSqr(trainer) <= RADIUS_SQUARED &&
            clipBlock(trainer, trainer.eyePosition, actor.eyePosition).type == HitResult.Type.MISS &&
            actor.level().dimension() == Level.OVERWORLD &&
            !AwayPartners.contains(actor.uuid) && PartnerMind.activity(actor) == null &&
            PartnerMind.mood(actor) in setOf(null, PartnerMood.CALM) && actor.navigation.isDone &&
            !actor.brain.hasMemoryValue(MemoryModuleType.WALK_TARGET) && !Turn.ordered(actor)

    private fun westFocus(actor: PokemonEntity) = actor.eyePosition.add(-WEST_DISTANCE, 2.0, 0.0)

    private fun westIsOpen(actor: PokemonEntity): Boolean {
        val eye = actor.eyePosition
        return clipBlock(actor, eye, eye.add(-WEST_DISTANCE, 2.0, 0.0)).type == HitResult.Type.MISS
    }

    private fun lookWest(actor: PokemonEntity, focus: Vec3) {
        actor.lookControl.setLookAt(focus.x, focus.y, focus.z, 35f, 25f)
    }

    private fun finish(actor: PokemonEntity) {
        moments.remove(actor)
        Turn.done(actor)
    }
}
