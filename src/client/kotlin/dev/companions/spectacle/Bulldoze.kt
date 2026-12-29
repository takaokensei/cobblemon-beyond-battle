package dev.companions.spectacle

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import dev.companions.clipBlock
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.*
import kotlin.random.Random

/** Client-only. A planted foot starts the seam. Only confirmed contact can erupt. */
object Bulldoze {
    private val casts = linkedMapOf<UUID, Fault>()

    @JvmStatic fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (frame.moveId != "bulldoze" || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val world = ctx.client().level ?: return@registerGlobalReceiver
            val cast = casts[frame.action]
            if (cast != null && cast.world === world) cast.receive(frame)
            else if (!frame.canceled && frame.phase == Phase.CHARGE) {
                casts[frame.action] = Fault(world, frame).also { it.receive(frame) }
                if (casts.size > 8) casts.remove(casts.keys.first())
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            casts.values.removeIf { it.world !== mc.level || !it.tick() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (casts.isEmpty()) return@draw
            val time = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val visible = casts.values.filter { it.world === ctx.world() && ctx.camera().position.distanceToSqr(it.end) < 4096 }
            if (visible.isEmpty()) return@draw
            Painter.marks(ctx, false) { visible.forEach { it.paint(this, time) } }
            Painter.sprites(ctx, Sprite.PUFF) { visible.forEach { it.dust(this, time) } }
        }
    }

    private class Fault(val world: ClientLevel, private val first: CastFrame) {
        private val playback = Playback()
        private val born = Stage.now - first.phaseAge
        private val force = 1.0 + first.power.coerceIn(0f, 1f) * .32
        private val scale = actor().moveScale() * force
        private var origin: Vec3? = null
        private var struck: Double? = null
        private var tip: Ground? = null
        private var tracedEnd = first.end
        private val cuts = mutableListOf<Cut>()
        private val clods = mutableListOf<Clod>()
        private var cracksPlayed = 0
        var end = first.end
            private set

        private fun actor() = (world.getEntity(first.actorId) as? PokemonEntity)?.takeIf {
            it.uuid == first.actorUuid && it.isAlive && !it.isInvisible && !it.isRemoved
        }

        fun receive(frame: CastFrame) {
            if (frame.totalAge < playback.totalAge || frame.actorUuid != first.actorUuid || struck != null) return
            val hit = playback.update(frame.phase, frame.phaseAge, frame.totalAge, frame.canceled, frame.contact)
            end = frame.end
            if (!hit) return
            val source = actor() ?: return
            if (origin == null || tracedEnd.distanceToSqr(end) > .01) trace(source)
            struck = Stage.now
            val center = tip ?: return
            val rng = Random(first.action.hashCode() + 1)
            val delay = Stage.now - born
            repeat(9) { i ->
                val a = (i + rng.nextDouble()) * 2 * PI / 9
                val ray = Vec3(cos(a), 0.0, sin(a))
                val knee = center.at.add(ray.scale(.46 * scale))
                val mid = split(source, center, knee, delay, .10) ?: return@repeat
                split(source, mid, knee.add(ray.yRot(.4f).scale(rng.nextDouble(.3, .9) * scale)), delay + 1, .045)
            }
            scatter(center, delay, rng, 24, .39)
            Stage.shake(center.at, .62 * force, 5.0)
            world.playLocalSound(center.at.x, center.at.y, center.at.z, SoundEvents.RAVAGER_STEP,
                SoundSource.NEUTRAL, .92f, .52f, false)
        }

        fun tick(): Boolean {
            struck?.let { return Stage.now - it < 48 }
            val source = actor() ?: return false
            val age = Stage.now - born
            if (playback.ended || age > 42) return false
            if (origin == null && age >= 6) {
                trace(source)
                Stage.shake(source.position(), .35, 3.0)
            }
            val from = origin ?: return true
            if (age >= 6) {
                val crack = ((age - 6) / 2).toInt().coerceAtMost(3)
                if (crack < cracksPlayed) return true
                val progress = (crack + 1) / 4.0
                val point = from.lerp(end, progress)
                val place = ground(source, point, from.y)
                if (place != null) world.playLocalSound(
                    place.at.x, place.at.y, place.at.z, SoundEvents.GRAVEL_BREAK,
                    SoundSource.NEUTRAL, .28f, .58f + crack * .025f, false,
                )
                cracksPlayed = crack + 1
            }
            return true
        }

        // Probe only a one-block step from the last supported point. Starting inside
        // a collider means a wall. Never search for a new floor on its far side.
        private fun ground(source: PokemonEntity, point: Vec3, y: Double): Ground? {
            val pos = BlockPos.containing(point)
            if (!world.hasChunkAt(pos)) return null
            val hit = clipBlock(source, Vec3(point.x, y + 1.01, point.z), Vec3(point.x, y - 1.01, point.z))
            if (hit.type != HitResult.Type.BLOCK || hit.isInside || hit.direction != Direction.UP) return null
            val color = world.getBlockState(hit.blockPos).getMapColor(world, hit.blockPos).col
            return Ground(hit.location, if (color == 0) 0x947557 else color)
        }

        private fun split(source: PokemonEntity, start: Ground, goal: Vec3, delay: Double, width: Double): Ground? {
            val steps = ceil(goal.subtract(start.at).horizontalDistance() * 8).toInt().coerceAtLeast(1)
            var prev = start
            for (i in 1..steps) {
                val next = ground(source, start.at.lerp(goal, i.toDouble() / steps), prev.at.y) ?: return null
                // Carry the seam up the riser instead of floating a ramp over it.
                if (abs(next.at.y - prev.at.y) > .01) {
                    val low = if (next.at.y > prev.at.y) prev else next
                    val high = if (low === prev) next else prev
                    val face = clipBlock(source, low.at.add(0.0, .01, 0.0), Vec3(high.at.x, low.at.y + .01, high.at.z))
                    if (face.type != HitResult.Type.BLOCK) return null
                    val edge = face.location.add(Vec3.atLowerCornerOf(face.direction.normal).scale(.012))
                    val foot = Vec3(edge.x, low.at.y, edge.z)
                    val top = Vec3(edge.x, high.at.y, edge.z)
                    val side = Vec3.atLowerCornerOf(face.direction.normal).cross(Vec3(0.0, 1.0, 0.0))
                    cuts += Cut(foot, top, side, delay, width)
                    line(low.at, foot, delay, width)
                    line(top, high.at, delay, width)
                } else line(prev.at, next.at, delay, width)
                prev = next
            }
            return prev
        }

        private fun line(a: Vec3, b: Vec3, delay: Double, width: Double) {
            val axis = b.subtract(a).normalize()
            if (axis.lengthSqr() > .5) cuts += Cut(a, b, Vec3(-axis.z, 0.0, axis.x), delay, width)
        }

        private fun trace(source: PokemonEntity) {
            cuts.clear()
            clods.clear()
            tip = null
            tracedEnd = end
            val from = origin ?: source.position().also { origin = it }
            val delta = end.subtract(from).multiply(1.0, 0.0, 1.0)
            if (delta.length() > 32) return
            val rng = Random(first.action.hashCode())
            var here = ground(source, from, from.y) ?: return
            scatter(here, 6.0, rng, 10, .22)
            val axis = delta.normalize()
            val across = Vec3(-axis.z, 0.0, axis.x)
            val count = ceil(delta.length() / .52).toInt().coerceAtLeast(1)
            for (i in 1..count) {
                val t = i.toDouble() / count
                val side = if (i % 2 == 0) 1.0 else -1.0
                val point = if (i == count) end.subtract(axis.scale(min(.05, delta.length())))
                    else from.add(delta.scale(t)).add(across.scale(side * rng.nextDouble(.06, .21)))
                val delay = 6 + 2.0 * (i - 1) / count
                here = split(source, here, point, delay, rng.nextDouble(.073, .125)) ?: return
                if (i < count) {
                    val fork = point.add(across.scale(side * rng.nextDouble(.32, .82))).add(axis.scale(.31))
                    split(source, here, fork, delay + .5, .034)
                    scatter(here, delay + t * 3, rng, 3, .21)
                }
            }
            tip = here
        }

        private fun scatter(g: Ground, delay: Double, rng: Random, count: Int, lift: Double) {
            repeat(count) {
                val angle = rng.nextDouble(2 * PI)
                val speed = rng.nextDouble(.046, .16)
                val v = Vec3(cos(angle) * speed, lift * rng.nextDouble(.6, 1.15), sin(angle) * speed)
                clods += Clod(g, v, delay + rng.nextDouble(1.7), rng.nextDouble(.036, .115) * scale)
            }
        }

        fun paint(p: Painter, time: Double) {
            val age = time - born
            val fade = struck?.let { ((it + 48 - time) / 22).coerceIn(0.0, 1.0) } ?: 1.0
            for (cut in cuts) {
                val t = age - cut.delay
                if (t < 0) continue
                val w = cut.width * scale * fade
                val rim = cut.side.scale(w * 1.38)
                val core = cut.side.scale(w)
                val a = cut.a.add(0.0, .012, 0.0)
                val b = cut.b.add(0.0, .012, 0.0)
                p.quad(a.subtract(rim), b.subtract(rim), b.add(rim), a.add(rim), 0xF2B565, fade * max(.22, 1 - t / 6))
                p.quad(a.subtract(core), b.subtract(core), b.add(core), a.add(core), 0x1C110F, fade * .95)
            }
            clods.forEach { it.draw(p, age - it.delay) }
        }

        fun dust(p: Painter, time: Double) {
            val age = time - born
            clods.forEachIndexed { i, c ->
                val t = (age - c.delay) / 15
                if (i % 2 == 0 && t in 0.0..1.0) {
                    val at = c.g.at.add(c.v.scale(t * 6)).add(0.0, .09, 0.0)
                    p.sprite(Sprite.PUFF, at, (.18 + t * .47) * scale, t, i, c.g.color)
                }
            }
            val from = origin ?: return
            val t = (age - 13) / 10
            if (t in 0.0..1.0) for (i in -1..1 step 2) {
                val side = end.subtract(from).multiply(1.0, 0.0, 1.0).normalize().yRot(i * 1.57f)
                p.sprite(Sprite.PUFF, from.add(side.scale(.57 + t)).add(0.0, 1.35 - .72 * t, 0.0),
                    .34, t, i, 0xDAB88D)
            }
        }
    }

    private data class Ground(val at: Vec3, val color: Int)
    private data class Cut(val a: Vec3, val b: Vec3, val side: Vec3, val delay: Double, val width: Double)
    private data class Clod(val g: Ground, val v: Vec3, val delay: Double, val radius: Double) {
        fun draw(p: Painter, t: Double) {
            if (t < 0 || t > 16) return
            val h = t * (v.y - .029 * t)
            if (h < 0) return
            val at = g.at.add(v.x * t, h, v.z * t)
            val r = min(radius, h)
            val x = Vec3(r, 0.0, 0.0).zRot((t * .43).toFloat())
            val y = Vec3(-x.y, x.x, 0.0)
            val z = Vec3(0.0, 0.0, r)
            val dark = (g.color and 0xFEFEFE) shr 1
            for (sign in -1..1 step 2) {
                fun face(axis: Vec3, u: Vec3, v: Vec3, color: Int) {
                    val c = at.add(axis.scale(sign.toDouble()))
                    p.quad(c.subtract(u).subtract(v), c.add(u).subtract(v), c.add(u).add(v), c.subtract(u).add(v), color, 1.0)
                }
                face(x, y, z, dark)
                face(y, z, x, g.color)
                face(z, x, y, dark + ((g.color and 0xFCFCFC) shr 2))
            }
        }
    }
}
