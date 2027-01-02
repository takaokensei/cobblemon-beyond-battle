package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.Vec3
import org.slf4j.LoggerFactory
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * A moving core inside Cobblemon's Shadow Ball particles. The server owns contact and cancellation.
 * Quick taps (power == 0) render identically to before; holding G grows the dark orb between Gengar's hands
 * and scales the released sphere, wake, implosion and ink flecks from server-authoritative [CastFrame.power].
 */
internal class ShadowBall(private val world: ClientLevel, private var frame: CastFrame) {
    private val playback = Playback()
    private val createdAt = Stage.now
    private var chargeBorn: Double? = if (frame.phase == Phase.AIM) null else Stage.now - frame.phaseAge
    private val bodyScale = actor().moveScale()
    private var holdPower: Double = frame.power.toDouble().coerceIn(0.0, 1.0)
    private var launch: Vec3? = null
    private var impact: Double? = null
    private var surface = false
    private val seed = frame.action.hashCode()
    // Gengar has a scene of its own, with a longer wait.
    private val go = if ((actor() as? PokemonEntity)?.pokemon?.species?.showdownId() == "gengar") Umbra.LAUNCH else 33.0
    private val normal get() = frame.hitNormal

    private fun actor() = (world.getEntity(frame.actorId) as? LivingEntity)?.takeIf {
        it.uuid == frame.actorUuid && it.isAlive && !it.isRemoved && !it.isInvisible
    }

    private fun solid(point: Vec3): Boolean {
        val pos = BlockPos.containing(point.subtract(normal.scale(0.05)))
        return world.getBlockState(pos).isSolidRender(world, pos)
    }

    fun receive(next: CastFrame) {
        if (next.actorId != frame.actorId || next.actorUuid != frame.actorUuid || next.totalAge < frame.totalAge) return
        if (next.phase != Phase.FIRE) {
            val p = next.power.toDouble().coerceIn(0.0, 1.0)
            if (p > holdPower) holdPower = p
        }
        if (chargeBorn == null && (next.phase == Phase.CHARGE || next.phase == Phase.FIRE)) {
            chargeBorn = Stage.now - next.phaseAge
        }
        val hit = playback.update(next.phase, next.phaseAge, next.totalAge, next.canceled, next.contact)
        if (playback.ended) return
        frame = next
        if (hit && actor() != null) {
            impact = Stage.now
            surface = solid(next.end)
            Stage.shake(next.end, 0.42 * (1.0 + 0.85 * holdPower), 5.0 + 3.0 * holdPower)
            if (java.lang.Boolean.getBoolean("companions.trace")) {
                LoggerFactory.getLogger("companions/client").info("FieldLab implosion action={} surface={} power={}", next.action, surface, holdPower)
            }
        }
    }

    fun over(): Boolean {
        val hit = impact ?: return playback.ended || actor() == null ||
            (chargeBorn?.let { Stage.now - it > go + 22 } ?: (Stage.now - createdAt > 180))
        return Stage.now - hit >= (if (surface) 48 else 14) || surface && !solid(frame.end)
    }

    /** Match the installed timeline's target locator. Read it here because the head moves between ticks. */
    private fun focus(actor: LivingEntity): Vec3 {
        val pose = (actor as? PokemonEntity)?.delegate as? PosableState
        val at = pose?.locatorStates?.let { it["target"] ?: it["special"] ?: it["mouth"] }?.getOrigin()
            ?.takeIf { it.distanceToSqr(actor.eyePosition) < 4.5 } ?: actor.eyePosition
        val delta = frame.end.subtract(at)
        return at.add(delta.normalize().scale(minOf(0.48, delta.length() * 0.26)))
    }

