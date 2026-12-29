package dev.companions.spectacle

import dev.companions.Phase
import dev.companions.Timing
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * One Flamethrower, made of Cobblemon's own flame sprites: the partner draws embers in and flames lick out of its mouth,
 * then a thick stream of fire splashes over whatever it hits and leaves a [Blast] there.
 *
 * When [power] is 0 (a quick tap), every formula matches the original uncharged beam.
 * As the trainer holds G, server-authoritative [power] (0..1) leaks more fire from the mouth and enlarges the jet.
 */
internal class FlameShow(
    private val level: ClientLevel,
    private val colors: Palette = Palette.FIRE,
    /** The mouth as it was just drawn. Between two ticks a lunging head is already far from where the last tick saw it. */
    private val drawnMouth: () -> Vec3?,
) {
    private var phase = Phase.AIM
    private val began = Stage.now
    private var fired = Double.NaN
    private var ended = Double.NaN
    private var struck = Double.NaN
    private var face = Vec3(0.0, 1.0, 0.0)
    private var scale = 1.0
    private var length = 1.0
    private var power = 0.0
    private var mouth = Track()
    private var end = Track()

    /** A point that glides between two ticks. */
    private class Track {
        private var before: Vec3? = null
        var now: Vec3? = null
            set(value) { before = field ?: value; field = value }
        fun at(partial: Double): Vec3? = now?.let { (before ?: it).lerp(it, partial) }
    }

    fun update(next: Phase, feet: Vec3, width: Double, mouth: Vec3, end: Vec3, charge: Float = 0f) {
        if (fired.isNaN()) {
            val clamped = charge.toDouble().coerceIn(0.0, 1.0)
            if (clamped > power) power = clamped
        }
        if (next == Phase.FIRE && fired.isNaN()) {
            fired = Stage.now
            Stage.shake(mouth, 0.35 * (1.0 + 0.9 * power), 5.0 + 3.0 * power)
            kick(feet, width)
        }
        if (next == Phase.REST && ended.isNaN()) ended = Stage.now
        phase = next
        scale = (0.65 + width * 0.4).coerceIn(0.75, 1.5)
        length = mouth.distanceTo(end)
        this.mouth.now = mouth
        this.end.now = end
    }

    /** The push of the jet throws a little ground from under the partner. */
    private fun kick(feet: Vec3, width: Double) {
        val ground = level.getBlockState(BlockPos.containing(feet.add(0.0, -0.1, 0.0)))
        if (ground.isAir) return
        val count = 12 + (14 * power).toInt()
        val speed = 0.12 + 0.08 * power
        repeat(count) {
            val a = it * (2.0 * PI / count)
            level.addParticle(
                BlockParticleOption(ParticleTypes.BLOCK, ground),
                feet.x + cos(a) * width * 0.6, feet.y + 0.1, feet.z + sin(a) * width * 0.6,
                cos(a) * speed, 0.1 + 0.06 * power, sin(a) * speed,
            )
        }
    }

    fun hit(at: Vec3, normal: Vec3) {
        if (!struck.isNaN()) return
        struck = Stage.now
        face = normal
        Stage.add(Blast(level, at, normal, Stage.now, colors))
        Stage.shake(at, 1.0 + 0.7 * power, 9.0 + 3.0 * power)
        val smoke = 3 + (4 * power).toInt()
        repeat(smoke) {
            level.addParticle(
                ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x + normal.x * 0.3, at.y + normal.y * 0.3, at.z + normal.z * 0.3,
                normal.x * 0.015, 0.03 + it * 0.012, normal.z * 0.015,
            )
        }
    }

    /** Lets the flames in the air burn out instead of cutting it. */
    fun stop() {
        if (ended.isNaN()) ended = Stage.now
    }

    fun over(now: Double) = !ended.isNaN() && now - ended > FADE

    fun lights(add: (Vec3, Int) -> Unit) {
        if (phase == Phase.AIM && power > 0.0 && ended.isNaN()) {
            mouth.now?.let { add(it, 8 + (5 * power).toInt()) }
        }
        if (phase == Phase.CHARGE) mouth.now?.let { add(it, (11 + (3 * power).toInt()).coerceAtMost(15)) }
        if (!fired.isNaN() && ended.isNaN()) {
            val from = mouth.now ?: return
            val to = end.now ?: return
            val glow = (14 + if (power > 0.4) 1 else 0)
            add(from, glow)
            add(from.lerp(to, 0.5), glow)
        }
    }

    fun paint(to: Painter, sprite: Sprite, now: Double, partial: Double) {
        val seen = mouth.at(partial) ?: return
        val mouth = drawnMouth()?.takeIf { it.distanceToSqr(seen) < 9.0 } ?: seen
        val end = end.at(partial) ?: return
        if (!to.near(mouth, 48.0)) return
        if (fired.isNaN()) {
            // A cancelled order just lets the breath go.
            if (ended.isNaN()) gather(to, sprite, mouth, end, now)
        } else if (sprite == Sprite.PUFF) {
            jet(to, mouth, end, now)
            if (!struck.isNaN()) splash(to, end, now)
        } else sparks(to, mouth, end, now)
    }

    /** A steady number from 0 to 1 for each flame, so that it keeps its shape between frames. */
    private fun chance(flame: Int, what: Int): Double {
        val h = (flame * 374761393 + what * 668265263).let { (it xor (it ushr 13)) * 1274126177 }
        return ((h xor (h ushr 16)) and 0xFFFFFF) / 16777216.0
    }

    /** Calls [each] with every flame still in the air: its number and its age in ticks. */
    private inline fun alive(since: Double, rate: Double, life: Double, now: Double, each: (Int, Double) -> Unit) {
        val last = ((minOf(now, if (ended.isNaN()) now else ended) - since) * rate).toInt()
        val first = ((now - life - since) * rate).toInt().coerceAtLeast(0)
        for (i in first..last) {
            val age = now - since - i / rate
            if (age >= 0) each(i, age)
        }
    }

    private fun gather(to: Painter, sprite: Sprite, mouth: Vec3, end: Vec3, now: Double) {
        val ready = maxOf(((now - began) / Timing.CHARGE_TICKS).coerceIn(0.0, 1.0), power)
        val full = if (phase == Phase.CHARGE) 1.0 else (0.5 + 0.5 * power)
        val ahead = end.subtract(mouth).normalize()
        val (u, v) = Painter.basis(ahead)
        if (sprite == Sprite.EMBER) {
            alive(began, 1.6 + 2.4 * power, 9.0, now) { i, age ->
                val t = age / 9
                val a = chance(i, 1) * 2 * PI + t * 1.2
                val out = (0.5 + 0.7 * chance(i, 2) + 0.45 * power) * scale * (1 - t * t)
                val place = mouth.add(ahead.scale(out * (0.3 + chance(i, 3)))).add(u.scale(cos(a) * out)).add(v.scale(sin(a) * out))
                if (t < 1) to.sprite(sprite, place, 0.09 * (1.0 + 0.35 * power) * scale, (0.75 - t * 0.6) % 1.0, i)
            }
            return
        }
        // Flames lick up out of the mouth and grow as the breath fills.
        // Holding G leaks extra flames and sparks forward past the open jaws.
        alive(began, 2.2 + 3.0 * power, 7.0, now) { i, age ->
            val t = age / 7
            if (t >= 1) return@alive
            val size = (0.1 + 0.2 * ready * full) * scale * (1.0 + 0.35 * power)
            val drift = u.scale((chance(i, 1) - 0.5) * size * (1.6 + 0.9 * power))
            val reach = 0.1 + t * size * (1.0 + 1.45 * power)
            val lift = t * t * size * (2.4 + 1.6 * power)
            to.sprite(sprite, mouth.add(ahead.scale(reach)).add(drift).add(0.0, lift, 0.0), size, 0.15 + t * 0.8, i, colors.at(0.1 + t * 0.8))
        }
    }

    private fun jet(to: Painter, mouth: Vec3, end: Vec3, now: Double) {
        val way = end.subtract(mouth)
        if (length < 0.05) return
        val (u, v) = Painter.basis(way.normalize())
        val girth = 1.0 + 0.75 * power
        val puffScale = 1.0 + 0.50 * power
        val rate = (length * 2.4 * (1.0 + 0.9 * power)).coerceIn(8.0, 46.0)
        alive(fired, rate, FLIGHT, now) { i, age ->
            val t = age / Timing.CONTACT_OFFSET
            if (t > 1) return@alive
            // One flame in three stays in the hot middle; a charged blast widens that core.
            val hot = i % (if (power > 0.55) 2 else 3) == 0
            val a = chance(i, 1) * 2 * PI
            val out = chance(i, 2) * (0.03 + 0.36 * t) * scale * girth * if (hot) 0.4 else 1.0
            // The whole stream wavers a little, as in Cobblemon.
            val born = fired + i * 0.11
            val waver = 0.13 * t * scale * (1.0 + 0.35 * power)
            val place = mouth.add(way.scale(t))
                .add(u.scale(cos(a) * out + sin(born * 0.7) * waver)).add(v.scale(sin(a) * out + cos(born * 0.9) * waver))
            val size = (0.17 + 0.36 * t) * (0.75 + 0.5 * chance(i, 3)) * scale * puffScale
            val heat = if (hot) t * 0.45 else 0.08 + t * (0.45 + 0.35 * chance(i, 4))
            to.sprite(Sprite.PUFF, place, size, 0.22 + t * (0.18 + 0.25 * chance(i, 5)), i, colors.at(heat))
        }
    }

    /** The fire cannot go through what it hits, so it rolls over the surface and up. */
    private fun splash(to: Painter, end: Vec3, now: Double) {
        val (u, v) = Painter.basis(face)
        val spread = 1.0 + 0.65 * power
        val puffScale = 1.0 + 0.45 * power
        alive(struck, 5.0 * (1.0 + 0.8 * power), 14.0, now) { i, age ->
            val t = age / (8 + 6 * chance(i, 1))
            if (t >= 1) return@alive
            val a = chance(i, 2) * 2 * PI
            val out = (0.35 + 1.15 * chance(i, 3)) * (1 - (1 - t) * (1 - t)) * scale * spread
            val place = end.add(face.scale(0.18 + 0.3 * chance(i, 4) * t)).add(u.scale(cos(a) * out)).add(v.scale(sin(a) * out)).add(0.0, 0.7 * t * t * spread, 0.0)
            to.sprite(Sprite.PUFF, place, (0.42 - 0.12 * t) * scale * puffScale, 0.35 + t * 0.6, i, colors.at(0.35 + t * 0.6))
        }
    }

    private fun sparks(to: Painter, mouth: Vec3, end: Vec3, now: Double) {
        val way = end.subtract(mouth)
        val (u, v) = Painter.basis(way.normalize())
        val spread = 1.0 + 0.55 * power
        alive(fired, 2.5 * (1.0 + 1.1 * power), 16.0, now) { i, age ->
            val t = age / 16
            val a = chance(i, 1) * 2 * PI
            val out = (0.15 + 0.9 * t) * (0.4 + chance(i, 2)) * scale * spread
            val along = chance(i, 3) * Timing.reach(i / (2.5 * (1.0 + 1.1 * power))) + 0.1 * t
            to.sprite(Sprite.EMBER, mouth.add(way.scale(along)).add(u.scale(cos(a) * out)).add(v.scale(sin(a) * out)).add(0.0, 0.9 * t * t, 0.0), 0.09 * (1.0 + 0.4 * power), t, i)
        }
    }

    private companion object {
        const val FADE = 16.0
        const val FLIGHT = 5.0
    }
}
