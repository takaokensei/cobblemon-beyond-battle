package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Playback
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Sizes of the sphere over a cast, in ticks. Lucario's follow its clip, tools/blender/lucario_aurasphere.py. */
internal class AuraBeat(val launch: Double, val hit: Double, private val sizes: List<Pair<Double, Double>>) {
    /** Radius in blocks of a partner one block wide. */
    fun size(tick: Double): Double {
        if (tick <= sizes.first().first) return sizes.first().second
        for ((a, b) in sizes.zipWithNext()) if (tick <= b.first) {
            val u = (tick - a.first) / (b.first - a.first)
            return a.second + (b.second - a.second) * u * u * (3 - 2 * u)
        }
        return sizes.last().second
    }

    companion object {
        val LUCARIO = AuraBeat(49.0, 55.0, listOf(8.0 to 0.0, 9.0 to 0.035, 14.0 to 0.05, 17.0 to 0.17, 20.0 to 0.13,
            24.0 to 0.34, 28.0 to 0.31, 34.0 to 0.43, 41.0 to 0.42, 46.0 to 0.30, 49.0 to 0.46))
        val OTHERS = AuraBeat(24.0, 31.0, listOf(2.0 to 0.0, 9.0 to 0.16, 12.0 to 0.12, 18.0 to 0.36, 22.0 to 0.28, 24.0 to 0.40))
    }
}

/** Aura gathered from the air into a sphere, its flight, and a burst that opens and breaks into pixels. */
internal class AuraSphere(private val world: ClientLevel, private var frame: CastFrame) {
    private val playback = Playback()
    private val born = Stage.now - frame.phaseAge
    private val seed = frame.action.hashCode()
    private val lucario = (actor() as? PokemonEntity)?.pokemon?.species?.showdownId() == "lucario"
    private val beat = if (lucario) AuraBeat.LUCARIO else AuraBeat.OTHERS
    private val scale = (actor() as? PokemonEntity)?.takeIf { lucario }
        ?.let { (it.pokemon.form.baseScale * it.pokemon.scaleModifier).toDouble() * 1.15 } ?: actor().moveScale()
    private val power get() = 1 + 0.5 * frame.power.toDouble().coerceIn(0.0, 1.0)
    private var launch: Vec3? = null
    private var center: Vec3? = null
    private var impact: Double? = null

    private fun actor() = (world.getEntity(frame.actorId) as? LivingEntity)?.takeIf {
        it.uuid == frame.actorUuid && it.isAlive && !it.isRemoved && !it.isInvisible
    }

    fun receive(next: CastFrame) {
        if (next.actorId != frame.actorId || next.actorUuid != frame.actorUuid || next.totalAge < frame.totalAge) return
        val hit = playback.update(next.phase, next.phaseAge, next.totalAge, next.canceled, next.contact)
        if (playback.ended && impact == null && !hit) return
        frame = next
        if (hit && impact == null && actor() != null) {
            impact = Stage.now
            Stage.shake(next.end, 0.6 * power, 7.0)
        }
    }

    fun over(): Boolean = impact?.let { Stage.now - it >= BURST } ?: (playback.ended || actor() == null || Stage.now - born > beat.hit + 20)

    /** Between the paws, read in every frame because they move far between two ticks. */
    private fun held(actor: LivingEntity, age: Double, radius: Double): Vec3 {
        val spots = ((actor as? PokemonEntity)?.delegate as? PosableState)?.locatorStates
        val left = spots?.get("aura_left")?.getOrigin()
        val right = spots?.get("aura_right")?.getOrigin()
        val reach = frame.end.subtract(actor.eyePosition).normalize()
        if (lucario && left != null && right != null && left.distanceToSqr(actor.position()) < 25) {
            // In the throw both palms push from behind.
            val push = ((age - beat.launch + 2) / 2).coerceIn(0.0, 1.0)
            return left.lerp(right, 0.5).add(reach.scale((radius + 0.1 * scale) * push))
        }
        val at = spots?.let { it["special"] ?: it["target"] }?.getOrigin()?.takeIf { it.distanceToSqr(actor.eyePosition) < 9 }
            ?: actor.eyePosition
        return at.add(reach.scale(radius + 0.2))
    }

    fun paint(p: Painter, right: Vec3, up: Vec3, time: Double) {
        if (!p.near(frame.end, 64.0)) return
        impact?.let { return burst(p, right, up, time - it) }
        if (playback.ended) return
        val actor = actor() ?: return
        val age = time - born
        val radius = beat.size(age) * scale * power * (1 + 0.05 * sin(age * 3.3))
        if (radius <= 0) return
        val at = if (age < beat.launch) held(actor, age, radius) else {
            val from = launch ?: (center ?: held(actor, age, radius)).also { launch = it }
            // It waits shy of the face when the packet of the contact is late.
            from.lerp(frame.end, ((age - beat.launch) / (beat.hit - beat.launch)).coerceIn(0.0, 0.94))
        }
        center = at
        if (age < beat.launch) gather(p, at, radius, age) else tail(p, at, radius, age)
        sphere(p, at, right, up, radius, age)
    }

