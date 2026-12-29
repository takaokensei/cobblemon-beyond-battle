package dev.companions

import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import kotlin.math.abs

/** A brief, colored pixel pattern at elemental block contact. These are particles, never block changes. */
internal object ImpactMark {
    private val pixels = mapOf(
        "fire" to listOf(-2 to 0, -1 to 1, 0 to 1, 1 to 0, 2 to -1, 0 to -1),
        "ice" to listOf(0 to 0, -1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to 1),
        "electric" to listOf(-2 to -1, -1 to -1, 0 to 0, 1 to 0, 2 to 1, 1 to 2),
    )
    private val colors = mapOf("fire" to 0xFF7625, "ice" to 0x9CEBFF, "electric" to 0xFFE45A)

    fun emit(world: ServerLevel, element: String, point: Vec3, normal: Vec3) {
        val shape = pixels[element.lowercase()] ?: return
        val rgb = colors.getValue(element.lowercase())
        val color = Vector3f(
            (rgb shr 16 and 0xff) / 255f,
            (rgb shr 8 and 0xff) / 255f,
            (rgb and 0xff) / 255f,
        )
        val dust = DustParticleOptions(color, 0.72f)
        val n = if (normal.lengthSqr() > 0.5) normal.normalize() else Vec3(0.0, 1.0, 0.0)
        val across = if (abs(n.y) > 0.5) Vec3(1.0, 0.0, 0.0) else Vec3(0.0, 1.0, 0.0)
        val along = n.cross(across).normalize()
        val center = point.add(n.scale(0.012))
        for ((x, y) in shape) {
            val at = center.add(across.scale(x * 0.035)).add(along.scale(y * 0.035))
            world.sendParticles(dust, at.x, at.y, at.z, 0, 0.0, 0.0, 0.0, 0.0)
        }
    }
}
