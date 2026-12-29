package dev.companions

import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.particles.ParticleTypes
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

/** Small local flourishes while a trainer's partner is already swimming. */
internal object PartnerSwimGestures {
    private val nextGesture = mutableMapOf<UUID, Int>()
    private var level: ClientLevel? = null

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            level = null
            nextGesture.clear()
        }
    }

    private fun tick(mc: Minecraft) {
        if (mc.level !== level) {
            level = mc.level
            nextGesture.clear()
        }
        val world = level ?: return
        val trainer = mc.player ?: return
        if (mc.isPaused) return
        val swimming = mutableSetOf<UUID>()
        for (actor in world.getEntitiesOfClass(PokemonEntity::class.java, trainer.boundingBox.inflate(16.0))) {
            if (actor.ownerUUID != trainer.uuid || !actor.isAlive || actor.isInvisible || actor.isBattling ||
                actor.beamMode != 0 || actor.isPassenger || actor.isVehicle || actor.getCurrentPoseType() != PoseType.SWIM) continue
            swimming += actor.uuid
            val due = nextGesture[actor.uuid] ?: actor.tickCount + 18 + world.random.nextInt(32)
            if (actor.tickCount < due) {
                nextGesture[actor.uuid] = due
                continue
            }
            nextGesture[actor.uuid] = actor.tickCount + 50 + world.random.nextInt(61)
            if (actor.pokemon.types.any { it.showdownId == "water" }) waterGesture(world, actor)
            else paddleGesture(world, actor)
        }
        nextGesture.keys.retainAll(swimming)
    }

    private fun waterGesture(world: ClientLevel, actor: PokemonEntity) {
        // A loose bubble ring reads as a small turn, followed by bubbles rising from a dip.
        val phase = world.random.nextDouble() * Math.PI * 2.0
        val radius = (actor.bbWidth * 0.42).coerceIn(0.18, 0.72)
        repeat(8) { index ->
            val angle = phase + index * Math.PI / 4.0
            world.addParticle(ParticleTypes.BUBBLE,
                actor.x + cos(angle) * radius, actor.y + actor.bbHeight * 0.43, actor.z + sin(angle) * radius,
                -cos(angle) * 0.012, 0.035, -sin(angle) * 0.012)
        }
        repeat(3) {
            world.addParticle(ParticleTypes.BUBBLE, actor.x, actor.y + actor.bbHeight * 0.32, actor.z,
                world.random.nextGaussian() * 0.025, 0.065, world.random.nextGaussian() * 0.025)
        }
    }

    private fun paddleGesture(world: ClientLevel, actor: PokemonEntity) {
        // Keep the gesture small for partners that are not adapted to swimming.
        repeat(3) {
            val side = if (it % 2 == 0) -1.0 else 1.0
            world.addParticle(ParticleTypes.SPLASH,
                actor.x + side * actor.bbWidth * 0.32,
                actor.y + actor.bbHeight * 0.72,
                actor.z,
                side * 0.025, 0.025, world.random.nextGaussian() * 0.018)
        }
    }
}
