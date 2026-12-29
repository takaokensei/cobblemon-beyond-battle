package dev.companions.spectacle

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * What a move leaves where it lands: a burst of flames, flying embers and a glowing burn with small flames that die down.
 * No block changes, and it outlives the move that made it. [born] and every `now` are client ticks with the partial tick.
 */
internal class Blast(private val level: ClientLevel, val at: Vec3, private val normal: Vec3, private val born: Double, private val colors: Palette) {
    private class Bit(val speed: Vec3, val life: Double, val size: Double, val turn: Int)
    private class Pixel(val block: BlockPos, val corner: Vec3, val dark: Double, val heat: Double)

    private val random = Random(at.hashCode())
    private val across = Painter.basis(normal)
    private val puffs = List(44) { Bit(throwOut(0.05, 0.34, 0.02, 0.26), random.nextDouble(8.0, 17.0), random.nextDouble(0.24, 0.46), random.nextInt(4)) }
    private val embers = List(30) { Bit(throwOut(0.04, 0.22, 0.08, 0.30), random.nextDouble(14.0, 30.0), random.nextDouble(0.07, 0.12), random.nextInt(4)) }
    private val burn = scorch()
    private val flames = burn.filter { it.dark > 0.4 }.shuffled(random).take(9)
    private var open = emptySet<BlockPos>()
    private var checked = -100.0

    private fun throwOut(least: Double, most: Double, low: Double, high: Double) =
        normal.scale(random.nextDouble(low, high)).add(flat(random.nextDouble(2 * PI), random.nextDouble(least, most))).add(0.0, 0.05, 0.0)

    private fun flat(turn: Double, size: Double) = across.first.scale(cos(turn) * size).add(across.second.scale(sin(turn) * size))

    /** The free block in front of the hit, where its light sits. */
    val lamp: BlockPos = BlockPos.containing(at.add(normal.scale(0.3)))

    fun age(now: Double) = now - born

    fun over(now: Double) = age(now) >= LIFE

    /** Light level for the blocks around, stepping down as the burn cools. */
    fun light(now: Double): Int = when (age(now)) {
        in 0.0..24.0 -> 15
        in 24.0..50.0 -> 11
        in 50.0..80.0 -> 7
        in 80.0..110.0 -> 4
        else -> 0
    }

