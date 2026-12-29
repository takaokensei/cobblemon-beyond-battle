package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.Gesture
import dev.companions.PartnerOrder
import dev.companions.Turn
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID

/** Pure, Minecraft-free rules for when a close flyer or Psychic partner slows a deadly fall. */
object CatchFallPolicy {
    const val MIN_FALL_DISTANCE = 5.0f
    const val MIN_DOWNWARD_SPEED = -0.35
    const val MAX_RESCUE_DISTANCE = 14.0
    const val COOLDOWN_TICKS = 1200L // 60 s
    const val RESCUE_DURATION_TICKS = 36
    const val SLOW_FALL_VY = -0.18

    fun isRescuer(canFly: Boolean, types: Collection<String>): Boolean =
        canFly || types.any { it.equals("psychic", ignoreCase = true) }

    fun isDeadlyFall(
        fallDistance: Float,
        vy: Double,
        onGround: Boolean,
        inWater: Boolean,
        isFallFlying: Boolean,
        isCreativeOrSpectator: Boolean,
    ): Boolean = !onGround &&
        !inWater &&
        !isFallFlying &&
        !isCreativeOrSpectator &&
        fallDistance >= MIN_FALL_DISTANCE &&
        vy <= MIN_DOWNWARD_SPEED

    fun canRescue(cooldownReady: Boolean, distance: Double, isRescuer: Boolean): Boolean =
        cooldownReady && isRescuer && distance <= MAX_RESCUE_DISTANCE
}

/**
 * When a trainer takes a dangerous fall, a close flying or Psychic partner dives in to slow it.
 * Never mutates blocks or items; restores partner gravity on finish, cancel, recall, or disconnect.
 */
internal object CatchFall {
    private data class Rescue(
        val owner: ServerPlayer,
        val actor: PokemonEntity,
        val psychic: Boolean,
        val savedNoGravity: Boolean,
        val startedAt: Long,
    )

    private val active = mutableMapOf<UUID, Rescue>()
    private val nextReady = mutableMapOf<UUID, Long>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            finish(handler.player.uuid)
            nextReady.remove(handler.player.uuid)
        }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) {
                val entry = active.entries.firstOrNull { it.value.actor === entity } ?: return@register
                finish(entry.key)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            active.keys.toList().forEach(::finish)
            nextReady.clear()
        }
    }

    fun isRescuing(player: ServerPlayer): Boolean = player.uuid in active

    fun coolingDown(player: ServerPlayer, now: Long): Boolean = now < (nextReady[player.uuid] ?: 0L)

    fun clearForTest(player: ServerPlayer) {
        finish(player.uuid)
        nextReady.remove(player.uuid)
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for (player in server.playerList.players) {
            val current = active[player.uuid]
            if (current != null) {
                step(current, now)
                continue
            }
            if (CatchFallPolicy.isDeadlyFall(
                    fallDistance = player.fallDistance,
                    vy = player.deltaMovement.y,
                    onGround = player.onGround(),
                    inWater = player.isInWater,
                    isFallFlying = player.isFallFlying,
                    isCreativeOrSpectator = player.isCreative || player.isSpectator,
                )
            ) {
                tryRescue(player, now)
            }
        }
    }

    fun tryRescue(player: ServerPlayer, now: Long): Boolean {
        if (player.uuid in active || coolingDown(player, now)) return false
        if (!player.isAlive || player.isSpectator) return false
        val candidate = Cobblemon.storage.getParty(player)
            .mapNotNull { it.entity }
            .filter { actor ->
                val types = actor.pokemon.types.map { it.showdownId }
                PartnerOrder.ready(player, actor) &&
                    CatchFallPolicy.canRescue(
                        cooldownReady = true,
                        distance = actor.distanceTo(player).toDouble(),
                        isRescuer = CatchFallPolicy.isRescuer(actor.canFly(), types),
                    )
            }
            .minByOrNull { it.distanceToSqr(player) } ?: return false

        val isPsychic = !candidate.canFly() && candidate.pokemon.types.any { it.showdownId == "psychic" }
        val rescue = Rescue(
            owner = player,
            actor = candidate,
            psychic = isPsychic,
            savedNoGravity = candidate.isNoGravity,
            startedAt = now,
        )
        active[player.uuid] = rescue
        nextReady[player.uuid] = now + CatchFallPolicy.COOLDOWN_TICKS

        candidate.isNoGravity = true
        candidate.fallDistance = 0f
        if (Turn.answer(candidate, CatchFallPolicy.RESCUE_DURATION_TICKS)) {
            val clip = if (isPsychic) Gesture.CURIOUS else Gesture.SHAKE
            dev.companions.Viewers.playGesture(candidate, linkedSetOf(clip), player)
        }
        val level = player.serverLevel()
        if (isPsychic) {
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.3f)
        } else {
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.65f, 0.9f)
        }
        step(rescue, now)
        return true
    }

    private fun step(rescue: Rescue, now: Long) {
        val player = rescue.owner
        val actor = rescue.actor
        val age = (now - rescue.startedAt).toInt()
        if (age > CatchFallPolicy.RESCUE_DURATION_TICKS ||
            !player.isAlive || player.isRemoved || player.onGround() || player.isInWater ||
            player.isFallFlying || player.level() !== actor.level() ||
            actor.isRemoved || !actor.isAlive
        ) {
            finish(player.uuid)
            return
        }

        // Slow the trainer's fall and sync the velocity immediately to the client.
        val vel = player.deltaMovement
        if (vel.y < CatchFallPolicy.SLOW_FALL_VY) {
            player.deltaMovement = Vec3(vel.x, CatchFallPolicy.SLOW_FALL_VY, vel.z)
            player.hurtMarked = true
        }
        player.fallDistance = 0f

        // Dive the rescuing partner visibly beneath/beside the trainer.
        val goal = player.position().add(0.0, if (rescue.psychic) 0.4 else -0.6, 0.0)
        val delta = goal.subtract(actor.position())
        val dist = delta.length()
        if (dist > 0.6) {
            val speed = (dist * 0.35).coerceIn(0.28, 0.95)
            actor.deltaMovement = delta.normalize().scale(speed)
        } else {
            actor.deltaMovement = Vec3(0.0, CatchFallPolicy.SLOW_FALL_VY, 0.0)
        }
        actor.fallDistance = 0f
        actor.lookControl.setLookAt(player.x, player.y, player.z, 40f, 30f)

        val level = player.serverLevel()
        if (age % 3 == 0) {
            if (rescue.psychic) {
                level.sendParticles(ParticleTypes.PORTAL, player.x, player.y + 0.1, player.z, 6, 0.35, 0.15, 0.35, 0.08)
                level.sendParticles(ParticleTypes.ENCHANT, actor.x, actor.y + 0.6, actor.z, 4, 0.25, 0.2, 0.25, 0.1)
            } else {
                level.sendParticles(ParticleTypes.CLOUD, player.x, player.y - 0.1, player.z, 5, 0.45, 0.08, 0.45, 0.02)
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, actor.x, actor.y + 0.4, actor.z, 1, 0.1, 0.05, 0.1, 0.0)
            }
        }
    }

    private fun finish(playerId: UUID) {
        val rescue = active.remove(playerId) ?: return
        val actor = rescue.actor
        if (!actor.isRemoved) {
            actor.isNoGravity = rescue.savedNoGravity
        }
        Turn.done(actor)
    }
}
