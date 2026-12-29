package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import java.util.WeakHashMap

internal object LifeJumpersPolicy {
    fun isJumper(type: EntityType<*>) = type == EntityType.FROG || type == EntityType.RABBIT || type == EntityType.SLIME
    fun isHopping(verticalSpeed: Double) = verticalSpeed > 0.08

    fun shouldMirror(nearbyJumper: Boolean, partnerReady: Boolean, mindFree: Boolean, turnFree: Boolean, cooldownReady: Boolean) =
        nearbyJumper && partnerReady && mindFree && turnFree && cooldownReady

    fun nextAt(now: Int, variation: Int) = now + 400 + variation.coerceIn(0, 500)
}

/** A companion answers nearby frogs, rabbits and slimes with the shared two-hop gesture. */
internal object LifeJumpers {
    private const val PLAYER_SCAN_TICKS = 4L
    private const val RADIUS = 7.0
    private const val TURN_TICKS = 40
    private val nextReaction = WeakHashMap<PokemonEntity, Int>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) nextReaction.remove(entity)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register { nextReaction.clear() }
    }

    fun coolingDown(actor: PokemonEntity) = actor.tickCount < (nextReaction[actor] ?: 0)

    private fun tick(server: MinecraftServer) {
        for (trainer in server.playerList.players) {
            if ((server.overworld().gameTime + trainer.id) % PLAYER_SCAN_TICKS != 0L) continue
            val level = trainer.serverLevel()
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                if (actor.level() !== level || PartnerMind.activity(actor) != null || AwayPartners.contains(actor.uuid)) continue
                val jumper = level.getEntitiesOfClass(Mob::class.java, actor.boundingBox.inflate(RADIUS)) {
                    LifeJumpersPolicy.isJumper(it.type) && LifeJumpersPolicy.isHopping(it.deltaMovement.y) &&
                        it.isAlive && !it.isInvisible && actor.hasLineOfSight(it)
                }.minByOrNull { it.distanceToSqr(actor) } ?: continue
                val ready = PartnerOrder.ready(trainer, actor)
                val turnFree = Turn.free(actor)
                val cooldownReady = actor.tickCount >= (nextReaction[actor] ?: 0)
                if (!LifeJumpersPolicy.shouldMirror(true, ready, true, turnFree, cooldownReady) ||
                    !Turn.take(actor, TURN_TICKS, "bounce")
                ) continue

                nextReaction[actor] = LifeJumpersPolicy.nextAt(actor.tickCount, actor.random.nextInt(501))
                PartnerMind.yieldToOrder(actor)
                actor.lookControl.setLookAt(jumper, 35f, 25f)
                PlayPosableAnimationPacket(actor.id, setOf(Gesture.HAPPY), emptyList())
                    .sendToPlayers(PlayerLookup.tracking(actor))
            }
        }
    }
}
