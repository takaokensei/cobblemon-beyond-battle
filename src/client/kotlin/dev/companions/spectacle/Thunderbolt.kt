package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import dev.companions.clipBlock
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The official timeline still plays the pose, sounds and particles. Only server contact closes the circuit. */
internal class Thunderbolt(private val level: ClientLevel, private var frame: CastFrame) {
    private val playback = Playback()
    private val born = Stage.now - frame.phaseAge
    private val seed = frame.action.hashCode()
    private var strike: Double? = null
    private var firstPaint: Double? = null
    private var surface = false

    private var skyPaths = emptyList<List<Vec3>>()
    // Keep the small-body floor and scale broad or tall silhouettes past the old 1.4 cap.
    private val girth = actor()?.let {
        val width = it.bbWidth.toDouble()
        val original = (.85 + width * .25).coerceAtLeast(1.0)
        maxOf(original, width * .88, it.bbHeight * .73).coerceAtMost(2.6)
    }?.times(1 + .3 * frame.power) ?: 1.0

    private val normal get() = frame.hitNormal

    private fun actor() = (level.getEntity(frame.actorId) as? LivingEntity)?.takeIf {
        it.uuid == frame.actorUuid && it.isAlive && !it.isRemoved && !it.isInvisible
    }

    fun receive(next: CastFrame) {
        if (next.actorUuid != frame.actorUuid || next.actorId != frame.actorId || next.totalAge < frame.totalAge) return
        val contact = playback.update(next.phase, next.phaseAge, next.totalAge, next.canceled, next.contact)
        if (playback.ended) return
        frame = next
        if (contact) {
            val source = actor() ?: return
            if (source is PokemonEntity && source.pokemon.species.showdownId() == "zapdos") {
                skyPaths = List(3) { skyPath(source, it) }
            }
            strike = Stage.now
            surface = supported(frame.end)
            Stage.shake(frame.end, 0.9 + 0.3 * frame.power, 10.0 + 6 * frame.power)
            level.playLocalSound(frame.end.x, frame.end.y, frame.end.z, SoundEvents.LIGHTNING_BOLT_IMPACT,
                SoundSource.NEUTRAL, 0.8f, 1.15f, false)
            if (java.lang.Boolean.getBoolean("companions.trace")) {
                org.slf4j.LoggerFactory.getLogger("companions/client").info(
                    "FieldLab discharge action={} surface={}", frame.action, surface)
            }
        }
    }

    private fun supported(at: Vec3): Boolean {
        val block = BlockPos.containing(at.subtract(normal.scale(0.12)))
        return level.getBlockState(block).isSolidRender(level, block)
    }

    // A finished cast also sends a stop. Detach the short afterimage only if contact already happened.
    fun over(now: Double): Boolean {
        val hit = strike ?: return playback.ended || actor() == null || now - born > 55
        return now - hit >= (if (surface) 38 else 14) || (surface && !supported(frame.end))
    }

    // Charge sparks are self-lit. Only an actual strike should light the surrounding blocks.
    fun lights(add: (Vec3, Int) -> Unit) {
        val age = Stage.now - (strike ?: return)
        if (age >= 16) return
        val light = (18 - age).toInt().coerceAtMost(15)
        add(frame.end.add(normal.scale(0.1)), light)
        if (age < DISCHARGE) actor()?.let { add(it.eyePosition, light) }
    }

    // Resolve the moving locator after the entity renders, including between ticks.
    private fun origin(actor: LivingEntity): Vec3 {
        val pose = (actor as? PokemonEntity)?.delegate as? PosableState
        return pose?.locatorStates?.let { it["special"] ?: it["mouth"] }?.getOrigin()
            ?.takeIf { it.distanceToSqr(actor.eyePosition) < 4.5 }
            ?: actor.eyePosition.add(actor.lookAngle.scale(0.18))
    }

