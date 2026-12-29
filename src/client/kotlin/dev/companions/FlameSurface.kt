package dev.companions

import com.cobblemon.mod.common.client.particle.BedrockParticleOptionsRepository
import com.cobblemon.mod.common.client.particle.ParticleStorm
import net.minecraft.client.Minecraft
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import org.slf4j.LoggerFactory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Called once by the target sound, after the jet has reached the contact point. */
internal fun flameSurface(client: Minecraft, origin: Vec3, end: Vec3): ImpactSurface? {
    val level = client.level ?: return null
    val player = client.player ?: return null
    // Probe just across the endpoint. Never follow a shot through an entity to a wall behind it.
    val step = end.subtract(origin).normalize().scale(0.015)
    val hit = clipBlock(player, end.subtract(step), end.add(step))
    if (hit.type != HitResult.Type.BLOCK || hit.location.distanceToSqr(end) > 1.0e-6) return null
    val state = level.getBlockState(hit.blockPos)
    val surface = when (state.block) {
        Blocks.ICE, Blocks.FROSTED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE -> ImpactSurface.SNOW
        else -> ImpactSurface.of(state.soundType)
    }
    val normal = Vec3.atLowerCornerOf(hit.direction.normal)
    val center = end.add(normal.scale(0.19))
    surface.burst?.let { id ->
        val effect = BedrockParticleOptionsRepository.getEffect(ResourceLocation.fromNamespaceAndPath("cobblemon", id))
        if (effect != null) {
            try {
                ParticleStorm.createAtPosition(level, effect, center).spawn()
            } catch (e: Exception) {
                LoggerFactory.getLogger("companions/client").warn("Could not spawn {}. Using block particles.", id, e)
            }
        }
    }

    // Spread across the face, including floors and ceilings, then lift the hot fragments.
    val side = if (normal.y != 0.0) Vec3(1.0, 0.0, 0.0) else Vec3(-normal.z, 0.0, normal.x)
    val up = side.cross(normal)
    val fleck = when (surface) {
        ImpactSurface.METAL, ImpactSurface.GLASS -> ParticleTypes.ELECTRIC_SPARK
        ImpactSurface.WOOD, ImpactSurface.LEAVES -> ParticleTypes.SMALL_FLAME
        ImpactSurface.SNOW -> ParticleTypes.WHITE_SMOKE
        else -> ParticleTypes.CRIT
    }
    val chips = BlockParticleOption(ParticleTypes.BLOCK, state)
    val angle = level.random.nextDouble() * 2 * PI
    repeat(24) { i ->
        val a = angle + i * PI / 12 + 0.09 * sin(i * 7.0)
        val radial = side.scale(cos(a)).add(up.scale(sin(a)))
        val p = center.add(radial.scale(0.19))
        val v = radial.scale(0.10 + 0.11 * (i % 5) / 4).add(normal.scale(0.07 + 0.035 * (i % 4)))
        if (surface == ImpactSurface.SNOW) {
            level.addParticle(fleck, p.x, p.y, p.z, v.x * 0.4, 0.08 + v.y * 0.3, v.z * 0.4)
        } else {
            level.addParticle(if (i % 3 == 0) chips else fleck, p.x, p.y, p.z, v.x, v.y + 0.09, v.z)
        }
    }
    return surface
}
