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
import dev.companions.clipBlock
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin

/**
 * Full-weight Ice Beam for every species that learns the move.
 *
 * Cobblemon keeps owning the animation timeline, sounds and official particles.
 * This renderer adds:
 * - A swelling frost core and inward-pulling shards at the mouth while holding G (`AIM`) and charging (`CHARGE`).
 * - A thick three-layer hard-pixel beam scaled by body size and server-authoritative [CastFrame.power],
 *   wrapped in spiraling ice ridges and drifting cold mist from mouth to impact.
 * - An impact burst that grows faceted 3D ice spikes and flings Cobblemon ice shards.
 * - Block-aligned crystalline frost with rising cold mist that lingers and thaws from the tips back.
 *
 * All Cobblemon textures are read at runtime and never copied. No real blocks are modified.
 */
object IceBeam {
    private val trace = java.lang.Boolean.getBoolean("companions.trace")

    // Cobblemon 1.8.4 particle strips, referenced directly at runtime.
    private val ICESHARD = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/ice/iceshard.png")
    private val ICY_SNOW = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/ice/icy_snow.png")
    private val POWDER_SNOW = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/ice/powdered_snow.png")
    private val IMPACT_ICE = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/impact/impact_ice.png")

    private const val CORE = 0xFFFFFF
    private const val PALE = 0xD9FAFF
    private const val CYAN = 0xB8FFF8
    private const val BEAM_BLUE = 0x5FE0FF
    private const val RIDGE_BLUE = 0x78B8FA
    private const val DEEP_BLUE = 0x5399DE
    private const val SHADOW_BLUE = 0x316BFF
    private const val MIST_TINT = 0xC5FFFF

    private const val CHARGE_TICKS = 29.0  // First target event in Cobblemon 1.8.4 icebeam.json
    private const val BEAM_TICKS = 22.0    // Active firing window after contact
    private const val BASE_FROST_TICKS = 76.0
    private const val EXTRA_FROST_TICKS = 44.0

    private val casts = linkedMapOf<UUID, Cast>()
    private var level: ClientLevel? = null

