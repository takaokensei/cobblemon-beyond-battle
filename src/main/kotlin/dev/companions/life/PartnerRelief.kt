package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.AwayPartners
import dev.companions.Gesture
import dev.companions.PartnerMind
import dev.companions.PartnerOrder
import dev.companions.Turn
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.stats.Stats
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.item.Items
import java.util.UUID

internal object TotemReliefPolicy {
    fun activated(previousUses: Int?, currentUses: Int) = previousUses != null && currentUses > previousUses
}

/** After a totem saves its trainer, one nearby owned partner approaches and comforts them. */
internal object PartnerRelief {
    private const val SCAN_RANGE = 20.0
    private const val ARRIVAL_DISTANCE = 1.8
    private const val PENDING_TICKS = 100L
    private const val MAX_RUN_TICKS = 20 * 12
    private const val PATH_REFRESH_TICKS = 8
    private const val SPEED = 1.08
    private const val HELD_TICKS = 20

    private data class ComfortRun(
        val owner: ServerPlayer,
        val actor: PokemonEntity,
        var ticks: Int = 0,
        var walk: WalkTarget? = null,
    )

    private val totemUses = mutableMapOf<UUID, Int>()
    private val pending = mutableMapOf<UUID, Long>()
    private val runs = mutableMapOf<PokemonEntity, ComfortRun>()

    fun register() {
        ServerPlayConnectionEvents.JOIN.register { handler, _, _ ->
            totemUses[handler.player.uuid] = totemCount(handler.player)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, server ->
            val owner = handler.player
            totemUses.remove(owner.uuid)
            pending.remove(owner.uuid)
            runs.values.filter { it.owner.uuid == owner.uuid }.toList().forEach { cancel(it) }
        }
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) runs[entity]?.let(::cancel)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            runs.values.toList().forEach(::cancel)
            runs.clear()
            pending.clear()
            totemUses.clear()
        }
    }

    /** A confirmed stat increase means the totem actually prevented the save. */
    fun saved(owner: ServerPlayer) {
        pending[owner.uuid] = owner.serverLevel().gameTime + PENDING_TICKS
    }

    fun active(actor: PokemonEntity) = runs.containsKey(actor)

    private fun totemCount(player: ServerPlayer) =
        player.stats.getValue(Stats.ITEM_USED.get(Items.TOTEM_OF_UNDYING))

    private fun tick(server: MinecraftServer) {
        for (owner in server.playerList.players) {
            val count = totemCount(owner)
            val previous = totemUses.put(owner.uuid, count)
            if (TotemReliefPolicy.activated(previous, count)) saved(owner)
        }

        val nowByOwner = server.playerList.players.associateBy { it.uuid }
        for ((id, until) in pending.toMap()) {
            val owner = nowByOwner[id] ?: continue
            val now = owner.serverLevel().gameTime
            if (now > until || !owner.isAlive || owner.isSpectator) {
                pending.remove(id)
                continue
            }
            val actor = Cobblemon.storage.getParty(owner).mapNotNull { it.entity }
                .filter { it.distanceToSqr(owner) <= SCAN_RANGE * SCAN_RANGE }
                .sortedBy { it.distanceToSqr(owner) }
                .firstOrNull { canStart(owner, it) } ?: continue
            if (!Turn.answer(actor, MAX_RUN_TICKS)) continue
            PartnerMind.yieldToOrder(actor)
            val run = ComfortRun(owner, actor)
            runs[actor] = run
            pending.remove(id)
            path(run)
        }

        for (run in runs.values.toList()) {
            if (!PartnerOrder.ready(run.owner, run.actor) || Turn.ordered(run.actor) ||
                AwayPartners.contains(run.actor.uuid) || run.ticks++ >= MAX_RUN_TICKS
            ) {
                cancel(run)
                continue
            }
            PartnerMind.yieldToOrder(run.actor)
            Turn.hold(run.actor, HELD_TICKS)
            run.actor.lookControl.setLookAt(run.owner, 30f, 22f)
            if (run.actor.distanceToSqr(run.owner) <= ARRIVAL_DISTANCE * ARRIVAL_DISTANCE) {
                comfort(run)
                continue
            }
            if (run.ticks % PATH_REFRESH_TICKS == 1) path(run)
        }
    }

    private fun canStart(owner: ServerPlayer, actor: PokemonEntity) =
        actor.level() === owner.level() && PartnerOrder.ready(owner, actor) &&
            !AwayPartners.contains(actor.uuid) && PartnerMind.activity(actor) == null && Turn.free(actor)

    private fun path(run: ComfortRun) {
        val actor = run.actor
        val current = run.walk
        // The partner's own AI drops a finished walk. Only a new destination from elsewhere ends the run.
        if (current != null && actor.brain.hasMemoryValue(MemoryModuleType.WALK_TARGET) &&
            !actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, current)) {
            cancel(run)
            return
        }
        val target = run.owner.position()
        val walk = WalkTarget(target, SPEED.toFloat(), 0)
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, walk, 12L)
        if (!actor.navigation.moveTo(target.x, target.y, target.z, SPEED) && current != null) {
            actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
            run.walk = null
            return
        }
        run.walk = walk
    }

    private fun comfort(run: ComfortRun) {
        runs.remove(run.actor)
        stop(run)
        Turn.done(run.actor)
        Turn.hold(run.actor, 36)
        val owner = run.owner
        val actor = run.actor
        if (!actor.isSilent) {
            val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(owner) }
            PlayPosableAnimationPacket(actor.id, setOf(Gesture.HAPPY), emptyList()).sendToPlayers(viewers)
        }
        owner.serverLevel().sendParticles(owner, ParticleTypes.HEART, false,
            actor.x, actor.eyeY - 0.1, actor.z, 3, 0.18, 0.12, 0.18, 0.0)
    }

    private fun cancel(run: ComfortRun) {
        if (runs.remove(run.actor) != null) {
            stop(run)
            Turn.done(run.actor)
        }
    }

    private fun stop(run: ComfortRun) {
        val actor = run.actor
        val walk = run.walk ?: return
        if (!actor.isRemoved && actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, walk)) {
            actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
            actor.navigation.stop()
        }
        run.walk = null
    }
}
