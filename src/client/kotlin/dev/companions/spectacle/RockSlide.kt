package dev.companions.spectacle

import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.clipBlock
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.sin

/** The first drop leads Cobblemon's later shower. All geometry is local to the renderer. */
object RockSlide {
    private const val IMPACT = 21 // official start move=rockslide impact=21 (Cobblemon 1.8.4)
    private val slides = ArrayDeque<Slide>()

    @JvmStatic
    fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (frame.moveId != "rockslide" || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val world = ctx.client().level ?: return@registerGlobalReceiver
            val slide = slides.find { it.world === world && it.frame.action == frame.action }
            if (slide != null) slide.update(frame)
            else if (!frame.canceled && (frame.phase == Phase.CHARGE || frame.contact || (frame.phase == Phase.AIM && frame.power > 0f))) {
                slides += Slide(world, frame).also { it.update(frame) }
                if (slides.size > 8) slides.removeFirst()
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            slides.forEach { if (it.world === mc.level) it.listen() }
            slides.removeIf { it.world !== mc.level || it.over() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (slides.isEmpty()) return@draw
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val eye = ctx.camera().position
            val visible = slides.filter { it.world === ctx.world() && it.frame.end.distanceToSqr(eye) < 48 * 48 }
            Painter.marks(ctx, false) { for (s in visible) s.rocks(this, eye, now) }
            Painter.sprites(ctx, Sprite.PUFF) { for (s in visible) s.dust(this, now) }
        }
    }

    private val baseDelays = listOf(0, 4, 8, 13, 18)
    private val extraDelays = listOf(2, 6, 11, 15)
    private const val BOULDER_DELAY = 20

    // Cobblemon has no sound for Rock Slide. The first rock borrows Rock Throw and the others the hit of the Rock type.
    private fun sound(name: String) = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("cobblemon", name))
    private val firstRock = sound("move.rockthrow.target")
    private val otherRock = sound("impact.rock")

    private class Slide(val world: ClientLevel, var frame: CastFrame) {
        private val createdAt = Stage.now
        private var chargeBorn: Double? = if (frame.phase == Phase.AIM) null else Stage.now - frame.phaseAge
        private var holdPower = frame.power.toDouble().coerceIn(0.0, 1.0)
        private var hit: Double? = null
        private var stopped = false
        private var heard = 0
        private var drops = emptyList<Drop>()

        private fun actor() = (world.getEntity(frame.actorId) as? LivingEntity)?.takeIf {
            it.uuid == frame.actorUuid && it.isAlive && !it.isRemoved && !it.isInvisible
        }

        private fun lifeTicks(): Int = if (holdPower > 0.0) 72 + (24 * holdPower).toInt() else 72

        private fun buildDrops(source: LivingEntity): List<Drop> {
            val power = holdPower
            if (power <= 0.0) {
                return baseDelays.mapIndexed { i, delay -> Drop(source, frame, i, delay, 0.0, false) }
            }
            val extraCount = (power * extraDelays.size).toInt().coerceIn(0, extraDelays.size)
            val all = buildList {
                baseDelays.forEachIndexed { i, delay -> add(delay to false) }
                for (i in 0 until extraCount) add(extraDelays[i] to false)
                if (power >= 0.25) add(BOULDER_DELAY to true)
            }.sortedWith(compareBy({ it.first }, { if (it.second) 1 else 0 }))
            return all.mapIndexed { i, (delay, boulder) -> Drop(source, frame, i, delay, power, boulder) }
        }

        fun update(next: CastFrame) {
            if (next.totalAge < frame.totalAge || next.actorUuid != frame.actorUuid || stopped) return
            if (hit != null) return // Confirmed debris settles independently of recall or DONE.
            if (next.canceled || next.phase == Phase.DONE) {
                stopped = true
                return
            }
            if (next.phase != Phase.FIRE) {
                val p = next.power.toDouble().coerceIn(0.0, 1.0)
                if (p > holdPower) holdPower = p
            }
            if (chargeBorn == null && (next.phase == Phase.CHARGE || next.contact || next.phase == Phase.FIRE)) {
                chargeBorn = Stage.now - next.phaseAge
            }
            frame = next
            val source = actor() ?: return
            if (chargeBorn != null) {
                drops = buildDrops(source)
            }
            if (next.contact && next.phase == Phase.FIRE) {
                hit = Stage.now
                Stage.shake(next.end, 0.57 * (1.0 + 0.7 * holdPower), 6.0 + 3.0 * holdPower)
            }
        }

