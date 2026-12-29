package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import dev.companions.CastFrame
import dev.companions.Phase
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signature visual effect for Sludge Bomb.
 * The body animation (`animation.companions_muk.sludgebomb`) is played and canceled automatically
 * by [dev.companions.AttackMotion]; this class only draws and plays local impact sound.
 * Timed to the measured `official start move=sludgebomb impact=43 end=57` log line.
 */
object SludgeBomb {
    // Cobblemon 1.8.4 sprite textures read directly from the installed mod, never copied.
    private val BLOB = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/moves/sludgebomb.png")
    private val SPLASH = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/goo/sludgesplash.png")
    private val OOZE = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/goo/ooze.png")
    private val BUBBLE = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/bubble/poisonbubble.png")
    private val IMPACT = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/impact/impact_poison.png")

    // Measured ticks from `FieldLab official start move=sludgebomb impact=43 end=57`.
    private const val LAUNCH_TICK = 25.0   // 1.25 s (matches sludgebomb.json animation delay)
    private const val IMPACT_TICK = 43.0   // 2.15 s (official impact tick)
    private const val FLIGHT_TICKS = IMPACT_TICK - LAUNCH_TICK
    private const val STAIN_TICKS = 68.0   // ~3.4 s fade after splat

    private const val DARK = 0x1D0726
    private const val PLUM = 0x3A134C
    private const val VIOLET = 0x5E2078
    private const val BRIGHT = 0x8A3AB0

    private val casts = linkedMapOf<UUID, Cast>()
    private var level: ClientLevel? = null