    @JvmStatic
    fun register() {
        if (!Stage.enabled) return
        // Fabric has one receiver per payload. Preserve the earlier client entrypoints' handlers.
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, context ->
            previous?.receive(frame, context)
            if (frame.moveId != "icebeam") return@registerGlobalReceiver
            val world = context.client().level ?: return@registerGlobalReceiver
            if (world !== level) {
                casts.clear()
                level = world
            }
            if (!frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val existing = casts[frame.action]
            if (existing != null) {
                existing.update(frame)
            } else if (!frame.canceled && (frame.phase == Phase.AIM && frame.power > 0f || frame.phase == Phase.CHARGE || frame.contact)) {
                casts[frame.action] = Cast(world, frame).also { it.update(frame) }
                if (casts.size > 8) casts.remove(casts.keys.first())
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (mc.level !== level) {
                casts.clear()
                level = mc.level
            }
            if (mc.isPaused) return@register
            casts.values.removeIf { it.world !== mc.level || it.over() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (casts.isEmpty()) return@draw
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val eye = ctx.camera().position
            val active = casts.values.filter { it.world === ctx.world() && eye.distanceToSqr(it.frame.end) < 64.0 * 64.0 }
            if (active.isEmpty()) return@draw

            // 1. Solid hard-pixel geometry: three-layer beam core, ridges, 3D ice spikes, frost forks and shard quads.
            Painter.marks(ctx, false) {
                for (cast in active) cast.paintGeometry(this, now)
            }
            // 2. Cobblemon hard-pixel ice sprites (depth-writing, solid, no soft glow).
            drawStrip(ctx, POWDER_SNOW, 4, vertical = false) { put -> for (c in active) c.paintMist(now, put) }
            drawStrip(ctx, ICY_SNOW, 4, vertical = false) { put -> for (c in active) c.paintSnow(now, put) }
            drawStrip(ctx, ICESHARD, 3, vertical = false) { put -> for (c in active) c.paintShards(now, put) }
            drawStrip(ctx, IMPACT_ICE, 7, vertical = true) { put -> for (c in active) c.paintImpact(now, put) }
        }
    }

    private class Cell(val center: Vec3, val delay: Double, val color: Int, val height: Double)
    private class Spike(val offU: Double, val offV: Double, val dir: Vec3, val length: Double, val width: Double, val delay: Double)
    private class Shard(val dir: Vec3, val speed: Double, val size: Double, val frameIdx: Int)

    private class Cast(val world: ClientLevel, var frame: CastFrame) {
        private val createdAt = Stage.now
        private var chargeBorn: Double? = if (frame.phase == Phase.AIM) null else Stage.now - frame.phaseAge
        private var contactAt: Double? = null
        private var holdPower: Double = frame.power.toDouble().coerceIn(0.0, 1.0)
        private var canceled = false
        private var emitting = true
        private var samples = 0
        private var drawn = 0
        private var reported = false

        private var at: Vec3 = frame.end
        private var normal: Vec3 = safeNormal(frame.hitNormal)
        private var axes: Pair<Vec3, Vec3> = Painter.basis(normal)
        private var frost: Map<BlockPos, List<Cell>> = emptyMap()
        private var spikes: List<Spike> = emptyList()
        private var burstShards: List<Shard> = emptyList()

        private val seed = (frame.action.mostSignificantBits xor frame.action.leastSignificantBits).toInt()

        private fun rand(idx: Int): Double {
            var x = seed xor (idx * 0x45D9F3B)
            x = ((x ushr 16) xor x) * 0x45D9F3B
            x = ((x ushr 16) xor x) * 0x45D9F3B
            x = (x ushr 16) xor x
            return (x and 0xFFFF).toDouble() / 65535.0
        }

        private fun frostLife(): Double = BASE_FROST_TICKS + EXTRA_FROST_TICKS * holdPower

        private fun actor(): PokemonEntity? {
            val e = world.getEntity(frame.actorId) as? PokemonEntity ?: return null
            return if (e.uuid == frame.actorUuid && e.isAlive && !e.isRemoved && !e.isInvisible) e else null
        }

        /** Scale beam weight gently by entity width so Articuno and Lapras look massive next to smaller species. */
        private fun bodyScale(actor: PokemonEntity): Double = (actor.bbWidth / 1.4).coerceIn(0.7, 1.8)

        private fun mouth(actor: PokemonEntity): Vec3 {
            val locators = (actor.delegate as? PosableState)?.locatorStates
            val lapras = actor.pokemon.species.showdownId() == "lapras"
            val anchor = if (lapras) locators?.get("mouth") ?: locators?.get("special")
            else locators?.get("mouth") ?: locators?.get("special")
            val pos = anchor?.getOrigin()?.takeIf { it.distanceToSqr(actor.eyePosition) < 36.0 }
            return pos ?: actor.eyePosition.add(actor.lookAngle.scale(actor.bbWidth * 0.45))
        }

        private fun supported(point: Vec3): Boolean {
            if (normal.lengthSqr() < 0.05) return false
            val depth = point.dot(normal)
            if (abs(depth - round(depth)) > 0.001) return false
            val block = BlockPos.containing(point.subtract(normal.scale(0.01)))
            return world.getBlockState(block).isCollisionShapeFullBlock(world, block) &&
                world.getBlockState(BlockPos.containing(point.add(normal.scale(0.01)))).isAir
        }

        fun update(next: CastFrame) {
            if (next.totalAge < frame.totalAge || next.actorUuid != frame.actorUuid) return
            if (next.canceled) {
                canceled = true
                emitting = false
                return
            }
            if (next.phase == Phase.DONE) {
                emitting = false
                return
            }
            if (next.phase != Phase.FIRE && contactAt == null) {
                val p = next.power.toDouble().coerceIn(0.0, 1.0)
                if (p > holdPower) holdPower = p
            }
            if (chargeBorn == null && (next.phase == Phase.CHARGE || next.phase == Phase.FIRE || next.contact)) {
                chargeBorn = Stage.now - next.phaseAge
            }
            frame = next
            if (contactAt == null) {
                at = next.end
                normal = safeNormal(next.hitNormal)
                axes = Painter.basis(normal)
            }
            if (next.contact && contactAt == null) {
                contactAt = Stage.now
                val hitPower = holdPower
                frost = if (supported(at)) growFrost(hitPower) else emptyMap()
                spikes = buildSpikes(hitPower)
                burstShards = buildBurstShards(hitPower)
                Stage.shake(at, 0.38 * (1.0 + 0.85 * hitPower), 5.0 + 3.0 * hitPower)
            }
        }

        fun over(): Boolean {
            val hit = contactAt
            if (hit != null) return Stage.now - hit > frostLife()
            if (canceled || !emitting || actor() == null) return true
            val born = chargeBorn
            return if (born != null) Stage.now - born > 75.0 else Stage.now - createdAt > 180.0
        }

        fun paintGeometry(p: Painter, now: Double) {
            val hit = contactAt
            val actor = actor()
            val showLive = !canceled && emitting && actor != null && (hit == null || now - hit < BEAM_TICKS)

            if (showLive) {
                val start = mouth(actor)
                val target = clipBlock(actor, start, frame.end).location
                val delta = target.subtract(start)
                if (delta.lengthSqr() >= 0.0025) {
                    val scale = bodyScale(actor)
                    val cb = chargeBorn
                    if (cb == null) {
                        if (holdPower > 0.0) drawMouthCore(p, start, delta, now - createdAt, holdPower, scale)
                    } else {
                        val chargeAge = now - cb
                        if (hit == null && chargeAge < CHARGE_TICKS) {
                            val strength = (chargeAge / CHARGE_TICKS).coerceIn(0.0, 1.0)
                            drawMouthCore(p, start, delta, chargeAge, (0.35 + 0.65 * strength) * (0.6 + 0.4 * holdPower), scale)
                            // Early leading lance begins right before official contact tick.
                            if (chargeAge > CHARGE_TICKS - 4.0) {
                                val reach = ((chargeAge - (CHARGE_TICKS - 4.0)) / 4.0).coerceIn(0.0, 0.92)
                                drawBeam(p, start, start.lerp(target, reach), delta, now, scale, reach, 0.85)
                            }
                        } else {
                            val beamAge = hit?.let { now - it } ?: 0.0
                            val envelope = minOf(1.0, (BEAM_TICKS - beamAge) / 5.0).coerceIn(0.0, 1.0)
                            if (trace) {
                                samples++
                                drawn++
                            }
                            drawBeam(p, start, target, delta, now, scale, 1.0, envelope)
                        }
                    }
                }
            } else if (trace && samples > 0 && !reported) {
                reported = true
                println("FieldLab icebeam mouth=$drawn/$samples power=$holdPower frost=${frost.values.sumOf { it.size }} spikes=${spikes.size}")
            }

            if (hit == null) return
            val age = now - hit
            if (age < 10.0) drawBurstQuads(p, age)
            drawSpikes(p, age)
            val x = axes.first.scale(0.0625)
            val y = axes.second.scale(0.0625)
            for (patch in frost.values) {
                if (!supported(patch.first().center)) continue
                for (cell in patch) drawCell(p, cell, age, x, y)
            }
        }

        private fun drawMouthCore(p: Painter, start: Vec3, delta: Vec3, age: Double, strength: Double, scale: Double) {
            val (u, v) = Painter.basis(delta.normalize())
            val pulse = 1.0 + 0.14 * sin(age * 0.95)
            val core = (0.09 + 0.24 * strength) * scale * pulse
            // Stepped crystal diamond at the mouth (hard pixels, no soft glow).
            val outer = core * 1.45
            p.quad(
                start.subtract(u.scale(outer)), start.subtract(v.scale(outer)),
                start.add(u.scale(outer)), start.add(v.scale(outer)),
                BEAM_BLUE, 0.88,
            )
            p.quad(
                start.subtract(u.scale(core)).subtract(v.scale(core)),
                start.add(u.scale(core)).subtract(v.scale(core)),
                start.add(u.scale(core)).add(v.scale(core)),
                start.subtract(u.scale(core)).add(v.scale(core)),
                CORE, 0.98,
            )
            // Short inward-drawing crystalline needles that clearly telegraph the element and charge.
            val needles = 6 + (strength * 8.0).toInt()
            for (i in 0 until needles) {
                val f = ((age * 0.13 + i * (1.0 / needles)) % 1.0)
                val a = i * 2.4 + f * 0.8
                val dist = (1.0 - f) * (0.45 + 0.65 * strength) * scale
                val dir = u.scale(cos(a)).add(v.scale(sin(a)))
                val side = u.scale(-sin(a)).add(v.scale(cos(a))).scale((0.03 + 0.03 * strength) * scale)
                val head = start.add(dir.scale(dist))
                val tail = start.add(dir.scale(dist + (0.16 + 0.22 * strength) * scale * (1.0 - f * 0.4)))
                p.quad(tail.subtract(side), tail.add(side), head, head, if (i % 2 == 0) PALE else BEAM_BLUE, 0.95)
            }
        }

        private fun drawBeam(
            p: Painter,
            start: Vec3,
            end: Vec3,
            fullDelta: Vec3,
            time: Double,
            scale: Double,
            reach: Double,
            envelope: Double,
        ) {
            val delta = end.subtract(start)
            val len = delta.length()
            if (len < 0.05) return
            val axis = fullDelta.normalize()
            val (u, v) = Painter.basis(axis)
            val wobble = 1.0 + 0.12 * sin(time * 1.65)
            val baseRadius = (0.145 + 0.145 * holdPower) * scale * envelope * wobble
            // Slightly tapered silhouette: crisp collar at the mouth, weighty beam into the impact.
            val rStart = baseRadius * 0.82
            val rEnd = baseRadius * 1.12

            // Three stepped crossed layers: outer glacier blue, pale cyan shell, pure white core.
            val bands = arrayOf(
                Triple(1.75, DEEP_BLUE, 0.72),
                Triple(1.22, BEAM_BLUE, 0.90),
                Triple(0.68, CORE, 1.0),
            )
            for (planeAxis in listOf(u, v)) {
                for ((mult, color, alpha) in bands) {
                    val e0 = planeAxis.scale(rStart * mult)
                    val e1 = planeAxis.scale(rEnd * mult)
                    p.quad(start.subtract(e0), start.add(e0), end.add(e1), end.subtract(e1), color, alpha)
                }
            }
            // Diagonal ice planes give the core solid volume from every camera angle.
            val d1 = u.add(v).normalize()
            val d2 = u.subtract(v).normalize()
            for (diag in listOf(d1, d2)) {
                val e0 = diag.scale(rStart * 0.95)
                val e1 = diag.scale(rEnd * 0.95)
                p.quad(start.subtract(e0), start.add(e0), end.add(e1), end.subtract(e1), CYAN, 0.84)
            }

            // Swirling sharp ice ridges racing along the beam toward the target.
            val steps = ceil(len * 3.5).toInt().coerceIn(4, 52)
            for (i in 0 until steps) {
                val t = ((i + time * 1.45) % steps) / steps
                val angle = t * 14.0 - time * 0.75 + i * 2.1
                val rr = (rStart + (rEnd - rStart) * t) * (1.35 + 0.35 * sin(i * 1.7 + time))
                val radial = u.scale(cos(angle)).add(v.scale(sin(angle)))
                val point = start.lerp(end, t).add(radial.scale(rr))
                val sz = (0.045 + 0.055 * holdPower) * scale * envelope * (0.75 + 0.35 * (i % 3) * 0.5)
                p.pixel(point, sz, if (i % 3 == 0) CORE else if (i % 2 == 0) CYAN else RIDGE_BLUE)
            }

            // Frozen flare collar right where the beam leaves the mouth.
            val collar = baseRadius * (1.55 + 0.35 * sin(time * 2.2))
            p.quad(
                start.subtract(u.scale(collar)), start.subtract(v.scale(collar)),
                start.add(u.scale(collar)), start.add(v.scale(collar)),
                if (sin(time * 1.8) > 0) PALE else BEAM_BLUE, 0.94,
            )
        }

        private fun drawBurstQuads(p: Painter, age: Double) {
            val (u, v) = axes
            val count = 26 + (holdPower * 28.0).toInt()
            for (i in 0 until count) {
                val t = (age - i % 3) / (8.0 + 3.0 * holdPower)
                if (t !in 0.0..1.0) continue
                val radial = u.scale(cos(i * 2.4)).add(v.scale(sin(i * 2.4)))
                val path = radial.scale(0.55 + i % 7 * 0.16).add(normal.scale(0.28 + i % 5 * 0.18))
                val tip = at.add(path.scale((1.0 + 0.55 * holdPower) * (1.0 - (1.0 - t) * (1.0 - t))))
                val base = tip.subtract(path.scale(minOf(t, 0.38) * (1.0 - t)))
                val side = radial.cross(normal).scale((0.11 + 0.065 * holdPower) * (1.0 - t))
                p.quad(base.subtract(side), base.add(side), tip, tip, if (i % 2 == 0) CYAN else CORE, 1.0)
            }
        }

        private fun drawSpikes(p: Painter, age: Double) {
            val life = frostLife()
            for (s in spikes) {
                val t = age - s.delay
                if (t < 0.0) continue
                val fade = ((life - age - s.delay * 0.6) / 18.0).coerceIn(0.0, 1.0)
                if (fade <= 0.0) continue
                val grow = (t / 4.0).coerceIn(0.0, 1.0)
                val len = s.length * grow * (0.45 + 0.55 * fade)
                val w = s.width * (0.7 + 0.3 * fade)
                val base = at.add(axes.first.scale(s.offU)).add(axes.second.scale(s.offV)).add(normal.scale(0.01))
                val tip = base.add(s.dir.scale(len))
                val side1 = s.dir.cross(axes.first).let { if (it.lengthSqr() > 0.01) it.normalize() else axes.second }.scale(w)
                val side2 = s.dir.cross(side1).let { if (it.lengthSqr() > 0.01) it.normalize() else axes.first }.scale(w)
                // Four-sided crystalline shard pyramid bursting out of the target.
                p.quad(base.subtract(side1), base.add(side2), tip, tip, CORE, 0.96 * fade)
                p.quad(base.add(side2), base.add(side1), tip, tip, PALE, 0.94 * fade)
                p.quad(base.add(side1), base.subtract(side2), tip, tip, BEAM_BLUE, 0.92 * fade)
                p.quad(base.subtract(side2), base.subtract(side1), tip, tip, DEEP_BLUE, 0.92 * fade)
            }
        }

        private fun drawCell(p: Painter, cell: Cell, age: Double, x: Vec3, y: Vec3) {
            val t = age - cell.delay
            val fade = ((frostLife() - age - cell.delay) / 18.0).coerceIn(0.0, 1.0)
            if (t < 0 || fade == 0.0) return
            val surface = cell.center.add(normal.scale(0.0025))
            val a = surface.subtract(x)
            val b = surface.add(x)
            p.quad(a.subtract(y), b.subtract(y), b.add(y), a.add(y),
                if (t < 2.2) CORE else cell.color, fade * 0.92)
            if (cell.height > 0) {
                val rise = minOf(t / 3.0, 1.0) * fade * cell.height
                val tip = surface.add(normal.scale(rise)).add(y.scale(rise * 0.6))
                p.quad(a.subtract(y), surface, tip, tip, DEEP_BLUE, fade)
                p.quad(surface, b.add(y), tip, tip, PALE, fade)
            }
        }

        /** Billowing cold mist around the active beam and rising softly off the lingering frost patch. */
        fun paintMist(now: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            val hit = contactAt
            val actor = actor()
            if (!canceled && emitting && actor != null && (hit == null || now - hit < BEAM_TICKS)) {
                val start = mouth(actor)
                val target = clipBlock(actor, start, frame.end).location
                val delta = target.subtract(start)
                val len = delta.length()
                if (len >= 0.1) {
                    val (u, v) = Painter.basis(delta.normalize())
                    val scale = bodyScale(actor)
                    val cb = chargeBorn
                    if (cb == null || (hit == null && now - cb < CHARGE_TICKS)) {
                        // Cold breath mist pulling inward around the charging mouth.
                        val age = now - (cb ?: createdAt)
                        val strength = if (cb == null) holdPower else ((age / CHARGE_TICKS).coerceIn(0.0, 1.0) * (0.55 + 0.45 * holdPower))
                        if (strength > 0.05) {
                            val puffs = 8 + (strength * 10.0).toInt()
                            for (i in 0 until puffs) {
                                val f = (age * 0.08 + i * (1.0 / puffs)) % 1.0
                                val a = i * 2.4 + f * 1.4
                                val r = (1.0 - f) * (0.55 + 0.75 * strength) * scale
                                val pos = start.add(u.scale(cos(a) * r)).add(v.scale(sin(a) * r))
                                val sz = (0.09 + 0.12 * strength) * scale * (0.65 + 0.55 * f)
                                put(pos, sz, sz, f * 0.9, i and 3, if (i % 2 == 0) MIST_TINT else PALE)
                            }
                        }
                    } else {
                        // Cold mist wrapping and drifting down off the entire firing beam.
                        val beamAge = hit?.let { now - it } ?: 0.0
                        val envelope = minOf(1.0, (BEAM_TICKS - beamAge) / 5.0).coerceIn(0.0, 1.0)
                        val puffs = (ceil(len * 3.0).toInt() + (holdPower * 12.0).toInt()).coerceIn(6, 36)
                        for (i in 0 until puffs) {
                            val f = (i.toDouble() / puffs + (now * 0.07) % 1.0) % 1.0
                            val ageFrac = (now * 0.09 + i * 0.29) % 1.0
                            val a = i * 2.4 + ageFrac * 1.3
                            val spread = (0.18 + 0.34 * holdPower + ageFrac * (0.28 + 0.25 * holdPower)) * scale
                            val pos = start.lerp(target, f)
                                .add(u.scale(cos(a) * spread))
                                .add(v.scale(sin(a) * spread))
                                .subtract(0.0, ageFrac * 0.28, 0.0)
                            val sz = (0.14 + 0.14 * holdPower) * scale * envelope * (0.6 + 0.65 * ageFrac)
                            put(pos, sz, sz, ageFrac * 0.95, i and 3, if (i % 3 == 0) CORE else MIST_TINT)
                        }
                    }
                }
            }

            if (hit == null) return
            val age = now - hit
            val life = frostLife()
            if (age !in 0.0..life) return
            val mistCount = 6 + (holdPower * 8.0).toInt()
            val (u, v) = axes
            for (i in 0 until mistCount) {
                val period = 18.0 + (i % 4) * 5.0
                val f = ((age + i * 4.3) % period) / period
                val spread = (0.25 + rand(200 + i) * (0.85 + 0.65 * holdPower))
                val a = i * 2.4
                val pos = at.add(u.scale(cos(a) * spread)).add(v.scale(sin(a) * spread))
                    .add(normal.scale(0.08 + f * 0.35)).add(0.0, f * 0.42, 0.0)
                val sz = (0.11 + 0.09 * holdPower) * (1.0 - f * 0.55) * ((life - age) / 20.0).coerceIn(0.0, 1.0)
                if (sz > 0.02) put(pos, sz, sz, f * 0.9, i and 3, MIST_TINT)
            }
        }

        /** Sparkling ice dust along the beam and fluttering off the target. */
        fun paintSnow(now: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            val hit = contactAt
            val actor = actor()
            if (!canceled && emitting && actor != null && hit != null && now - hit < BEAM_TICKS) {
                val start = mouth(actor)
                val target = clipBlock(actor, start, frame.end).location
                val delta = target.subtract(start)
                if (delta.length() >= 0.1) {
                    val (u, v) = Painter.basis(delta.normalize())
                    val scale = bodyScale(actor)
                    val count = 12 + (holdPower * 14.0).toInt()
                    for (i in 0 until count) {
                        val f = ((i.toDouble() / count) + now * 0.12) % 1.0
                        val a = i * 2.4 + now * 0.2
                        val r = (0.24 + 0.35 * holdPower + 0.15 * sin(i + now * 0.5)) * scale
                        val pos = start.lerp(target, f).add(u.scale(cos(a) * r)).add(v.scale(sin(a) * r))
                        val sz = (0.06 + 0.05 * holdPower) * scale
                        put(pos, sz, sz, (now * 0.2 + i * 0.25) % 0.99, i and 3, if (i % 2 == 0) CORE else CYAN)
                    }
                }
            }
        }

        /** Flying hard-pixel Cobblemon ice shards on burst and during mouth gather. */
        fun paintShards(now: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            val hit = contactAt
            val actor = actor()
            if (!canceled && emitting && actor != null && hit == null && (chargeBorn != null || holdPower > 0.0)) {
                val start = mouth(actor)
                val delta = frame.end.subtract(start)
                if (delta.length() >= 0.1) {
                    val (u, v) = Painter.basis(delta.normalize())
                    val scale = bodyScale(actor)
                    val age = now - (chargeBorn ?: createdAt)
                    val strength = if (chargeBorn == null) holdPower else ((age / CHARGE_TICKS).coerceIn(0.0, 1.0) * (0.55 + 0.45 * holdPower))
                    val count = 4 + (strength * 8.0).toInt()
                    for (i in 0 until count) {
                        val f = (age * 0.11 + i * (1.0 / count)) % 1.0
                        val a = i * 2.4 + f * 1.1
                        val r = (1.0 - f) * (0.5 + 0.65 * strength) * scale
                        val pos = start.add(u.scale(cos(a) * r)).add(v.scale(sin(a) * r))
                        val sz = (0.075 + 0.075 * strength) * scale
                        put(pos, sz, sz, (i % 3) / 3.0 + 0.05, i and 3, if (i % 2 == 0) CORE else PALE)
                    }
                }
            }
            if (hit == null) return
            val age = now - hit
            val shardLife = 16.0 + 8.0 * holdPower
            if (age !in 0.0..shardLife) return
            val f = (age / shardLife).coerceIn(0.0, 0.99)
            for (s in burstShards) {
                val pos = at.add(s.dir.scale(s.speed * age * 0.22)).subtract(0.0, 0.018 * age * age, 0.0)
                val sz = s.size * (1.0 - f * 0.65)
                if (sz > 0.02) put(pos, sz, sz, s.frameIdx / 3.0 + 0.05, s.frameIdx and 3, if (s.frameIdx == 0) CORE else PALE)
            }
        }

        /** Official Cobblemon vertical impact_ice burst right at the hit face. */
        fun paintImpact(now: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            val hit = contactAt ?: return
            val age = now - hit
            val life = 11.0 + 5.0 * holdPower
            if (age !in 0.0..life) return
            val f = (age / life).coerceIn(0.0, 0.99)
            val sz = (0.62 + 0.52 * f) * (1.0 + 0.65 * holdPower)
            put(at.add(normal.scale(0.18)), sz, sz, f, 0, CORE)
        }

        private fun buildBurstShards(power: Double): List<Shard> {
            val count = 14 + (power * 16.0).toInt()
            return List(count) { i ->
                val a = i * (2.0 * PI / count) + rand(i * 3) * 0.4
                val tang = axes.first.scale(cos(a)).add(axes.second.scale(sin(a)))
                val out = normal.scale(0.55 + rand(i * 3 + 1) * 0.7)
                val dir = tang.scale(0.75 + rand(i * 3 + 2) * 0.45).add(out).normalize()
                val speed = (0.9 + rand(50 + i) * 0.95) * (1.0 + 0.45 * power)
                val size = (0.12 + rand(90 + i) * 0.10) * (1.0 + 0.48 * power)
                Shard(dir, speed, size, i % 3)
            }
        }

        private fun buildSpikes(power: Double): List<Spike> {
            val count = 5 + (power * 7.0).toInt()
            return List(count) { i ->
                val a = i * (2.0 * PI / count) + rand(150 + i) * 0.35
                val dist = if (i == 0) 0.0 else (0.18 + rand(170 + i) * (0.48 + 0.38 * power))
                val tilt = if (i == 0) 0.0 else (0.35 + rand(190 + i) * 0.42)
                val dir = normal.add(axes.first.scale(cos(a) * tilt)).add(axes.second.scale(sin(a) * tilt)).normalize()
                val len = (if (i == 0) 0.62 else (0.30 + rand(210 + i) * 0.34)) * (1.0 + 0.95 * power)
                val width = (if (i == 0) 0.13 else (0.075 + rand(230 + i) * 0.045)) * (1.0 + 0.48 * power)
                Spike(cos(a) * dist, sin(a) * dist, dir, len, width, i * 0.55)
            }
        }

        // A block-aligned eighth-block grid keeps the fork tips flush even on the edge of a wall.
        private fun growFrost(power: Double): Map<BlockPos, List<Cell>> {
            val (u, v) = axes
            val cells = mutableMapOf<Pair<Int, Int>, Cell>()
            val colors = intArrayOf(BEAM_BLUE, 0xB4F2FF, CYAN, SHADOW_BLUE)
            fun snap(axis: Vec3) = (floor(at.dot(axis) * 8) + 0.5) / 8 - at.dot(axis)
            val origin = at.add(u.scale(snap(u))).add(v.scale(snap(v)))
            val branches = 10 + (power * 4.0).toInt()
            for (i in 0 until branches) {
                val angle = 2.4 * i
                val reach = 6 + i % 5 + (power * 6.0).toInt()
                for (j in 0..reach) {
                    for (fork in -1..1) {
                        val spread = fork * (if (j < 4) 1.0 else (j - 3) * 0.72)
                        val x = round(j * cos(angle) - spread * sin(angle)).toInt()
                        val y = round(j * sin(angle) + spread * cos(angle)).toInt()
                        val pos = origin.add(u.scale(x / 8.0)).add(v.scale(y / 8.0))
                        if (!supported(pos)) continue
                        val height = if (fork == 0 && j == 2 + i % 4) (0.28 + i % 3 * 0.18) * (1.0 + 1.05 * power) else 0.0
                        cells.putIfAbsent(x to y, Cell(pos, j * (1.4 - 0.4 * power) + i % 3, colors[(i + j + fork + 1) % 4], height))
                    }
                }
            }
            return cells.values.groupBy { BlockPos.containing(it.center.subtract(normal.scale(0.01))) }
        }
    }

    private fun safeNormal(n: Vec3): Vec3 =
        if (n.lengthSqr() > 0.01) n.normalize() else Vec3(0.0, 1.0, 0.0)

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