    fun paint(p: Painter, right: Vec3, up: Vec3, time: Double) {
        if (!p.near(frame.end, 64.0) || Scenes.plays(frame)) return
        val hit = impact
        if (hit != null) {
            collapse(p, right, up, time - hit)
            return
        }
        if (playback.ended) return
        val actor = actor() ?: return
        val start = launch ?: focus(actor)
        val delta = frame.end.subtract(start)
        if (delta.length() !in 0.15..48.0) return
        val axis = delta.normalize()
        val (a, b) = Painter.basis(axis)

        val cb = chargeBorn
        if (cb == null) {
            // Holding G: dark ball swells between Gengar's grinning hands before the throw even starts.
            if (holdPower <= 0.0) return
            val holdAge = time - createdAt
            val radius = (bodyScale * (0.10 + 0.52 * holdPower + 0.04 * sin(holdAge * 0.95))).coerceAtMost(delta.length() * 0.35)
            val random = Random(seed)
            val motes = 20 + (26 * holdPower).toInt()
            repeat(motes) {
                val phase = (random.nextDouble() + holdAge * (0.06 + 0.04 * holdPower)) % 1
                val angle = random.nextDouble(2 * PI) + phase * 3.0
                val spread = (1 - phase) * (0.95 + 0.95 * holdPower)
                val point = start.add(a.scale(cos(angle) * spread)).add(b.scale(sin(angle) * spread))
                val size = (0.03 + phase * 0.06) * (0.45 + 0.75 * holdPower)
                square(p, point, right, up, size, if (phase < 0.45) LILAC else VIOLET)
            }
            sphere(p, start, right, up, radius, holdAge)
            return
        }

        val age = time - cb
        if (age >= go) launch = start
        // 1.66 s of gathering, then 0.36 s to contact in Cobblemon 1.8.4. Wait shy of the face on late packets.
        val travel = ((age - go) / (if (go > 33) Umbra.HIT - go else 7.0)).coerceIn(0.0, 0.96)
        val charge = (age / (go - 2)).coerceIn(0.0, 1.0)
        val baseRadius = 0.06 + 0.52 * charge + 0.035 * sin(age * 0.83)
        val radius = (bodyScale * baseRadius * (1.0 + 0.72 * holdPower)).coerceAtMost(delta.length() * 0.45)
        val wobble = minOf(0.36 * (1.0 + 0.4 * holdPower), delta.length() * 0.10) * sin(travel * PI)
        var center = start.lerp(frame.end, travel)
            .add(a.scale(wobble * cos(10 * travel))).add(b.scale(wobble * sin(8 * travel)))
        if (travel > 0) {
            // A shallow shot must skim the face instead of disappearing halfway into the floor.
            if (solid(frame.end)) {
                val clearance = center.subtract(frame.end).dot(normal)
                if (clearance < radius) center = center.add(normal.scale(radius - clearance))
            }
            wake(p, right, up, center, time, 0.0)
        }
        val random = Random(seed)
        val motes = 32 + (28 * holdPower).toInt()
        repeat(motes) {
            val phase = (random.nextDouble() + age * 0.058) % 1
            val angle = random.nextDouble(2 * PI) + phase * 2.6
            val spread = (1 - phase) * (if (travel > 0) 0.53 else 1.22) * (1.0 + 0.55 * holdPower)
            val point = center.add(a.scale(cos(angle) * spread)).add(b.scale(sin(angle) * spread))
                .subtract(axis.scale(if (travel > 0) (1 - phase) * 1.45 * (1.0 + 0.35 * holdPower) else 0.0))
            val size = (0.02 + phase * 0.06) * charge * (1.0 + 0.45 * holdPower)
            square(p, point, right, up, size, if (phase < 0.45) LILAC else VIOLET)
        }
        sphere(p, center, right, up, radius, age)
    }

    /** Draw ragged strands through the slower trailing particles, pulling the tail in after contact. */
    private fun wake(p: Painter, right: Vec3, up: Vec3, end: Vec3, time: Double, age: Double) {
        val from = launch ?: return
        if (age >= 7) return
        val delta = end.subtract(from)
        val (u, v) = Painter.basis(delta.normalize())
        val random = Random(seed)
        val length = delta.length().coerceAtMost(8.0) * (1 - age / 7)
        val start = end.subtract(delta.normalize().scale(length))
        val strands = 56 + (48 * holdPower).toInt()
        repeat(strands) { i ->
            val t = random.nextDouble()
            val angle = t * 8 - time * 0.52 + i % 3 * (2 * PI / 3)
            val r = (0.11 + 0.26 * t) * random.nextDouble(0.48, 1.12) * (1.0 + 0.65 * holdPower)
            val point = start.lerp(end, t).add(u.scale(cos(angle) * r)).add(v.scale(sin(angle) * r))
            val size = (0.05 + 0.09 * t) * random.nextDouble(0.55, 1.15) * (1 - age / 7) * (1.0 + 0.45 * holdPower)
            square(p, point, right, up, size, if (i % 6 == 0) VIOLET else if (i % 2 == 0) PLUM else INK)
        }
    }