    private fun scorch(): List<Pixel> {
        val side = Direction.getNearest(normal.x, normal.y, normal.z)
        if (Vec3.atLowerCornerOf(side.normal).dot(normal) < 0.99) return emptyList()
        val seed = random.nextInt()
        // Whole texture pixels, so the burn lines up with the blocks.
        fun snap(v: Double) = floor(v * 16) / 16
        val along = Direction.Axis.entries.filter { it != side.axis }
        val u = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, along[0]).normal)
        val v = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, along[1]).normal)
        val start = Vec3(
            if (side.axis == Direction.Axis.X) at.x else snap(at.x),
            if (side.axis == Direction.Axis.Y) at.y else snap(at.y),
            if (side.axis == Direction.Axis.Z) at.z else snap(at.z),
        ).add(normal.scale(0.004))
        val reach = (BURN * 16).toInt()
        return buildList {
            for (i in -reach..reach) for (j in -reach..reach) {
                val far = kotlin.math.sqrt((i * i + j * j).toDouble()) / reach + (Cracks.smooth(i * 0.22, j * 0.22, seed) - 0.5) * 0.55
                if (far >= 1.0) continue
                val corner = start.add(u.scale(i / 16.0)).add(v.scale(j / 16.0))
                val middle = corner.add(u.scale(1 / 32.0)).add(v.scale(1 / 32.0)).subtract(normal.scale(0.05))
                val crack = Cracks.edge(i * 0.19, j * 0.19, seed)
                val heat = ((1 - crack * 3.4).coerceIn(0.0, 1.0) * 1.15 + (0.45 - far).coerceAtLeast(0.0)) * (1 - far).pow(0.6)
                add(Pixel(BlockPos.containing(middle), corner, floor((1 - far).pow(0.55) * 5) / 5 * 0.82, floor(heat * 6) / 6))
            }
        }
    }

    private fun refresh(now: Double) {
        if (now - checked < 10) return
        checked = now
        val side = Direction.getNearest(normal.x, normal.y, normal.z)
        open = burn.mapTo(mutableSetOf()) { it.block }.filterTo(mutableSetOf()) {
            level.getBlockState(it).isFaceSturdy(level, it, side) && !level.getBlockState(it.relative(side)).isSolidRender(level, it.relative(side))
        }
    }

    private inline fun pixels(paint: (Vec3, Vec3, Vec3, Vec3, Pixel) -> Unit) {
        val x = if (abs(normal.x) > 0.5) Vec3(0.0, 1 / 16.0, 0.0) else Vec3(1 / 16.0, 0.0, 0.0)
        val y = if (abs(normal.z) > 0.5) Vec3(0.0, 1 / 16.0, 0.0) else Vec3(0.0, 0.0, 1 / 16.0)
        for (p in burn) if (p.block in open) paint(p.corner, p.corner.add(x), p.corner.add(x).add(y), p.corner.add(y), p)
    }

    /** The dark part, which covers the block. */
    fun paintBurn(to: Painter, now: Double) {
        refresh(now)
        val age = age(now)
        val shown = (age / 4).coerceIn(0.0, 1.0) * ((LIFE - age) / 30).coerceIn(0.0, 1.0)
        pixels { a, b, c, d, p -> to.quad(a, b, c, d, colors.burnt, p.dark * shown) }
    }

    /** The glowing part, which lights up the block. */
    fun paintHeat(to: Painter, now: Double) {
        val age = age(now)
        val cooling = (1 - age / 125).coerceIn(0.0, 1.0)
        if (cooling <= 0) return
        pixels { a, b, c, d, p ->
            // The hottest pixels cool last, so the glow shrinks into the cracks.
            val heat = p.heat - (1 - cooling) * 0.9
            if (heat > 0) {
                val color = colors.steps[if (heat > 0.75) 2 else if (heat > 0.4) 3 else 4]
                val beat = 0.85 + 0.15 * sin(now * 0.25 + p.corner.x * 5 + p.corner.y * 7 + p.corner.z * 3)
                to.quad(a, b, c, d, color, (heat * 1.1).coerceAtMost(0.95) * beat * (age / 3).coerceAtMost(1.0))
            }
        }
    }

    fun paint(to: Painter, sprite: Sprite, now: Double) {
        val age = age(now)
        val front = at.add(normal.scale(0.15))
        if (sprite == Sprite.EMBER) {
            for (bit in embers) {
                val place = front.add(bit.speed.scale(age)).add(0.0, -0.009 * age * age, 0.0)
                to.sprite(sprite, place, bit.size, age / bit.life, bit.turn)
            }
            return
        }
        for (bit in puffs) {
            val t = age / bit.life
            // Fast at first, then the air stops it and the heat lifts it.
            val gone = (1 - (1 - t.coerceAtMost(1.0)).pow(2.5)) * bit.life * 0.45
            to.sprite(sprite, front.add(bit.speed.scale(gone)).add(0.0, 0.35 * t * t, 0.0), bit.size, 0.1 + t * 0.9, bit.turn, colors.at(t))
        }
        flames.forEachIndexed { i, pixel ->
            val left = 1 - age / (45 + i * 7)
            if (left <= 0 || pixel.block !in open) return@forEachIndexed
            for (k in 0..2) {
                val beat = age / 9 + k / 3.0 + i * 0.37
                val t = beat.mod(1.0)
                val sway = sin(i * 2.4 + floor(beat) * 1.7) * 0.05
                val place = pixel.corner.add(normal.scale(0.05)).add(sway, t * 0.42 * left.pow(0.5), sway)
                to.sprite(sprite, place, (0.24 - 0.1 * t) * left.pow(0.5), 0.2 + t * 0.7, i, colors.at(0.2 + t * 0.75))
            }
        }
    }

    companion object {
        const val LIFE = 160.0
        private const val BURN = 1.3
    }
}

/** Small deterministic noise. */
internal object Cracks {
    private fun hash(x: Int, y: Int, seed: Int): Double {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFFFF) / 16777216.0
    }

    fun smooth(x: Double, y: Double, seed: Int): Double {
        val i = floor(x).toInt()
        val j = floor(y).toInt()
        val u = (x - i).let { it * it * (3 - 2 * it) }
        val v = (y - j).let { it * it * (3 - 2 * it) }
        val top = hash(i, j, seed) * (1 - u) + hash(i + 1, j, seed) * u
        return top * (1 - v) + (hash(i, j + 1, seed) * (1 - u) + hash(i + 1, j + 1, seed) * u) * v
    }

    /** How far a point is from the border between two cells of broken ground: 0 is right on a crack. */
    fun edge(x: Double, y: Double, seed: Int): Double {
        var first = 9.0
        var second = 9.0
        for (i in floor(x).toInt() - 1..floor(x).toInt() + 1) for (j in floor(y).toInt() - 1..floor(y).toInt() + 1) {
            val far = kotlin.math.hypot(i + hash(i, j, seed) - x, j + hash(i, j, seed + 7) - y)
            if (far < first) { second = first; first = far } else if (far < second) second = far
        }
        return second - first
    }
}
