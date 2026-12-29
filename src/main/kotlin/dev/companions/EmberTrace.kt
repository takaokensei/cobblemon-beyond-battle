package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.Cobblemon
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

/** Small, owner-visible embers when a Fire partner makes a sudden movement. */
internal object EmberTrace {
    private data class Motion(var grounded: Boolean, var horizontal: Vec3, var nextAt: Long = 0)

    private val motion = WeakHashMap<PokemonEntity, Motion>()

    fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for (trainer in server.playerList.players) {
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                if (!actor.isAlive || actor.isRemoved || actor.level() !== trainer.level() ||
                    actor.distanceToSqr(trainer) > 32.0 * 32.0 ||
                    actor.pokemon.types.none { it.showdownId == "fire" }) continue

                val velocity = actor.deltaMovement
                val horizontal = Vec3(velocity.x, 0.0, velocity.z)
                val previous = motion[actor]
                val state = previous ?: Motion(actor.onGround(), horizontal).also { motion[actor] = it }
                if (previous != null && shouldEmit(previous.grounded, actor.onGround(), velocity.y,
                        previous.horizontal, horizontal) && now >= state.nextAt) {
                    state.nextAt = now + COOLDOWN_TICKS
                    val level = trainer.serverLevel()
                    val spread = actor.bbWidth.toDouble().coerceIn(0.18, 0.65)
                    level.sendParticles(ParticleTypes.SMALL_FLAME,
                        actor.x, actor.boundingBox.minY + 0.08, actor.z,
                        3, spread, 0.08, spread, 0.015)
                }
                state.grounded = actor.onGround()
                state.horizontal = horizontal
            }
        }
    }

    internal fun shouldEmit(
        wasGrounded: Boolean,
        grounded: Boolean,
        verticalSpeed: Double,
        previousHorizontal: Vec3,
        horizontal: Vec3,
    ) = wasGrounded && !grounded && verticalSpeed > MIN_JUMP_SPEED ||
        grounded && previousHorizontal.subtract(horizontal).lengthSqr() > MIN_SHAKE_CHANGE_SQUARED

    private const val COOLDOWN_TICKS = 60L
    private const val MIN_JUMP_SPEED = 0.18
    private const val MIN_SHAKE_CHANGE_SQUARED = 0.09
}
