package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.AwayPartners
import dev.companions.Gesture
import dev.companions.PartnerMind
import dev.companions.PartnerMood
import dev.companions.PartnerOrder
import dev.companions.PartnerPresence
import dev.companions.Turn
import dev.companions.serverLevel
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.projectile.FishingHook
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal object FishingWatchPolicy {
    fun canStart(ready: Boolean, calm: Boolean, nearby: Boolean, free: Boolean) = ready && calm && nearby && free

    fun bit(previousY: Double, currentY: Double) = previousY - currentY >= 0.14 && currentY <= -0.14
}

/** A calm partner follows its trainer's bobber and hops when a fish tugs it under. */
internal object FishingWatch {
    private const val RANGE_SQUARED = 100.0
    private val watches = WeakHashMap<PokemonEntity, Watch>()
    private val biteReactions = WeakHashMap<PokemonEntity, Int>()

    private class Watch(
        val trainer: ServerPlayer,
        val hook: FishingHook,
        val presence: PartnerPresence,
        var lastYVelocity: Double,
    )

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) finish(entity)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            watches.filterValues { it.trainer.uuid == handler.player.uuid }.keys.toList().forEach(::finish)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            watches.keys.toList().forEach(::finish)
            watches.clear()
            biteReactions.clear()
        }
    }

    fun isWatching(actor: PokemonEntity) = actor in watches
    fun reactions(actor: PokemonEntity) = biteReactions[actor] ?: 0

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for (trainer in server.playerList.players) {
            val hooks = trainer.serverLevel().getEntitiesOfClass(
                FishingHook::class.java, trainer.boundingBox.inflate(24.0),
            ) { it.owner === trainer && it.isAlive && !it.isRemoved }
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                val active = watches[actor]
                if (active != null) {
                    advance(actor, active)
                    continue
                }
                if ((now + trainer.id + actor.id) % 5L != 0L) continue
                val hook = hooks.asSequence()
                    .filter { it.level() === actor.level() && actor.distanceToSqr(it) <= RANGE_SQUARED }
                    .minByOrNull { actor.distanceToSqr(it) } ?: continue
                val calm = PartnerMind.activity(actor) == null &&
                    PartnerMind.mood(actor).let { it == null || it == PartnerMood.CALM }
                if (!FishingWatchPolicy.canStart(
                        ready = PartnerOrder.ready(trainer, actor),
                        calm = calm,
                        nearby = actor.distanceToSqr(trainer) <= RANGE_SQUARED,
                        free = !Turn.ordered(actor) && !AwayPartners.contains(actor.uuid),
                    ) || !Turn.take(actor, 2, "watch_fishing")
                ) continue

                PartnerMind.yieldToOrder(actor)
                val watch = Watch(trainer, hook, PartnerPresence(trainer, actor), hook.deltaMovement.y)
                watches[actor] = watch
                watch(watch)
                PlayPosableAnimationPacket(actor.id, setOf(Gesture.CURIOUS), emptyList())
                    .sendToPlayers(viewers(actor, trainer))
            }
        }
    }

    private fun advance(actor: PokemonEntity, watch: Watch) {
        if (!PartnerOrder.ready(watch.trainer, actor) || Turn.ordered(actor) ||
            AwayPartners.contains(actor.uuid) || watch.hook.isRemoved || watch.hook.owner !== watch.trainer ||
            watch.hook.level() !== actor.level()
        ) {
            finish(actor)
            return
        }
        Turn.hold(actor, 2)
        val y = watch.hook.deltaMovement.y
        if (FishingWatchPolicy.bit(watch.lastYVelocity, y)) {
            bite(actor, watch)
        }
        watch.lastYVelocity = y
        watch(watch)
    }

    private fun watch(watch: Watch) {
        watch.presence.lookAt(watch.hook.position().add(0.0, 0.15, 0.0))
    }

    private fun bite(actor: PokemonEntity, watch: Watch) {
        val viewers = viewers(actor, watch.trainer)
        PlayPosableAnimationPacket(actor.id, setOf(Gesture.HAPPY), emptyList()).sendToPlayers(viewers)
        if (actor.onGround()) actor.jumpControl.jump()
        actor.serverLevel().sendParticles(
            watch.trainer, ParticleTypes.SPLASH, false, actor.x, actor.boundingBox.maxY,
            actor.z, 4, 0.18, 0.08, 0.18, 0.02,
        )
        biteReactions[actor] = (biteReactions[actor] ?: 0) + 1
    }

    private fun viewers(actor: PokemonEntity, trainer: ServerPlayer) =
        PlayerLookup.tracking(actor).toMutableSet().apply { add(trainer) }

    private fun finish(actor: PokemonEntity) {
        watches.remove(actor)?.presence?.release()
    }
}
