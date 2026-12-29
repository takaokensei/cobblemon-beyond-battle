package dev.companions

import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.api.EnvType
import net.fabricmc.api.Environment
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.particles.ParticleTypes
import org.slf4j.LoggerFactory
import java.util.UUID

/** Small local traces for calm partners. They never change the world or an entity. */
@Environment(EnvType.CLIENT)
internal object PartnerBreath {
    private val nextTraceAt = mutableMapOf<UUID, Long>()
    private var level: ClientLevel? = null

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> reset(null) }
    }

    private fun reset(world: ClientLevel?) {
        level = world
        nextTraceAt.clear()
    }

    private fun tick(mc: Minecraft) {
        if (mc.level !== level) reset(mc.level)
        val world = level ?: return
        val trainer = mc.player ?: return
        if (mc.isPaused) return

        val seen = mutableSetOf<UUID>()
        val now = world.gameTime
        for (actor in world.getEntitiesOfClass(PokemonEntity::class.java, trainer.boundingBox.inflate(16.0))) {
            if (actor.ownerUUID != trainer.uuid || !actor.isAlive || actor.isInvisible || actor.isPassenger || actor.isVehicle) continue
            val kind = TraceBreathPolicy.kind(actor.pokemon.types.map { it.showdownId }.toSet(), world.isNight) ?: continue
            seen += actor.uuid

            val still = actor.deltaMovement.horizontalDistanceSqr() < STILL_SPEED_SQR
            val orderActive = actor.isBusy || actor.isBattling || actor.isEvolving || actor.isSleeping || actor.beamMode != 0
            if (!TraceBreathPolicy.shouldEmit(actor.onGround(), still, orderActive) ||
                actor.getCurrentPoseType() != PoseType.STAND) continue

            val due = nextTraceAt.getOrPut(actor.uuid) {
                now + FIRST_DELAY + Math.floorMod(actor.id, FIRST_SPREAD).toLong()
            }
            if (now < due) continue
            emit(world, actor, kind)
            nextTraceAt[actor.uuid] = now + COOLDOWN + world.random.nextInt(COOLDOWN_SPREAD).toLong()
            if (java.lang.Boolean.getBoolean("companions.trace"))
                log.info("FieldLab breath trace species={} kind={}", actor.pokemon.species.name, kind)
        }
        nextTraceAt.keys.retainAll(seen)
    }

    private fun emit(world: ClientLevel, actor: PokemonEntity, kind: String) {
        val width = actor.bbWidth.toDouble().coerceIn(0.35, 2.0)
        val faceY = actor.eyeY - 0.18
        when (kind) {
            TraceBreathPolicy.FIRE -> {
                val x = actor.x + (-0.12 + world.random.nextDouble() * 0.24) * width
                val z = actor.z + (-0.12 + world.random.nextDouble() * 0.24) * width
                world.addParticle(ParticleTypes.SMALL_FLAME, x, faceY, z, 0.0, 0.012, 0.0)
                world.addParticle(ParticleTypes.SMOKE, x, faceY, z, 0.0, 0.018, 0.0)
            }
            TraceBreathPolicy.COLD -> {
                val x = actor.x + (-0.15 + world.random.nextDouble() * 0.3) * width
                val z = actor.z + (-0.15 + world.random.nextDouble() * 0.3) * width
                world.addParticle(ParticleTypes.CLOUD, x, faceY, z, 0.0, 0.008, 0.0)
                world.addParticle(ParticleTypes.SNOWFLAKE, x, faceY, z, 0.0, 0.022, 0.0)
            }
            TraceBreathPolicy.GHOST -> {
                val side = width * 0.42
                val y = actor.y + actor.bbHeight * 0.58
                for (sign in -1..1 step 2) {
                    world.addParticle(ParticleTypes.ASH, actor.x + side * sign, y, actor.z,
                        sign * 0.008, 0.012, 0.0)
                }
            }
        }
    }

    private const val STILL_SPEED_SQR = 0.0025
    private const val FIRST_DELAY = 24L
    private const val FIRST_SPREAD = 100
    private const val COOLDOWN = 200L
    private const val COOLDOWN_SPREAD = 240
    private val log = LoggerFactory.getLogger("companions/client")
}
