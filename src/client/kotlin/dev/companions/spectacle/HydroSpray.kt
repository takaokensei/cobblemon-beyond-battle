package dev.companions.spectacle

import dev.companions.HydroImpact
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.particle.ParticleProvider
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.sin
import kotlin.random.Random

class HydroSpray : ClientModInitializer {
    override fun onInitializeClient() {
        WaterGun.register()
        ParticleFactoryRegistry.getInstance().register(HydroImpact.SPRAY, ParticleProvider<SimpleParticleType> {
                _, level, x, y, z, dx, dy, dz ->
            if (Stage.enabled) Stage.add(Splash(level, Vec3(x, y, z), Vec3(dx, dy, dz)))
            null // The stage draws the whole burst in one batch.
        })
    }
}

/** Three staggered rebounds. A mob gets airborne spray only, never a floating patch. */
internal class Splash(private val level: ClientLevel, val at: Vec3, face: Vec3) {
    private val born = Stage.now
    private val free = face == Vec3.ZERO
    private val normal = if (free) Vec3(0.0, 1.0, 0.0) else face
    private val wall = normal.y == 0.0
    private val axes = Painter.basis(normal)
    private val u = axes.first.scale(1 / 16.0)
    private val v = axes.second.scale(1 / 16.0)
    private val random = Random(at.hashCode())
    private val jets = List(40) { i ->
        val radial = axes.first.scale(cos(i * 2.4)).add(axes.second.scale(sin(i * 2.4)))
        radial.scale(random.nextDouble(0.09, 0.22)).add(normal.scale(random.nextDouble(0.15, 0.34)))
    }

    // Stop the whole strand on the first solid obstacle, including the floor below a wall.
    private val stopped = DoubleArray(jets.size) { 15.0 }

    fun over(now: Double) = now - born >= if (free) 24 else 72

    fun spray(to: Painter, now: Double) {
        val age = now - born
        if (age >= 24) return
        for ((i, velocity) in jets.withIndex()) {
            for (k in 0..2) {
                val t = age - (i % 3) * 4 - k * 0.52
                if (t < 0 || t >= stopped[i]) continue
                val offset = velocity.scale(t).add(0.0, -0.021 * t * t, 0.0)
                if (!free && offset.dot(normal) < 0) continue
                val point = at.add(offset)
                val block = BlockPos.containing(point)
                if (level.getBlockState(block).isCollisionShapeFullBlock(level, block)) {
                    stopped[i] = t
                    continue
                }
                // Start on the broken foam frames. The first two frames form a solid ball at contact.
                val size = (0.29 + k * 0.045) * (1 - t / 15) * (t / 2).coerceAtMost(1.0)
                to.sprite(Sprite.FOAM, point, size, 0.41 + t * 0.039, i, when (k) {
                    0 -> 0xFFFFFF
                    1 -> 0x9CEAFF
                    else -> 0x4896FF
                })
            }
        }
    }

    private class Pixel(val corner: Vec3, val reach: Double, val color: Int)
    private val stain = if (free) emptyMap() else buildStain()

    /** Work in block texture pixels. Downward fingers grow longer as water drains down a wall. */
    private fun buildStain(): Map<BlockPos, List<Pixel>> {
        val depth = at.dot(normal)
        if (abs(depth - round(depth)) > 0.001) return emptyMap()
        fun snap(x: Double) = floor(x * 16) / 16
        val start = Vec3(snap(at.x), snap(at.y), snap(at.z)).add(normal.scale(0.003))
        val seed = random.nextInt()
        val pixels = mutableMapOf<BlockPos, MutableList<Pixel>>()
        for (i in -18..18) {
            val drip = if (wall && random.nextFloat() < 0.29) random.nextDouble(0.2, 0.63) else 0.0
            for (j in -24..18) {
                val y = if (wall) j * (if (j < 0) 1.22 - drip else 1.55) else j * 1.1
                val noise = Cracks.smooth(i * 0.26, j * 0.36, seed)
                val reach = hypot(i.toDouble(), y) / 15 + (noise - 0.5) * 0.44
                if (reach > 1) continue
                val corner = start.add(u.scale(i.toDouble())).add(v.scale(j.toDouble()))
                val behind = BlockPos.containing(corner.add(u.add(v).scale(0.5)).subtract(normal.scale(0.05)))
                val color = when {
                    noise < 0.19 -> 0x9CEAFF
                    reach > 0.89 && !wall -> 0x30AFFF
                    noise > 0.59 -> 0x01345D
                    else -> 0x00589D
                }
                pixels.getOrPut(behind) { mutableListOf() }.add(Pixel(corner, reach, color))
            }
        }
        return pixels
    }

    fun wet(to: Painter, now: Double) {
        val age = now - born
        val fade = ((72 - age) / 32).coerceIn(0.0, 1.0)
        val spread = (age / 12).coerceIn(0.0, 1.0) * (0.55 + 0.45 * fade)
        for ((block, pixels) in stain) {
            if (!level.getBlockState(block).isCollisionShapeFullBlock(level, block)) continue
            val front = block.offset(normal.x.toInt(), normal.y.toInt(), normal.z.toInt())
            if (level.getBlockState(front).isSolidRender(level, front)) continue
            for (pixel in pixels) {
                if (pixel.reach > spread) continue
                val a = pixel.corner
                val foam = age < 16 && spread - pixel.reach < 0.11
                to.quad(a, a.add(u), a.add(u).add(v), a.add(v),
                    if (foam) 0xE2FFFF else pixel.color, (if (foam) 0.9 else 0.62) * fade)
            }
        }
    }
}