    /** Pikachu and its relatives have one locator on each cheek. Other bodies spark beside the mouth. */
    private fun cheeks(actor: LivingEntity, start: Vec3, side: Vec3): List<Vec3> {
        val states = ((actor as? PokemonEntity)?.delegate as? PosableState)?.locatorStates
        val own = listOf("special2", "special1").mapNotNull { states?.get(it)?.getOrigin() }
            .filter { it.distanceToSqr(actor.eyePosition) < 4.5 }
        if (own.size == 2) return own
        val reach = actor.bbWidth.toDouble().coerceIn(0.48, 1.1) * 0.32
        return listOf(start.subtract(side.scale(reach)), start.add(side.scale(reach)))
    }

    fun paint(p: Painter, time: Double) {
        if (!p.near(frame.end, 64.0)) return
        val age = strike?.let { time - it }
        if (!playback.ended && (age == null || age < DISCHARGE)) actor()?.let { actor ->
            val start = origin(actor)
            val axis = frame.end.subtract(start)
            if (axis.length() !in 0.2..48.0) return@let
            val (side, up) = Painter.basis(axis.normalize())
            if (age == null) {
                // Thin and brief at first, then longer. The body tells this part, so nothing may cover it.
                val charge = time - born
                if (actor is PokemonEntity && actor.pokemon.species.showdownId() == "zapdos") {
                    wingCharge(p, actor, charge)
                }
                val size = actor.bbWidth.toDouble().coerceIn(0.48, 1.1)
                val random = Random(seed + charge.toInt() / 2)
                for ((i, cheek) in cheeks(actor, start, side).withIndex()) {
                    val sign = i * 2 - 1
                    if (random.nextDouble() > 0.35 + charge / 24) continue
                    val reach = size * random.nextDouble(0.34, 0.7) * (charge / 24).coerceIn(0.3, 1.0)
                    val out = side.scale(sign * reach)
                    val lift = up.scale(reach * random.nextDouble(-0.65, 0.95))
                    Arcs.stroke(p, listOf(cheek, cheek.add(out.scale(0.55)).add(lift),
                        cheek.add(out.scale(0.4)).add(lift).add(0.0, -0.12, 0.0), cheek.add(out)), 0.011)
                }
                Arcs.crackle(p, actor, seed, charge, ((charge - 6) / 18).coerceIn(0.0, 1.0) * (1 + 0.6 * frame.power))
            } else {
                if (actor is PokemonEntity && skyPaths.isNotEmpty()) storm(p, actor, age)
                discharge(p, start, axis, side, up, age)
                Arcs.burst(p, actor, seed, age, 1 - age / DISCHARGE, girth, 1 + 0.6 * frame.power)
            }
        }
        if (age != null) impact(p, age)
    }

    // The ground pose hides the open wing mesh (including both locators).
    // Use the outer quills measured in the Blender clip when the locators collapse.
    private fun wings(actor: PokemonEntity, elapsed: Double): List<Vec3> {
        val states = (actor.delegate as? PosableState)?.locatorStates
        val left = states?.get("wing2")?.getOrigin()
        val right = states?.get("wing")?.getOrigin()
        val height = actor.bbHeight.toDouble()
        val center = actor.position().add(0.0, height * .62, 0.0)
        if (!actor.onGround() && left != null && right != null &&
            left.distanceTo(right) > height * .45 && left.distanceTo(center) < height * 2 &&
            right.distanceTo(center) < height * 2) return listOf(left, right)

        val forward = Vec3.directionFromRotation(0f, actor.yBodyRot)
        val side = Vec3(-forward.z, 0.0, forward.x)
        val open = ((elapsed - 22) / 4).coerceIn(0.0, 1.0)
        val reach = height * (.43 + .74 * open)
        val base = center.subtract(forward.scale(height * (.18 + .52 * open)))
            .add(0.0, height * (.62 * open - .05), 0.0)
        return listOf(base.add(side.scale(reach)), base.subtract(side.scale(reach)))
    }

    private fun wingCharge(p: Painter, actor: PokemonEntity, elapsed: Double) {
        val growth = (elapsed / 26).coerceIn(0.0, 1.0)
        val random = Random(seed + elapsed.toInt() / 2)
        for (wing in wings(actor, elapsed)) {
            val out = wing.subtract(actor.position()).multiply(1.0, 0.0, 1.0).normalize()
            val tip = wing.add(out.scale(.2 + growth * random.nextDouble(.35, .95)))
                .add(0.0, growth * random.nextDouble(.6, 1.7), 0.0)
            Arcs.bolt(p, random, wing, tip, .4 * growth, .012 + .028 * growth, 6)
        }
    }

