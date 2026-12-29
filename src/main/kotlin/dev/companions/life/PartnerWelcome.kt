package dev.companions.life

import dev.companions.Gesture
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.PartnerMind
import dev.companions.PartnerOrder
import dev.companions.AwayPartners
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import java.util.UUID

/** One welcome on the first join or after a long absence; a quick reconnect stays quiet. */
internal object PartnerWelcome {
    private const val SCAN_PERIOD = 10L
    private const val PENDING_TICKS = 20L * 30
    private const val APPROACH_LIMIT = 24.0
    private const val ARRIVAL_DISTANCE = 3.2
    private const val MAX_TICKS = 20 * 12

    private val gate = WelcomeGate()
    private val runs = mutableMapOf<PokemonEntity, WelcomeRun>()
    private var registered = false

    fun register() {
        if (registered) return
        registered = true
        ServerPlayConnectionEvents.JOIN.register { handler, _, server ->
            // Every GameTest makes a new trainer, and each partner would run to greet it.
            if (System.getProperty("fabric-api.gametest") == null) gate.joined(handler.player.uuid, server.overworld().gameTime, PENDING_TICKS)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, server ->
            val player = handler.player
            gate.left(player.uuid, server.overworld().gameTime)
            runs.filterValues { it.owner.uuid == player.uuid }.keys.toList().forEach(::cancel)
        }
        ServerTickEvents.START_SERVER_TICK.register { server -> tick(server) }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) cancel(entity)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            runs.keys.toList().forEach(::cancel)
            gate.clear()
        }
    }

    /** Called by the join event and directly by GameTests. */
    fun joined(player: ServerPlayer) {
        gate.joined(player.uuid, player.serverLevel().gameTime, PENDING_TICKS)
    }

    fun active(actor: PokemonEntity) = actor in runs

    private fun tick(server: MinecraftServer) {
        for (player in server.playerList.players) {
            val now = player.serverLevel().gameTime
            if ((now + player.id) % SCAN_PERIOD != 0L || !gate.pending(player.uuid, now)) continue
            for (mon in Cobblemon.storage.getParty(player)) {
                val actor = mon.entity ?: continue
                if (actor in runs || actor.distanceToSqr(player) > APPROACH_LIMIT * APPROACH_LIMIT ||
                    !PartnerOrder.ready(player, actor) || !dev.companions.Turn.free(actor) || AwayPartners.contains(actor.uuid)
                ) continue
                if (!gate.claim(player.uuid, now)) break
                PartnerMind.yieldToOrder(actor)
                dev.companions.Turn.hold(actor, MAX_TICKS)
                runs[actor] = WelcomeRun(player, actor)
                break
            }
        }
        for ((actor, run) in runs.toMap()) {
            if (!run.tick()) cancel(actor)
        }
    }

    private fun cancel(actor: PokemonEntity) {
        runs.remove(actor)?.let {
            it.stop()
            dev.companions.Turn.done(actor)
            dev.companions.Turn.hold(actor, 32) // The little dance.
        }
    }

    private class WelcomeRun(val owner: ServerPlayer, private val actor: PokemonEntity) {
        private var walk: WalkTarget? = null
        private var ticks = 0

        fun tick(): Boolean {
            if (!PartnerOrder.ready(owner, actor) || AwayPartners.contains(actor.uuid) ||
                actor.distanceToSqr(owner) > APPROACH_LIMIT * APPROACH_LIMIT || ticks++ > MAX_TICKS
            ) return false
            PartnerMind.yieldToOrder(actor)
            val current = walk
            if (current != null && !actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, current)) return false
            actor.lookControl.setLookAt(owner, 30f, 22f)

            if (actor.distanceToSqr(owner) <= ARRIVAL_DISTANCE * ARRIVAL_DISTANCE) {
                stop()
                if (actor.onGround()) actor.jumpControl.jump()
                if (!actor.isSilent) {
                    dev.companions.Viewers.playGesture(actor, linkedSetOf(Gesture.HAPPY, "cry"), owner)
                }
                return false
            }

            // A partner that has just come out may still be falling, and finds no path until it lands.
            if (ticks % 8 == 1) {
                val target = owner.position()
                if (!actor.navigation.moveTo(target.x, target.y, target.z, 1.05)) return walk == null && ticks < 40
                walk = WalkTarget(target, 1.05f, 0).also {
                    actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, it, 12L)
                }
            }
            return true
        }

        fun stop() {
            val current = walk ?: return
            if (!actor.isRemoved && actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, current)) {
                actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
                actor.navigation.stop()
            }
            walk = null
        }
    }
}

/** Tracks joins without world or player references, and bounds a late-loading party to half a minute. */
internal class WelcomeGate {
    private val leftAt = mutableMapOf<UUID, Long>()
    private val pendingUntil = mutableMapOf<UUID, Long>()

    fun joined(player: UUID, now: Long, pendingTicks: Long = 20L * 30) {
        val away = leftAt.remove(player)?.let { now - it }
        if (away == null || away >= LONG_ABSENCE_TICKS) pendingUntil[player] = now + pendingTicks
        else pendingUntil.remove(player)
    }

    fun left(player: UUID, now: Long) {
        leftAt[player] = now
        pendingUntil.remove(player)
    }

    fun pending(player: UUID, now: Long): Boolean {
        val until = pendingUntil[player] ?: return false
        if (now > until) {
            pendingUntil.remove(player)
            return false
        }
        return true
    }

    fun claim(player: UUID, now: Long): Boolean = pending(player, now) && pendingUntil.remove(player) != null

    fun clear() {
        leftAt.clear()
        pendingUntil.clear()
    }

    private companion object {
        const val LONG_ABSENCE_TICKS = 20L * 60 * 5
    }
}