    private fun collapse(p: Painter, right: Vec3, up: Vec3, age: Double) {
        val (a, b) = Painter.basis(normal)
        val at = frame.end.add(normal.scale(if (surface) 0.012 else 0.0))
        // A few inky flecks on an actual face, shrinking from the outside in. Never stamp a mob or open air.
        if (surface && age > 3) {
            val random = Random(seed)
            val left = ((48 - age) / 33).coerceIn(0.0, 1.0)
            val flecks = 65 + (45 * holdPower).toInt()
            val spread = 1.12 * (1.0 + 0.55 * holdPower)
            repeat(flecks) {
                val angle = random.nextDouble(2 * PI)
                val d = random.nextDouble(0.0, spread)
                val point = at.add(a.scale(d * cos(angle))).add(b.scale(d * sin(angle)))
                val size = random.nextDouble(0.035, 0.15) * (1.0 + 0.35 * holdPower) * (left - (d / spread) * 0.43)
                if (size > 0.015 && solid(point)) {
                    square(p, point, a, b, size, if (it % 4 == 0) PLUM else INK, 0.83 * left)
                }
            }
        }
        if (age >= 14) return
        val random = Random(seed + 1)
        val pull = (1 - age / 8).coerceAtLeast(0.0)
        val radius = bodyScale * 0.67 * (1.0 + 0.72 * holdPower) * pull * (2 - pull)
        val center = at.add(normal.scale(if (surface) radius else 0.0))
        wake(p, right, up, center, Stage.now, age)
        val rays = 17 + (9 * holdPower).toInt()
        repeat(rays) { i ->
            val angle = 2 * PI * i / rays + age * 0.09
            val direction = a.scale(cos(angle)).add(b.scale(sin(angle)))
                .add(normal.scale(random.nextDouble(if (surface) 0.13 else -0.9, 1.0)))
            val length = random.nextDouble(1.0, 1.86) * (1.0 + 0.55 * holdPower)
            if (pull > 0) {
                for (j in 0..6) {
                    val point = center.add(direction.scale(length * (0.5 + 0.1 * j) * pull))
                    square(p, point, right, up, (0.12 - j * 0.012) * (1.0 + 0.45 * holdPower) * pull, if (j < 3) LILAC else PLUM)
                }
            }
            // Loose fragments lag behind the core and are the last things pulled inward.
            val lag = 1 - age / 14
            val point = at.add(direction.scale(length * lag)).add(b.scale(0.18 * lag))
            square(p, point, right, up, 0.085 * (1.0 + 0.4 * holdPower) * lag, if (i % 3 == 0) LILAC else VIOLET)
        }
        if (pull > 0) sphere(p, center, right, up, radius, age)
    }

    /** Three moving lobes around a near-black center. Merge pixels into runs to keep the vertex count down. */
    private fun sphere(p: Painter, center: Vec3, right: Vec3, up: Vec3, radius: Double, age: Double) {
        if (p.near(center, radius + 0.25)) return
        val step = radius / 9.5
        for (y in -9..9) {
            var start = -9
            var color = 0
            for (x in -9..10) {
                val d = hypot(x.toDouble(), y.toDouble()) / 9.5
                val band = d + 0.12 * sin(3 * atan2(y.toDouble(), x.toDouble()) + 7 * d - age * 0.45)
                val next = when {
                    d >= 1 -> 0
                    band < 0.49 -> INK
                    band < 0.67 -> PLUM
                    band < 0.85 -> VIOLET
                    else -> LILAC
                }
                if (next != color) {
                    if (color != 0) {
                        val corner = center.add(right.scale((start - 0.5) * step)).add(up.scale((y - 0.5) * step))
                        val end = corner.add(right.scale((x - start) * step))
                        p.quad(corner, end, end.add(up.scale(step)), corner.add(up.scale(step)), color, 1.0)
                    }
                    color = next
                    start = x
                }
            }
        }
    }

    private fun square(p: Painter, at: Vec3, a: Vec3, b: Vec3, size: Double, color: Int, opacity: Double = 1.0) {
        if (p.near(at, 0.55)) return
        val x = a.scale(size)
        val y = b.scale(size)
        p.quad(at.subtract(x).subtract(y), at.add(x).subtract(y), at.add(x).add(y), at.subtract(x).add(y), color, opacity)
    }

    companion object {
        private const val INK = 0x10051F
        private const val PLUM = 0x3D1662
        private const val VIOLET = 0x8931DC
        private const val LILAC = 0xDECDFF
    }
}