    // Build each return stroke once, only on confirmed contact. Trace up from
    // the exposed face so a low ceiling or overhang stops the bolt.
    private fun skyPath(actor: PokemonEntity, pulse: Int): List<Vec3> {
        val random = Random(seed + 307 * pulse)
        val base = frame.end.add(normal.scale(.09))
        val path = mutableListOf(base)
        for (i in 1..12) {
            val spread = .38 + i * .083
            val offset = Vec3(random.nextDouble(-spread, spread), i * 1.25, random.nextDouble(-spread, spread))
            val point = base.add(offset).add(normal.scale((-offset.dot(normal)).coerceAtLeast(0.0)))
            val hit = clipBlock(actor, path.last(), point)
            if (hit.type == HitResult.Type.BLOCK) break
            path += point
        }
        return path.asReversed()
    }

    private fun storm(p: Painter, actor: PokemonEntity, age: Double) {
        val pulse = age.toInt() / 4
        val phase = age - pulse * 4
        val strength = (1 - .8 * age / DISCHARGE) * (1 - phase * .17)
        val random = Random(seed + 101 * pulse)
        val width = .077 * girth * strength
        val sky = skyPaths.getOrNull(pulse) ?: return
        if (sky.size >= 3) Arcs.stroke(p, sky, width * 1.55, 0xFFFFFF)
        for ((i, wing) in wings(actor, 26 + age).withIndex()) {
            val elbow = wing.lerp(frame.end, .42).add(0.0, .85 + .65 * ((pulse + i) % 2), 0.0)
            Arcs.bolt(p, random, wing, elbow, .48, width, 6)
            Arcs.bolt(p, random, elbow, frame.end, .63, width * .95, 8)
        }
    }

    /** Keep the forks still for two ticks, then take a different path on the next pulse. */
    private fun discharge(p: Painter, start: Vec3, axis: Vec3, side: Vec3, up: Vec3, age: Double) {
        val random = Random(seed + age.toInt() / 2)
        val length = axis.length()
        val span = (length * 0.11).coerceIn(0.3, 1.1) * (1 + 0.3 * frame.power)
        // It lands at full strength, strikes twice more and thins out as the body drops.
        val width = when {
            age < 2 -> 0.2
            age in 4.0..6.0 -> 0.16
            age in 8.0..9.0 -> 0.11
            else -> 0.085
        } * girth
        fun outside(q: Vec3): Vec3 {
            if (!surface) return q
            return q.add(normal.scale((0.08 - q.subtract(frame.end).dot(normal)).coerceAtLeast(0.0)))
        }
        // The current winds around the trunk before it closes on the same point.
        // A held charge adds strands instead of one fat beam, so the lightning keeps its shape.
        val strands = 3 + (4 * frame.power).toInt()
        for (strand in 0 until strands) {
            val path = mutableListOf(start)
            for (i in 1..9) {
                val t = i / 10.0
                val angle = strand * 2 * PI / strands + t * 5 + age.toInt() / 2
                val wide = span * (0.7 + random.nextDouble(0.9)) * (1 + 0.5 * frame.power) * sin(t * PI)
                path += outside(start.add(axis.scale(t + random.nextDouble(-0.03, 0.03)))
                    .add(side.scale(cos(angle) * wide)).add(up.scale(sin(angle) * wide)))
            }
            path += frame.end
            Arcs.stroke(p, path, width * 0.2)
        }
        val trunk = mutableListOf(start)
        for (i in 1..7) {
            val turn = if (i % 2 == 0) 1 else -1
            val offset = side.scale(random.nextDouble(-span, span) * 0.6).add(up.scale(turn * random.nextDouble(0.3, 0.85) * span))
            val elbow = outside(start.add(axis.scale(i / 8.0)).add(offset))
            trunk += elbow
            trunk += outside(elbow.subtract(axis.scale(0.025)).add(up.scale(random.nextDouble(-span, span) * 0.55)))
            if (i < 7) {
                // Low shots fork upwards instead of flattening all the branches against the grass.
                val sign = if (i % 3 == 0 && normal.y == 0.0) -1 else 1
                val fork = side.scale(random.nextDouble(-1.6, 1.6) * span).add(up.scale(sign * span * random.nextDouble(1.2, 2.9)))
                val tip = outside(elbow.add(axis.scale(0.15)).add(fork))
                Arcs.stroke(p, listOf(elbow, outside(elbow.add(fork.scale(0.48)).add(axis.scale(0.026))),
                    outside(tip.subtract(fork.scale(0.54)).subtract(axis.scale(0.046))), tip), width * 0.42, tip = 0.15)
            }
        }
        trunk += frame.end
        Arcs.stroke(p, trunk, width)
    }

