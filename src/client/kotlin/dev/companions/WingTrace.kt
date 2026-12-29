package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.level.block.SoundType
import kotlin.math.cos
import kotlin.math.sin

/** Small ground-material puffs beneath a flyer passing close to the ground. */
internal object WingTrace {
    private val swept = setOf(SoundType.GRASS, SoundType.SNOW, SoundType.SAND)

    fun tick(world: ClientLevel, actor: PokemonEntity) {
        if (!actor.canFly() || actor.onGround() || (world.gameTime + actor.id) % 5L != 0L) return

        val pos = BlockPos.containing(actor.x, actor.y - 0.08, actor.z)
        val floor = world.getBlockState(pos)
        if (floor.soundType !in swept) return
        val support = floor.getCollisionShape(world, pos)
        if (support.isEmpty) return
        val clearance = actor.y - (pos.y + support.bounds().maxY)
        if (clearance !in 0.12..1.05) return

        val particles = BlockParticleOption(ParticleTypes.BLOCK, floor)
        repeat(3) {
            val angle = world.random.nextDouble() * Math.PI * 2.0
            val speed = 0.045 + world.random.nextDouble() * 0.035
            world.addParticle(
                particles,
                actor.x + cos(angle) * 0.16,
                pos.y + support.bounds().maxY + 0.025,
                actor.z + sin(angle) * 0.16,
                cos(angle) * speed,
                0.035 + world.random.nextDouble() * 0.035,
                sin(angle) * speed,
            )
        }
    }
}
