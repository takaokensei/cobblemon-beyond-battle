package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.npc.Villager
import net.minecraft.world.phys.AABB
import java.util.UUID
import java.util.WeakHashMap

/** A calm partner slows to a gentle walk near villagers; children turn to watch. */
internal object LifeVillage {
    private const val NOTICE_RANGE = 8.0
    private val active = mutableMapOf<PokemonEntity, Visit>()
    private val nextAt = WeakHashMap<PokemonEntity, Long>()

    private data class Visit(val owner: UUID, val villager: Villager, val startedAt: Long, var nextWalkAt: Long)

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerLifecycleEvents.SERVER_STOPPED.register {
            active.keys.forEach { Turn.done(it) }
            active.clear()
            nextAt.clear()
        }
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for ((actor, visit) in active.toMap()) {
            val owner = server.playerList.getPlayer(visit.owner)
            val distance = actor.distanceToSqr(visit.villager)
            val phase = VillageMannersRules.phase(
                age = (now - visit.startedAt).toInt(),
                ready = owner != null && ready(owner, actor),
                ordered = Turn.ordered(actor),
                visible = visit.villager.isAlive && !visit.villager.isRemoved && actor.level() === visit.villager.level() &&
                    distance <= NOTICE_RANGE * NOTICE_RANGE && actor.hasLineOfSight(visit.villager),
                distanceSquared = distance,
            )
            if (phase == VillageMannersPhase.DONE || phase == VillageMannersPhase.INTERRUPTED) {
                finish(actor, now, interrupted = phase == VillageMannersPhase.INTERRUPTED)
                continue
            }

            actor.lookControl.setLookAt(visit.villager, 30f, 22f)
            if (visit.villager.isBaby) visit.villager.lookControl.setLookAt(actor, 30f, 22f)
            if (phase == VillageMannersPhase.APPROACH) {
                if (now >= visit.nextWalkAt || actor.navigation.isDone) {
                    actor.navigation.moveTo(visit.villager.x, visit.villager.y, visit.villager.z, 0.55)
                    visit.nextWalkAt = now + 8L
                }
            } else {
                actor.navigation.stop()
            }
        }

        if (now % 10L != 0L) return
        for (owner in server.playerList.players) {
            for (pokemon in Cobblemon.storage.getParty(owner)) {
                val actor = pokemon.entity ?: continue
                if (actor in active || now < (nextAt[actor] ?: 0L) || !canStart(owner, actor)) continue
                val villager = actor.level().getEntitiesOfClass(
                    Villager::class.java,
                    AABB(actor.blockPosition()).inflate(NOTICE_RANGE, 3.0, NOTICE_RANGE),
                ) { it.isAlive && !it.isRemoved && actor.hasLineOfSight(it) }
                    .minWithOrNull(compareBy<Villager> { !it.isBaby }.thenBy { actor.distanceToSqr(it) }) ?: continue
                val distance = actor.distanceToSqr(villager)
                if (!VillageMannersRules.canStart(
                        ready = ready(owner, actor), calm = calmAndIdle(actor), free = Turn.free(actor),
                        visible = true, distanceSquared = distance,
                    ) || !Turn.take(actor, 80, "greet_villager")
                ) continue

                PartnerMind.yieldToOrder(actor)
                active[actor] = Visit(owner.uuid, villager, now, now)
                nextAt[actor] = now + 500L + actor.random.nextInt(401)
            }
        }
    }

    private fun canStart(owner: ServerPlayer, actor: PokemonEntity) =
        ready(owner, actor) && actor.navigation.isDone && calmAndIdle(actor) && Turn.free(actor) &&
            actor.distanceToSqr(owner) <= 16.0 && !AwayPartners.contains(actor.uuid)

    private fun ready(owner: ServerPlayer, actor: PokemonEntity) =
        PartnerOrder.ready(owner, actor) && !Turn.ordered(actor)

    private fun calmAndIdle(actor: PokemonEntity) =
        (PartnerMind.mood(actor) == null || PartnerMind.mood(actor) == PartnerMood.CALM) &&
            PartnerMind.activity(actor) == null

    private fun finish(actor: PokemonEntity, now: Long, interrupted: Boolean) {
        active.remove(actor)
        if (!interrupted && !actor.isRemoved) actor.navigation.stop()
        Turn.done(actor)
        if (interrupted) nextAt[actor] = now + 80L
    }
}

internal enum class VillageMannersPhase { APPROACH, WATCH, DONE, INTERRUPTED }

internal object VillageMannersRules {
    private const val SCENE_TICKS = 60
    private const val SAFE_DISTANCE_SQUARED = 12.25

    @JvmStatic
    fun canStart(ready: Boolean, calm: Boolean, free: Boolean, visible: Boolean, distanceSquared: Double) =
        ready && calm && free && visible && distanceSquared <= 64.0

    @JvmStatic
    fun phase(age: Int, ready: Boolean, ordered: Boolean, visible: Boolean, distanceSquared: Double) = when {
        ordered -> VillageMannersPhase.INTERRUPTED
        !ready || !visible || distanceSquared > 100.0 -> VillageMannersPhase.DONE
        age >= SCENE_TICKS -> VillageMannersPhase.DONE
        distanceSquared > SAFE_DISTANCE_SQUARED -> VillageMannersPhase.APPROACH
        else -> VillageMannersPhase.WATCH
    }
}