    private fun impact(p: Painter, age: Double) {
        // One tick of white at the point of contact, independent of the viewer's frame rate.
        if (firstPaint == null) firstPaint = Stage.now
        val flash = firstPaint == Stage.now && age < 3.0
        val at = frame.end.add(normal.scale(if (surface) 0.055 else 0.0))
        val (u, v) = Painter.basis(normal)
        if (age < 11) {
            val random = Random(seed)
            repeat(18) { i ->
                val angle = i * PI / 9
                val lift = random.nextDouble(if (surface) 0.1 else -1.0, 1.3)
                val ray = u.scale(cos(angle)).add(v.scale(sin(angle))).add(normal.scale(lift))
                    .normalize().scale(random.nextDouble(1.3, 3.6) * (1 + 0.35 * frame.power))
                val inner = if (flash) 0.0 else age / 11
                // A crooked ray that gets thinner towards its tip, never a straight bar.
                val bend = u.scale(random.nextDouble(-0.38, 0.38)).add(v.scale(random.nextDouble(-0.38, 0.38)))
                val elbow = at.add(ray.scale(0.42 + inner * 0.55)).add(bend)
                val thick = (if (flash) 0.105 else 0.075 * (1 - inner * 0.75)) * girth
                Arcs.stroke(p, listOf(at.add(ray.scale(inner)), elbow), thick, 0xFFFFFF)
                Arcs.stroke(p, listOf(elbow, at.add(ray.scale(0.85 + inner * 0.22))), thick * 0.7, 0xFFFFFF, tip = 0.25)
            }
            if (flash) p.pixel(at, 0.5 * girth, 0xFFFFFF)
        }
        if (age < 3) return
        val random = Random(seed + age.toInt() / 3)
        val left = 1 - age / (if (surface) 38 else 14)
        if (left <= 0) return
        repeat(ceil(left * 11).toInt()) {
            val angle = random.nextDouble(2 * PI)
            val along = u.scale(cos(angle)).add(v.scale(sin(angle)))
            val step = along.scale(random.nextDouble(0.8, 2.2) * left)
            val a = at.add(along.scale(random.nextDouble(0.0, 1.8)))
            val b = a.add(step)
            if (surface && (!supported(a) || !supported(b))) return@repeat
            val jump = normal.scale(left * random.nextDouble(0.35, 1.1))
            Arcs.stroke(p, listOf(a, a.lerp(b, 0.35).add(jump), a.lerp(b, 0.61).add(jump.scale(0.4)),
                a.lerp(b, 0.78).add(jump.scale(0.65)), b), (0.016 + 0.03 * left) * girth, tip = 0.3)
        }
    }

    fun sparks(p: Painter, time: Double) {
        if (!p.near(frame.end, 64.0)) return
        val hit = strike
        if (hit == null) {
            if (playback.ended) return
            val actor = actor() ?: return
            val start = origin(actor)
            val side = Painter.basis(frame.end.subtract(start).normalize()).first
            for ((i, cheek) in cheeks(actor, start, side).withIndex()) {
                p.sprite(Sprite.SPARK, cheek, 0.13, ((time - born + i * 2) % 6) / 6, i)
            }
        } else {
            val age = time - hit
            if (age >= 14) return
            val (u, v) = Painter.basis(normal)
            repeat(9) { i ->
                val angle = i * 2 * PI / 9
                val drift = u.scale(cos(angle)).add(v.scale(sin(angle))).scale(0.4 + age * (0.13 + i % 3 * 0.05))
                val point = frame.end.add(drift).add(normal.scale(if (surface) 0.4 + i % 3 * 0.35 else (i - 4) * 0.27))
                p.sprite(Sprite.SPARK, point, 0.55, age / 14, i)
            }
        }
    }