    private fun gather(p: Painter, at: Vec3, radius: Double, age: Double) {
        val random = Random(seed)
        // It stops before the throw, and the stillness shows.
        val calm = ((beat.launch - 8 - age) / 6).coerceIn(0.0, 1.0)
        repeat(26) {
            val u = (random.nextDouble() + age * 0.055) % 1
            val turn = random.nextDouble(2 * PI) + u * 3
            val far = (radius + 1.3 * scale * (1 - u)) * random.nextDouble(0.7, 1.2)
            val lift = random.nextDouble(-0.8, 0.9)
            val point = at.add(cos(turn) * far, lift * far, sin(turn) * far)
            if (calm > 0) p.pixel(point, (0.018 + 0.032 * u) * scale * calm, if (it % 3 == 0) PALE else SKY)
        }
    }

    private fun tail(p: Painter, at: Vec3, radius: Double, age: Double) {
        val from = launch ?: return
        val path = at.subtract(from)
        if (path.lengthSqr() < 0.01) return
        val (a, b) = Painter.basis(path.normalize())
        val length = minOf(path.length(), 3.2)
        val random = Random(seed)
        repeat(70) {
            val u = random.nextDouble()
            val turn = it * 2.4 - age * 0.9 + u * 5
            val wide = radius * (1 - u).pow(0.7) * random.nextDouble(0.45, 1.0)
            val point = at.subtract(path.normalize().scale(u * length)).add(a.scale(cos(turn) * wide)).add(b.scale(sin(turn) * wide))
            p.pixel(point, radius * 0.17 * (1 - u) + 0.012, when { u < 0.25 -> PALE; u < 0.6 -> SKY; else -> BLUE })
        }
    }

    private fun burst(p: Painter, right: Vec3, up: Vec3, age: Double) {
        val at = frame.end.add(frame.hitNormal.scale(0.25))
        val size = 1.9 * scale.coerceIn(0.5, 1.5) * power
        val open = 1 - (1 - ((age + 0.8) / 7).coerceIn(0.0, 1.0)).pow(3)
        if (age < 11) shell(p, at, right, up, size * open, age)
        val random = Random(seed + 1)
        repeat(54) {
            val turn = random.nextDouble(2 * PI)
            val lift = random.nextDouble(-0.5, 1.0)
            val far = size * random.nextDouble(0.7, 1.9) * (1 - exp(-age * 0.28))
            val life = random.nextDouble(9.0, BURST)
            val point = at.add(cos(turn) * far, lift * far + 0.02 * age - 0.0035 * age * age, sin(turn) * far)
            val left = 1 - age / life
            if (left > 0) p.pixel(point, 0.075 * left * random.nextDouble(0.6, 1.3) * power, if (it % 4 == 0) PALE else if (it % 2 == 0) SKY else BLUE)
        }
    }

    /** A ball that whitens in the first ticks, then hollows from the middle and falls apart in pixels. */
    private fun shell(p: Painter, at: Vec3, right: Vec3, up: Vec3, radius: Double, age: Double) {
        val hollow = ((age - 2.5) / 7).coerceIn(0.0, 1.0)
        grid(p, at, right, up, radius, 15) { x, y, d ->
            val crumbs = (((x * 73 xor y * 151 xor seed) and 255) / 255.0)
            val edge = d + 0.05 * sin(6 * atan2(y.toDouble(), x.toDouble()) + age * 0.5)
            when {
                edge > 1 || edge < hollow || crumbs < hollow * 1.15 - 0.15 -> 0
                edge < 0.72 - age * 0.06 -> WHITE
                edge < 0.84 - age * 0.03 -> PALE
                edge < 0.93 -> SKY
                else -> BLUE
            }
        }
    }

    private fun sphere(p: Painter, at: Vec3, right: Vec3, up: Vec3, radius: Double, age: Double) {
        if (p.near(at, radius + 0.25)) return
        grid(p, at, right, up, radius * 1.15, if (radius < 0.12) 4 else 9) { x, y, d ->
            val turn = atan2(y.toDouble(), x.toDouble())
            val band = d + 0.07 * sin(3 * turn + 6 * d - age * 0.7)
            when {
                d >= 1 || band > 0.94 -> 0
                band < 0.42 -> WHITE
                band < 0.60 -> PALE
                band < 0.80 -> SKY
                else -> BLUE
            }
        }
    }

    /** Joins equal pixels of a row into one quad to keep the count down. */
    private inline fun grid(p: Painter, at: Vec3, right: Vec3, up: Vec3, radius: Double, half: Int, color: (Int, Int, Double) -> Int) {
        val step = radius / (half + 0.5)
        for (y in -half..half) {
            var start = -half
            var old = 0
            for (x in -half..half + 1) {
                val next = if (x > half) 0 else color(x, y, hypot(x.toDouble(), y.toDouble()) / (half + 0.5))
                if (next == old) continue
                if (old != 0) {
                    val corner = at.add(right.scale((start - 0.5) * step)).add(up.scale((y - 0.5) * step))
                    val end = corner.add(right.scale((x - start) * step))
                    p.quad(corner, end, end.add(up.scale(step)), corner.add(up.scale(step)), old, 1.0)
                }
                old = next
                start = x
            }
        }
    }

    fun lights(add: (Vec3, Int) -> Unit) {
        val hit = impact
        if (hit != null) (14 - (Stage.now - hit)).toInt().takeIf { it > 0 }?.let { add(frame.end.add(frame.hitNormal.scale(0.5)), it) }
        else center?.let { add(it, (5 + 20 * beat.size(Stage.now - born)).toInt().coerceAtMost(13)) }
    }

    companion object {
        const val MOVE = "aurasphere"
        private const val BURST = 18.0
        private const val WHITE = 0xF2FDFF
        private const val PALE = 0x9FE6FF
        private const val SKY = 0x3FA9F5
        private const val BLUE = 0x1D5FD1
    }
}