    @JvmStatic
    fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, context ->
            previous?.receive(frame, context)
            if (frame.moveId != "sludgebomb") return@registerGlobalReceiver
            val world = context.client().level ?: return@registerGlobalReceiver
            if (world !== level) {
                casts.clear()
                level = world
            }
            if (!frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val existing = casts[frame.action]
            if (existing != null) {
                existing.update(frame)
            } else if (!frame.canceled && (frame.phase == Phase.AIM || frame.phase == Phase.CHARGE || frame.phase == Phase.FIRE)) {
                casts[frame.action] = Cast(world, frame)
                if (casts.size > 6) casts.remove(casts.keys.first())
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (mc.level !== level) {
                casts.clear()
                level = mc.level
            }
            if (mc.isPaused) return@register
            casts.values.removeIf { !it.tick() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (casts.isEmpty()) return@draw
            val time = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val eye = ctx.camera().position
            val active = casts.values.filter { it.world === ctx.world() && eye.distanceToSqr(it.frame.end) < 64.0 * 64.0 }
            if (active.isEmpty()) return@draw

            // 1. Surface stains, wall runoff streaks, and floor puddles (visual only, zero block changes).
            Painter.marks(ctx, light = false) {
                active.forEach { it.paintStain(this, time) }
            }
            // 2. Hard-pixel Cobblemon sprites (solid depth-writing quads, no soft glow).
            drawStrip(ctx, BLOB, 1, vertical = false) { put -> active.forEach { it.paintBlob(time, put) } }
            drawStrip(ctx, SPLASH, 7, vertical = true) { put -> active.forEach { it.paintSplash(time, put) } }
            drawStrip(ctx, OOZE, 7, vertical = true) { put -> active.forEach { it.paintOoze(time, put) } }
            drawStrip(ctx, BUBBLE, 10, vertical = false) { put -> active.forEach { it.paintBubbles(time, put) } }
            drawStrip(ctx, IMPACT, 7, vertical = true) { put -> active.forEach { it.paintImpact(time, put) } }
        }
    }

    private class Streak(val offU: Double, val length: Double, val speed: Double, val width: Double, val color: Int)
    private class Lobe(val offU: Double, val offV: Double, val radius: Double, val color: Int)
    private class Drop(val dir: Vec3, val speed: Double, val gravity: Double, val size: Double, val color: Int)
    private class Bubble(val offU: Double, val offV: Double, val delay: Double, val life: Double, val size: Double)

    private class Cast(val world: ClientLevel, var frame: CastFrame) {
        private val bodyScale = actor().moveScale()
        private val createdAt = Stage.now
        private var startAt: Double? = null
        private var contactAt: Double? = null
        private var holdPower: Double = frame.power.toDouble().coerceIn(0.0, 1.0)
        private var builtPower: Double = -1.0
        private var lastOrigin: Vec3 = frame.end
        private var launchSounded = false
        private var splatSounded = false
        private val seed = (frame.action.mostSignificantBits xor frame.action.leastSignificantBits).toInt()
        private var normal = frame.hitNormal.let { if (it.lengthSqr() > 0.1) it.normalize() else Vec3(0.0, 1.0, 0.0) }
        private val isWall get() = abs(normal.y) < 0.5
        private var axes = Painter.basis(normal)
        private var streaks = emptyList<Streak>()
        private var lobes = emptyList<Lobe>()
        private var drops = emptyList<Drop>()
        private var bubbles = emptyList<Bubble>()

        init {
            rebuildGeometry(force = true)
        }

        private fun stainTicks(): Double = STAIN_TICKS + 36.0 * holdPower

        private fun rebuildGeometry(force: Boolean) {
            if (!force && abs(holdPower - builtPower) < 0.05) return
            builtPower = holdPower
            streaks = buildStreaks(holdPower)
            lobes = buildLobes(holdPower)
            drops = buildDrops(holdPower)
            bubbles = buildBubbles(holdPower)
        }

        private fun rand(idx: Int): Double {
            var x = seed xor (idx * 0x45D9F3B)
            x = ((x ushr 16) xor x) * 0x45D9F3B
            x = ((x ushr 16) xor x) * 0x45D9F3B
            x = (x ushr 16) xor x
            return (x and 0xFFFF).toDouble() / 65535.0
        }

        private fun isBackedByBlock(): Boolean {
            if (frame.hitNormal.lengthSqr() < 0.05) return false
            val behind = net.minecraft.core.BlockPos.containing(frame.end.subtract(normal.scale(0.12)))
            return !world.getBlockState(behind).getCollisionShape(world, behind).isEmpty
        }

        private fun isMobHit(): Boolean = !isBackedByBlock()

        private fun buildStreaks(power: Double): List<Streak> {
            val count = 7 + (4 * power).toInt()
            val scale = 1.0 + 0.55 * power
            return List(count) { i ->
                val center = (count - 1) / 2.0
                val u = (i - center) * (0.17 * (1.0 + 0.25 * power)) + (rand(i * 3) - 0.5) * 0.08
                val len = (0.55 + rand(i * 3 + 1) * 1.15) * scale
                val spd = (0.032 + rand(i * 3 + 2) * 0.038) * (1.0 + 0.28 * power)
                val w = (0.042 + rand(i * 5) * 0.032) * (1.0 + 0.35 * power)
                val col = if (i % 3 == 0) PLUM else if (i % 2 == 0) VIOLET else DARK
                Streak(u, len, spd, w, col)
            }
        }

        private fun buildLobes(power: Double): List<Lobe> {
            val count = 13 + (6 * power).toInt()
            val ring = (count - 1).coerceAtLeast(1)
            val spread = 1.0 + 0.58 * power
            val sizeScale = 1.0 + 0.52 * power
            return List(count) { i ->
                val a = i * (2.0 * PI / ring) + rand(20 + i) * 0.48
                val d = when {
                    i == 0 -> 0.0
                    i <= 5 -> (0.24 + rand(30 + i) * 0.28) * spread
                    else -> (0.48 + rand(30 + i) * 0.42) * spread
                }
                val r = when {
                    i == 0 -> 0.56 * sizeScale
                    i <= 5 -> (0.28 + rand(40 + i) * 0.16) * sizeScale
                    else -> (0.15 + rand(40 + i) * 0.18) * sizeScale
                }
                val col = when {
                    i == 0 -> PLUM
                    i % 4 == 0 -> DARK
                    i % 3 == 0 -> BRIGHT
                    else -> VIOLET
                }
                Lobe(cos(a) * d, sin(a) * d, r, col)
            }
        }

        private fun buildDrops(power: Double): List<Drop> {
            val count = 18 + (18 * power).toInt()
            val speedScale = 1.0 + 0.30 * power
            val sizeScale = 1.0 + 0.45 * power
            return List(count) { i ->
                val a = i * (2.0 * PI / count) + rand(60 + i) * 0.35
                val tang = axes.first.scale(cos(a)).add(axes.second.scale(sin(a)))
                val out = normal.scale(0.65 + rand(70 + i) * 0.6)
                val dir = tang.scale(0.7 + rand(80 + i) * 0.5).add(out).normalize()
                val spd = (0.12 + rand(90 + i) * 0.16) * speedScale
                val col = if (i % 3 == 0) BRIGHT else if (i % 2 == 0) VIOLET else PLUM
                Drop(dir, spd, 0.022 + rand(100 + i) * 0.012, (0.13 + rand(110 + i) * 0.09) * sizeScale, col)
            }
        }

        private fun buildBubbles(power: Double): List<Bubble> {
            val count = 7 + (7 * power).toInt()
            val spread = 1.15 * (1.0 + 0.52 * power)
            val sizeScale = 1.0 + 0.35 * power
            return List(count) { i ->
                val u = (rand(120 + i) - 0.5) * spread
                val v = (rand(130 + i) - 0.5) * (if (isWall) 0.8 * (1.0 + 0.52 * power) else spread)
                Bubble(
                    u,
                    v,
                    3.0 + rand(140 + i) * (28.0 + 26.0 * power),
                    15.0 + rand(150 + i) * (10.0 + 6.0 * power),
                    (0.16 + rand(160 + i) * 0.09) * sizeScale,
                )
            }
        }

        fun update(next: CastFrame) {
            val prevNormal = frame.hitNormal
            frame = next
            if (next.phase != Phase.FIRE && contactAt == null) {
                val p = next.power.toDouble().coerceIn(0.0, 1.0)
                if (p > holdPower) holdPower = p
            }
            val nextNormal = next.hitNormal.let { if (it.lengthSqr() > 0.1) it.normalize() else Vec3(0.0, 1.0, 0.0) }
            if (prevNormal.distanceToSqr(next.hitNormal) > 0.01) {
                normal = nextNormal
                axes = Painter.basis(normal)
                rebuildGeometry(force = true)
            } else if (contactAt == null) {
                rebuildGeometry(force = false)
            }
            actor()?.let { lastOrigin = computeOrigin(it) }
            if (next.phase == Phase.CHARGE && startAt == null && !next.canceled) {
                startAt = Stage.now - next.phaseAge
            }
            if (next.canceled) return
            if (next.contact && contactAt == null) {
                contactAt = Stage.now
                rebuildGeometry(force = false)
                Stage.shake(next.end, 0.34 * (1.0 + 0.85 * holdPower), 5.0 + 3.0 * holdPower)
                if (!splatSounded) {
                    splatSounded = true
                    world.playLocalSound(
                        next.end.x, next.end.y, next.end.z,
                        SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL,
                        (0.9f + 0.1f * holdPower.toFloat()).coerceAtMost(1f), 0.65f - 0.18f * holdPower.toFloat(), false,
                    )
                }
            }
        }

        fun tick(): Boolean {
            val actor = actor()
            if (actor != null) lastOrigin = computeOrigin(actor)
            if (frame.phase == Phase.CHARGE && startAt == null && !frame.canceled) {
                startAt = Stage.now - frame.phaseAge
            }
            val chargeAge = startAt?.let { Stage.now - it }
            if (!launchSounded && !frame.canceled && chargeAge != null && chargeAge >= LAUNCH_TICK) {
                launchSounded = true
                world.playLocalSound(
                    lastOrigin.x, lastOrigin.y, lastOrigin.z,
                    SoundEvents.SLIME_JUMP, SoundSource.NEUTRAL,
                    (0.75f + 0.15f * holdPower.toFloat()).coerceAtMost(1f), 0.6f - 0.14f * holdPower.toFloat(), false,
                )
            }
            if (frame.canceled && contactAt == null) return false
            contactAt?.let { if (Stage.now - it > stainTicks()) return false }
            if (startAt != null && contactAt == null && Stage.now - startAt!! > 110.0) return false
            if (startAt == null && Stage.now - createdAt > 180.0) return false
            return Stage.now - (startAt ?: createdAt) < 180.0
        }

        private fun actor(): PokemonEntity? {
            val e = world.getEntity(frame.actorId) as? PokemonEntity ?: return null
            return if (e.uuid == frame.actorUuid && e.isAlive && !e.isInvisible) e else null
        }

        private fun computeOrigin(a: PokemonEntity): Vec3 {
            val state = a.delegate as? PosableState
            val hand = state?.locatorStates?.get("hand_primary")?.getOrigin()
            val eye = state?.locatorStates?.get("eye_right")?.getOrigin()
            return hand ?: eye ?: a.position().add(0.0, a.bbHeight * 0.68, 0.0).add(a.lookAngle.scale(0.55))
        }

        private fun origin(): Vec3 = actor()?.let(::computeOrigin) ?: lastOrigin

        private fun blobPos(t: Double): Vec3 {
            val s = origin()
            val e = frame.end
            val arc = (1.15 + 0.45 * holdPower) * sin(t * PI)
            return Vec3(
                s.x + (e.x - s.x) * t,
                s.y + (e.y - s.y) * t + arc,
                s.z + (e.z - s.z) * t,
            )
        }

        fun paintBlob(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (frame.canceled || contactAt != null) return
            val s = startAt
            if (s == null) {
                // Holding G: heavy sludge ball swells visibly at the throwing hand before release.
                if (holdPower <= 0.0) return
                val holdAge = time - createdAt
                val wobble = (0.04 + 0.05 * holdPower) * sin(holdAge * 1.15)
                val r = bodyScale * (0.14 + 0.34 * holdPower)
                put(origin(), r + wobble, r - wobble * 0.85, 0.0, 0, 0xFFFFFF)
                return
            }
            val age = time - s
            if (holdPower > 0.0 && age in 0.0..<LAUNCH_TICK) {
                val grow = (age / LAUNCH_TICK).coerceIn(0.0, 1.0)
                val r = bodyScale * 0.38 * (1.0 + 0.78 * holdPower) * (0.72 + 0.28 * grow)
                val wobble = 0.07 * sin(age * 1.45)
                put(origin(), r + wobble, r - wobble * 0.85, 0.0, 0, 0xFFFFFF)
                return
            }
            if (age < LAUNCH_TICK || age > IMPACT_TICK + 2.0) return
            val t = ((age - LAUNCH_TICK) / FLIGHT_TICKS).coerceIn(0.0, 1.0)
            val at = blobPos(t)
            val scale = bodyScale * (1.0 + 0.78 * holdPower)
            val wobble = 0.10 * scale * sin(age * 1.45)
            // Thick deforming sludge blob (squashes/stretches dynamically in flight).
            put(at, 0.38 * scale + wobble, 0.38 * scale - wobble * 0.85, 0.0, 0, 0xFFFFFF)
        }

        fun paintSplash(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (!frame.canceled && contactAt == null) {
                val s = startAt ?: return
                val age = time - s
                if (age in LAUNCH_TICK..IMPACT_TICK) {
                    // Dripping globs trailing behind the heavy arcing bomb.
                    val nowT = ((age - LAUNCH_TICK) / FLIGHT_TICKS).coerceIn(0.0, 1.0)
                    val trailCount = 6 + (6 * holdPower).toInt()
                    val radiusScale = bodyScale * (1.0 + 0.55 * holdPower)
                    for (i in 1..trailCount) {
                        val lag = i * (0.33 / trailCount)
                        val t = nowT - lag
                        if (t <= 0.0) continue
                        val fall = lag * lag * 3.8
                        val p = blobPos(t).subtract(0.0, fall, 0.0)
                        val f = (i / (trailCount + 1.0)).coerceIn(0.0, 0.99)
                        val r = 0.16 * radiusScale * (1.0 - f * 0.45)
                        put(p, r, r, f, i and 3, if (i % 2 == 0) VIOLET else BRIGHT)
                    }
                }
            }
            val imp = contactAt?.let { time - it } ?: return
            val dropLife = 18.0 + 5.0 * holdPower
            if (imp !in 0.0..dropLife) return
            val f = (imp / dropLife).coerceIn(0.0, 0.99)
            for (d in drops) {
                val p = frame.end
                    .add(d.dir.scale(d.speed * imp * 4.2))
                    .subtract(0.0, 0.5 * d.gravity * imp * imp * 2.2, 0.0)
                val r = d.size * (1.0 - f * 0.55)
                put(p, r, r, f, 0, d.color)
            }
        }

        fun paintOoze(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (frame.canceled || contactAt != null) return
            val s = startAt
            if (s == null) {
                if (holdPower <= 0.0) return
                val holdAge = time - createdAt
                val base = origin()
                val count = 4 + (8 * holdPower).toInt()
                for (i in 0 until count) {
                    val phase = (holdAge * 0.09 + i * (1.0 / count)) % 1.0
                    val a = i * 2.4 + holdAge * 0.14
                    val spread = (1.0 - phase) * (0.45 + 0.55 * holdPower)
                    val p = base.add(cos(a) * spread, (phase - 0.35) * (0.55 + 0.35 * holdPower), sin(a) * spread)
                    val r = (0.09 + 0.07 * holdPower) * (1.0 - phase * 0.35)
                    put(p, r, r, phase * 0.9, i and 3, if (i % 2 == 0) PLUM else VIOLET)
                }
                return
            }
            val age = time - s
            if (age !in 4.0..LAUNCH_TICK) return
            // Small ooze droplets rising inside Muk's swell without hiding the pose.
            val base = actor()?.position() ?: return
            val count = 3 + (6 * holdPower).toInt()
            for (i in 0..count) {
                val phase = ((age * 0.09 + i * (1.0 / (count + 1))) % 1.0)
                val a = i * 1.57 + age * 0.12
                val p = base.add(cos(a) * (0.55 + 0.25 * holdPower), 0.35 + phase * (1.15 + 0.3 * holdPower), sin(a) * (0.55 + 0.25 * holdPower))
                val r = 0.11 * (1.0 + 0.45 * holdPower) * (1.0 - phase * 0.4)
                put(p, r, r, phase * 0.9, i and 3, if (i % 2 == 0) PLUM else VIOLET)
            }
        }

        fun paintBubbles(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            val imp = contactAt?.let { time - it } ?: return
            for (b in bubbles) {
                val bAge = imp - b.delay
                if (bAge !in 0.0..b.life) continue
                val f = (bAge / b.life).coerceIn(0.0, 0.99)
                val pos = if (isWall) {
                    frame.end
                        .add(axes.first.scale(b.offU))
                        .add(axes.second.scale(b.offV))
                        .add(normal.scale(0.10))
                } else {
                    frame.end
                        .add(b.offU, 0.10 + f * (if (isMobHit()) 0.8 else 0.45), b.offV)
                }
                val r = b.size * (0.6 + 0.7 * f)
                put(pos, r, r, f, 0, 0xDC73FF)
            }
        }

        fun paintImpact(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            val imp = contactAt?.let { time - it } ?: return
            val life = 12.0 + 4.0 * holdPower
            if (imp !in 0.0..life) return
            val f = (imp / life).coerceIn(0.0, 0.99)
            val at = frame.end.add(normal.scale(0.16))
            val r = (0.68 + f * 0.62) * (1.0 + 0.68 * holdPower)
            put(at, r, r, f, 0, 0xFFFFFF)
        }

        private fun paintPixelBlob(p: Painter, c: Vec3, axU: Vec3, axV: Vec3, r: Double, col: Int, alpha: Double) {
            // Stepped Minecraft-pixel cross silhouette (reads as thick liquid instead of a sharp square).
            val w = r * 0.62
            p.quad(
                c.subtract(axU.scale(r)).subtract(axV.scale(w)),
                c.add(axU.scale(r)).subtract(axV.scale(w)),
                c.add(axU.scale(r)).add(axV.scale(w)),
                c.subtract(axU.scale(r)).add(axV.scale(w)),
                col, alpha,
            )
            p.quad(
                c.subtract(axU.scale(w)).subtract(axV.scale(r)),
                c.add(axU.scale(w)).subtract(axV.scale(r)),
                c.add(axU.scale(w)).add(axV.scale(r)),
                c.subtract(axU.scale(w)).add(axV.scale(r)),
                col, alpha,
            )
        }

        fun paintStain(p: Painter, time: Double) {
            val imp = contactAt?.let { time - it } ?: return
            val total = stainTicks()
            if (imp !in 0.0..total) return
            val fade = when {
                imp < 6.0 -> (imp / 6.0)
                imp > total - 22.0 -> ((total - imp) / 22.0).coerceIn(0.0, 1.0)
                else -> 1.0
            }
            val spread = (imp / 9.0).coerceIn(0.32, 1.0)
            val out = frame.end.add(normal.scale(0.025))
            if (!isBackedByBlock()) return
            val u = axes.first
            val v = axes.second
            val gleamScale = 1.0 + 0.52 * holdPower
            if (isWall) {
                // Thick organic sludge splat + tapered dripping runoff streaks creeping DOWN the wall (-Y).
                val down = Vec3(0.0, -1.0, 0.0)
                val side = down.cross(normal).let { if (it.lengthSqr() > 0.01) it.normalize() else u }
                val rim = out.add(normal.scale(0.002))
                val wallLobes = 9 + (4 * holdPower).toInt()
                for (l in lobes.take(wallLobes)) {
                    val c = out.add(side.scale(l.offU * 0.85 * spread)).add(down.scale(l.offV * 0.65 * spread))
                    paintPixelBlob(p, c, side, down, l.radius * 0.92 * spread, DARK, 0.90 * fade)
                }
                for (l in lobes.take((wallLobes - 1).coerceAtLeast(8))) {
                    val c = rim.add(side.scale(l.offU * 0.80 * spread)).add(down.scale(l.offV * 0.60 * spread))
                    paintPixelBlob(p, c, side, down, l.radius * 0.72 * spread, l.color, 0.86 * fade)
                }
                for (s in streaks) {
                    val len = (imp * s.speed).coerceAtMost(s.length)
                    if (len < 0.04) continue
                    val top = out.add(side.scale(s.offU))
                    val bot = top.add(down.scale(len))
                    // Dark wet border + slightly narrower inner stream + rounded teardrop head at the tip.
                    val ow = side.scale(s.width * 1.28)
                    val iw = side.scale(s.width * 0.78)
                    p.quad(top.subtract(ow), top.add(ow), bot.add(ow.scale(0.8)), bot.subtract(ow.scale(0.8)), DARK, 0.88 * fade)
                    val topIn = top.add(normal.scale(0.003))
                    val botIn = bot.add(normal.scale(0.003))
                    p.quad(topIn.subtract(iw), topIn.add(iw), botIn.add(iw.scale(0.7)), botIn.subtract(iw.scale(0.7)), s.color, 0.90 * fade)
                    paintPixelBlob(p, botIn.add(down.scale(0.03)), side, down, s.width * 1.45, DARK, 0.90 * fade)
                    paintPixelBlob(p, botIn.add(normal.scale(0.002)).add(down.scale(0.03)), side, down, s.width * 1.0, BRIGHT, 0.90 * fade)
                }
            } else {
                // Wide glossy spreading sludge puddle with a dark wet rim on the floor.
                for (l in lobes) {
                    val c = out.add(u.scale(l.offU * spread)).add(v.scale(l.offV * spread))
                    paintPixelBlob(p, c, u, v, l.radius * 1.15 * spread, DARK, 0.90 * fade)
                }
                val top = out.add(normal.scale(0.003))
                for (l in lobes) {
                    val c = top.add(u.scale(l.offU * spread)).add(v.scale(l.offV * spread))
                    paintPixelBlob(p, c, u, v, l.radius * 0.90 * spread, l.color, 0.88 * fade)
                }
                val gleam = top.add(normal.scale(0.003))
                paintPixelBlob(p, gleam.add(u.scale(0.16 * gleamScale * spread)).add(v.scale(0.12 * gleamScale * spread)), u, v, 0.22 * gleamScale * spread, BRIGHT, 0.72 * fade)
                paintPixelBlob(p, gleam.add(u.scale(-0.22 * gleamScale * spread)).add(v.scale(-0.18 * gleamScale * spread)), u, v, 0.14 * gleamScale * spread, BRIGHT, 0.65 * fade)
            }
        }
    }

    private fun drawStrip(
        ctx: WorldRenderContext,
        texture: ResourceLocation,
        frames: Int,
        vertical: Boolean,
        emit: ((Vec3, Double, Double, Double, Int, Int) -> Unit) -> Unit,
    ) {
        val cam = ctx.camera()
        val eye = cam.position
        val u = Vec3(cam.leftVector).scale(-1.0)
        val v = Vec3(cam.upVector)
        val out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
        var any = false
        emit { at, rx, ry, age, turn, rgb ->
            if (age !in 0.0..1.0 || eye.distanceToSqr(at) < 0.25) return@emit
            any = true
            val frame = (age * frames).toInt().coerceAtMost(frames - 1)
            val rr = rgb shr 16 and 255
            val gg = rgb shr 8 and 255
            val bb = rgb and 255
            for (i in 0..3) {
                val k = (i + turn) and 3
                val x = if (i == 1 || i == 2) 1 else 0
                val y = if (i >= 2) 1 else 0
                val tx = if (k == 1 || k == 2) 1f else 0f
                val ty = if (k >= 2) 0f else 1f
                val p = at.add(u.scale((x * 2 - 1) * rx)).add(v.scale((y * 2 - 1) * ry))
                val vert = out.addVertex((p.x - eye.x).toFloat(), (p.y - eye.y).toFloat(), (p.z - eye.z).toFloat())
                    .setColor(rr, gg, bb, 255)
                if (vertical) vert.setUv(tx, (frame + ty) / frames)
                else vert.setUv((frame + tx) / frames, ty)
            }
        }
        if (!any) return
        val mesh = out.build() ?: return
        val view = RenderSystem.getModelViewStack()
        view.pushMatrix()
        view.identity().mul(ctx.positionMatrix())
        RenderSystem.applyModelViewMatrix()
        RenderSystem.disableBlend()
        RenderSystem.depthMask(true)
        RenderSystem.enableDepthTest()
        RenderSystem.disableCull()
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader)
        RenderSystem.setShaderTexture(0, texture)
        BufferUploader.drawWithShader(mesh)
        RenderSystem.enableCull()
        view.popMatrix()
        RenderSystem.applyModelViewMatrix()
    }
}