        fun listen() {
            val age = Stage.now - (hit ?: return)
            while (heard < drops.size && age >= drops[heard].delay) {
                val drop = drops[heard]
                val at = drop.at
                val boulder = drop.boulder
                val pitch = when {
                    boulder -> 0.62f
                    heard == 0 -> 0.8f
                    else -> 0.9f + heard * 0.045f
                }
                val volume = if (boulder || heard == 0) 1f else (0.75f + 0.15f * holdPower.toFloat()).coerceAtMost(1f)
                world.playLocalSound(at.x, at.y, at.z, if (boulder || heard == 0) firstRock else otherRock,
                    SoundSource.NEUTRAL, volume, pitch, false)
                if (boulder) Stage.shake(at, 0.48 * holdPower, 5.0)
                heard++
            }
        }

        fun over(): Boolean = hit?.let { Stage.now - it > lifeTicks() }
            ?: (stopped || actor() == null || (chargeBorn?.let { Stage.now - it > 40 } ?: (Stage.now - createdAt > 180)))

        fun rocks(p: Painter, eye: Vec3, now: Double) {
            if (over()) return
            val born = chargeBorn
            if (born == null) {
                // Holding G: small chipped pebbles tremble and hover slightly around the target spot.
                if (holdPower <= 0.0 || frame.hitNormal.y < 0) return
                val holdAge = now - createdAt
                val count = 2 + (holdPower * 4.0).toInt()
                val (u, v) = Painter.basis(frame.hitNormal)
                for (i in 0 until count) {
                    val a = i * (2.0 * Math.PI / count) + holdAge * (0.04 + 0.03 * holdPower)
                    val spread = 0.55 + 0.55 * holdPower
                    val bob = 0.14 + 0.22 * holdPower + 0.06 * sin(holdAge * 0.45 + i * 1.7)
                    val chip = frame.end.add(u.scale(cos(a) * spread)).add(v.scale(sin(a) * spread)).add(0.0, bob, 0.0)
                    stone(p, eye, chip, 0.08 + 0.10 * holdPower, holdAge * 0.18 + i, 0.92)
                }
                return
            }
            // Hold just above the surface if confirmation is delayed. Never predict a collision.
            val age = hit?.let { now - it } ?: minOf(-0.25, now - born - IMPACT)
            for (drop in drops.sortedByDescending { it.at.distanceToSqr(eye) }) drop.draw(p, eye, age)
        }

        fun dust(p: Painter, now: Double) {
            val h = hit
            if (h == null) {
                // Subtle dust trembling from the ground while G is held.
                if (chargeBorn != null || holdPower <= 0.0 || frame.hitNormal.y < 0 || frame.hitNormal.lengthSqr() < 0.01) return
                val holdAge = now - createdAt
                val (u, v) = Painter.basis(frame.hitNormal)
                val wisps = 4 + (holdPower * 6.0).toInt()
                for (i in 0 until wisps) {
                    val f = (holdAge * 0.09 + i * 0.37) % 1.0
                    val a = i * 2.4 + holdAge * 0.05
                    val spread = 0.35 + f * (0.75 + 0.65 * holdPower)
                    val pt = frame.end.add(u.scale(cos(a) * spread)).add(v.scale(sin(a) * spread))
                        .add(frame.hitNormal.scale(0.08 + f * (0.35 + 0.25 * holdPower)))
                    p.sprite(Sprite.PUFF, pt, (0.12 + 0.14 * holdPower) * (1.0 - f * 0.45), 0.35 + f * 0.55, i,
                        if (i % 3 == 0) 0xC1946C else 0xE5C39C)
                }
                return
            }
            val age = now - h
            for (drop in drops) drop.dust(p, age)
        }
    }