    private companion object {
        /** Ticks that the bolt stays up. Pikachu hangs in the air for as long. */
        const val DISCHARGE = 11.0
    }
}

/** Jagged lightning around a body, shared by the bolt and the wait before it. */
internal object Arcs {
    /** Arcs run away over the ground around the feet, further and further. They stay low, so the body stays in view. */
    fun crackle(p: Painter, actor: LivingEntity, seed: Int, age: Double, grow: Double) {
        if (grow == 0.0) return
        val random = Random(seed + 7 + age.toInt() / 2)
        val feet = actor.position().add(0.0, 0.05, 0.0)
        repeat(2 + (grow * 5).toInt()) {
            val angle = random.nextDouble(2 * PI)
            val out = Vec3(cos(angle), 0.0, sin(angle))
            val from = feet.add(out.scale(actor.bbWidth * 0.6 + 0.15))
            bolt(p, random, from, from.add(out.scale(0.4 + grow * random.nextDouble(0.5, 1.7))), 0.2, 0.013 + 0.011 * grow, 6)
        }
    }

    /** What the body cannot hold in leaps up and out of it. The arcs start beside the body and never cross it. */
    fun burst(p: Painter, actor: LivingEntity, seed: Int, age: Double, left: Double, girth: Double, reach: Double) {
        val random = Random(seed + 13 + age.toInt() / 2)
        val middle = actor.position().add(0.0, actor.bbHeight * 0.6, 0.0)
        repeat(8 + (left * 11).toInt()) { i ->
            val angle = i * 2.4 + random.nextDouble(-0.4, 0.4)
            val out = Vec3(cos(angle), random.nextDouble(0.1, 1.5), sin(angle)).normalize()
            // Nothing comes towards the viewer, or it would cover the body.
            if (out.dot(p.eye.subtract(middle).normalize()) > 0.35) return@repeat
            val from = middle.add(out.scale(0.35 + actor.bbWidth * 0.5))
            val to = from.add(out.scale(random.nextDouble(1.1, 3.4) * (0.45 + 0.55 * left) * reach))
            bolt(p, random, from, to, 0.4, (0.016 + 0.024 * left) * girth, 8)
        }
    }

    /** One jagged line that ends in a point. Each elbow turns back on the last one, as real lightning does. */
    fun bolt(p: Painter, random: Random, from: Vec3, to: Vec3, span: Double, width: Double, elbows: Int) {
        val axis = to.subtract(from)
        val (side, up) = Painter.basis(axis.normalize())
        val path = mutableListOf(from)
        for (i in 1 until elbows) {
            val sign = if (i % 2 == 0) 1 else -1
            path += from.add(axis.scale((i + random.nextDouble(-0.35, 0.35)) / elbows))
                .add(side.scale(sign * span * random.nextDouble(0.25, 0.75))).add(up.scale(random.nextDouble(-span, span) * 0.6))
        }
        path += to
        stroke(p, path, width, tip = 0.2)
    }

    /** Stamp the whole gold edge, then the core, so adjoining pixels never cut holes in the line. [tip] is the share of the width left at the end. */
    fun stroke(p: Painter, path: List<Vec3>, radius: Double, core: Int = 0xFFFBD2, tip: Double = 1.0) {
        val parts = path.size - 1
        for (layer in 0..1) {
            val edge = layer == 0
            for (i in 1..parts) {
                val a = path[i - 1]
                val b = path[i]
                fun size(t: Double) = radius * (1 - (1 - tip) * (i - 1 + t) / parts)
                val steps = ceil(a.distanceTo(b) / size(1.0)).toInt().coerceIn(1, 80)
                for (j in 0..steps) {
                    val t = j.toDouble() / steps
                    p.pixel(a.lerp(b, t), if (edge) size(t) * 1.65 else size(t), if (edge) 0xFFCA22 else core)
                }
            }
        }
    }
}