    private class Drop(
        actor: LivingEntity,
        frame: CastFrame,
        val index: Int,
        val delay: Int,
        private val power: Double,
        val boulder: Boolean,
    ) {
        private val baseRadius = when {
            boulder -> 0.68 + 0.34 * power
            index == 0 -> 0.61 * (1.0 + 0.42 * power)
            else -> 0.42 * (1.0 + 0.42 * power)
        }
        private val radius = baseRadius * actor.moveScale()
        private val angle = index * 2.4
        private val radial = Vec3(cos(angle), 0.0, sin(angle))
        private val normal = frame.hitNormal
        private val wall = normal.y == 0.0
        private val across = if (wall) normal.cross(Vec3(0.0, 1.0, 0.0)).scale(sin(angle)) else radial
        private val ringDist = when {
            boulder -> 0.12
            index == 0 -> 0.0
            else -> 0.86 * (1.0 + 0.32 * power)
        }
        val at = frame.end.add(across.scale(ringDist))
        private val seat = at.add(normal.scale(radius))
        private val clearance = (clipBlock(actor, seat, seat.add(0.0, 4.7 + (if (boulder) 1.5 else 0.0), 0.0)).location.y - seat.y - radius)
            .coerceIn(0.0, 4.0 + if (boulder) 1.4 else 0.0)
        private val drift = if (wall) normal else radial
        private val landing = seat.add(drift.scale(if (boulder) 0.32 else 0.48))
        private val floor = clipBlock(actor, landing, landing.add(0.0, -6.0, 0.0))
        private val fadeStart = 64 + index * 2 + (if (power > 0.0) (24 * power).toInt() else 0)

        fun draw(p: Painter, eye: Vec3, time: Double) {
            val age = time - delay
            if (age < -10 || normal.y < 0) return
            val t = (age / (if (boulder) 10 else 8)).coerceIn(0.0, 1.0)
            val fade = ((fadeStart - time) / 15).coerceIn(0.0, 1.0)
            if (fade <= 0 || (t == 1.0 && floor.type == HitResult.Type.MISS)) return
            val settle = if (boulder) 0.58 else 0.72
            val size = radius * ((age + 10) / 2).coerceIn(0.0, 1.0) * (1 - settle * t)
            val center = if (age < 0) {
                val fall = 1 + age / 10
                seat.add(0.0, clearance * (1 - fall * fall), 0.0)
            } else {
                val descent = (floor.location.y - seat.y + size) * t * t
                val bounce = if (boulder) 1.25 else 1.7
                seat.add(drift.scale((if (boulder) 0.32 else 0.48) * t)).add(0.0, bounce * t * (1 - t) + descent, 0.0)
            }
            stone(p, eye, center, size, angle + minOf(age, if (boulder) 10.0 else 8.0) * (if (boulder) 0.12 else 0.17), fade)
        }

        fun dust(p: Painter, time: Double) {
            val (u, v) = Painter.basis(normal)
            val count = 10 + (power * 6.0).toInt() + if (boulder) 4 else 0
            val spreadScale = 1.0 + 0.35 * power + if (boulder) 0.25 else 0.0
            val puffScale = 1.0 + 0.32 * power + if (boulder) 0.22 else 0.0
            for (i in 0..count) {
                val t = (time - delay - i % 3) / (if (boulder) 18 else 15)
                if (t !in 0.0..1.0) continue
                val a = i * 2.4 + angle
                val spread = radius * (0.5 + 2.3 * t * (2 - t)) * spreadScale
                val point = at.add(u.scale(cos(a) * spread)).add(v.scale(sin(a) * spread))
                    .add(normal.scale(0.18 + t * 0.35)).add(0.0, t * t * 0.56, 0.0)
                p.sprite(Sprite.PUFF, point, radius * (0.52 + t * 0.65) * puffScale, 0.21 + t * 0.78, i,
                    if (i % 3 == 0) 0xC1946C else 0xE5C39C)
            }
        }
    }

    // Three bands around a chipped eight-sided stone. Cull the back faces before drawing.
    private fun stone(p: Painter, eye: Vec3, center: Vec3, size: Double, spin: Double, fade: Double) {
        if (size < 0.01 || p.near(center, size)) return
        fun ring(y: Double, scale: Double) = Array(8) { i ->
            val a = (i + 0.5) * Math.PI / 4
            val r = size * scale * if (i == 3) 0.85 else 1.0
            center.add(Vec3(cos(a) * r, y * size, sin(a) * r)
                .xRot(spin.toFloat()).yRot((spin * 0.7).toFloat()))
        }
        val rings = listOf(ring(-0.86, 0.61), ring(-0.42, 1.0), ring(0.48, 0.96), ring(0.86, 0.67))
        fun face(a: Vec3, b: Vec3, c: Vec3, d: Vec3, band: Int) {
            val n = b.subtract(a).cross(c.subtract(a)).normalize()
            if (n.dot(eye.subtract(a)) <= 0) return
            val light = n.y - n.x * 0.36 + n.z * 0.25
            val color = when {
                light > 0.75 -> 0xD6A16F
                light > 0.28 -> 0xAE724C
                light > -0.15 -> 0x885338
                light > -0.65 -> 0x603C31
                else -> 0x412A26
            }
            p.quad(a, b, c, d, if (band == 0 && light < 0.1) 0x4A3027 else color, fade)
        }
        for (i in 0..7) {
            val j = (i + 1) % 8
            for (k in 0..2) face(rings[k][i], rings[k+1][i], rings[k+1][j], rings[k][j], k)
        }
        for (i in 1..5 step 2) {
            val top = rings.last()
            val bottom = rings.first()
            face(top[0], top[i+2], top[i+1], top[i], 3)
            face(bottom[0], bottom[i], bottom[i+1], bottom[i+2], 0)
        }
    }
}
