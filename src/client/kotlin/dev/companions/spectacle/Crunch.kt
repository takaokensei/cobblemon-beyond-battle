package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.*

/** The two footfalls and the opening follow the clip. Only contact can close the jaws. */
object Crunch {
    private val casts = linkedMapOf<UUID, Bite>()
    private const val INK = 0x10091F
    private const val RIM = 0xAB5EF9
    private const val EDGE = 0xFFEAFE

    @JvmStatic fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (frame.moveId != "crunch" || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val world = ctx.client().level ?: return@registerGlobalReceiver
            val cast = casts[frame.action]
            if (cast != null && cast.world === world) cast.receive(frame)
            else if (!frame.canceled && frame.phase == Phase.CHARGE) {
                casts[frame.action] = Bite(world, frame).also { it.receive(frame) }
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
        }
    }

    private class Bite(val world: ClientLevel, private val first: CastFrame) {
        private val playback = Playback()
        private val born = Stage.now - first.phaseAge
        private val size = actor().moveScale() * (1.0 + first.power.coerceIn(0f, 1f) * .22)
        private var struck: Double? = null
        private var normal = Vec3.ZERO
        private var step = 0
        var end = first.end
            private set

        private fun actor() = (world.getEntity(first.actorId) as? PokemonEntity)?.takeIf {
            it.uuid == first.actorUuid && it.isAlive && !it.isInvisible && !it.isRemoved
        }

        fun receive(frame: CastFrame) {
            if (frame.totalAge < playback.totalAge || frame.actorUuid != first.actorUuid || struck != null) return
            val hit = playback.update(frame.phase, frame.phaseAge, frame.totalAge, frame.canceled, frame.contact)
            end = frame.end
            normal = frame.hitNormal.normalize()
            if (!supported(end)) normal = Vec3.ZERO
            if (!hit || actor() == null) return
            struck = Stage.now
            Stage.shake(end, .71, 5.0)
            // A low crack under Cobblemon's own bite.
            world.playLocalSound(end.x, end.y, end.z, SoundEvents.BONE_BLOCK_BREAK,
                SoundSource.NEUTRAL, .82f, .68f, false)
        }

        fun tick(): Boolean {
            struck?.let { return Stage.now - it < if (normal == Vec3.ZERO) 16 else 64 }
            val source = actor() ?: return false
            val age = Stage.now - born
            if (playback.ended || age > 42) return false
            if (step < 2 && age >= 6 + 5 * step) {
                step++
                Stage.shake(source.position(), .17, 3.0)
                world.playLocalSound(source.x, source.y, source.z, SoundEvents.RAVAGER_STEP,
                    SoundSource.NEUTRAL, .67f, if (step == 1) .9f else .77f, false)
            }
            return true
        }

        private fun supported(point: Vec3): Boolean {
            val depth = point.dot(normal)
            if (normal.lengthSqr() < .99 || abs(depth - round(depth)) > .001) return false
            val under = BlockPos.containing(point.subtract(normal.scale(.02)))
            return world.getBlockState(under).isCollisionShapeFullBlock(world, under) &&
                world.getBlockState(BlockPos.containing(point.add(normal.scale(.02)))).isAir
        }

        fun paint(p: Painter, time: Double) {
            val age = time - born
            val hit = struck?.let { time - it }
            if (hit == null && (playback.ended || actor() == null)) return
            if (hit != null && normal != Vec3.ZERO) imprint(p, hit)
            if (p.eye.distanceToSqr(end) < 1.0 || age < 7 && hit == null) return
            // Lay the jaws against the face during wind-up too. A billboard would bury one side in the wall.
            val view = if (normal == Vec3.ZERO) p.eye.subtract(end).normalize() else normal
            val (u, v) = Painter.basis(view)
            val center = end.add(view.scale(if (normal == Vec3.ZERO) .55 else .22))
            if (hit == null) {
                val source = actor() ?: return
                val mouth = (source.delegate as? PosableState)?.locatorStates?.get("mouth")?.getOrigin()
                    ?.takeIf { it.distanceToSqr(source.eyePosition) < 9 } ?: source.eyePosition
                for (i in 0..15) {
                    val a = i * 2.4 + age * .13
                    val r = (i * .37 + age * .12) % 1.0
                    val point = mouth.add(u.scale(cos(a) * r * .67)).add(v.scale(sin(a) * r * .55))
                    p.pixel(point, .055 * (1 - r), if (i % 3 == 0) RIM else INK)
                }
            } else if (hit < 4) {
                // A local eclipse behind the clash, leaving the rest of the screen readable.
                for (row in -6..6) {
                    val w = sqrt(43.0 - row * row).roundToInt() * .29 * size
                    val mid = center.add(v.scale(row * .22 * size))
                    band(p, mid, u, v, w, -.11 * size, .11 * size, INK, .92 * (1 - hit / 4))
                }
                band(p, center, u, v, 2.1 * size, -.045, .045, EDGE, 1 - hit / 4)
            }
            if (hit == null || hit < 6) {
                val grow = ((age - 7) / 9).coerceIn(0.0, 1.0)
                val gap = if (hit == null) .65 + .55 * grow - .56 * ((age - 18) / 3).coerceIn(0.0, 1.0) else .28
                val opacity = if (hit == null) grow else min(1.0, (6 - hit) / 4)
                val scale = size * (.55 + .45 * grow)
                jaw(p, center, u, v, gap, scale, opacity, 0.0)
                jaw(p, center, u, v.scale(-1.0), gap, scale, opacity, .14)
            }
            if (hit != null && hit < 16) {
                for (i in 0..47) {
                    val a = i * 2.4
                    val r = (.43 + hit * (.08 + i % 7 * .032)) * size
                    val dir = u.scale(cos(a)).add(v.scale(sin(a) * .78))
                    val at = center.add(dir.scale(r)).add(0.0, -.009 * hit * hit, 0.0)
                    val width = (.04 + .018 * (i % 4)) * (1 - hit / 16)
                    val color = when (i % 5) { 0 -> EDGE; 1 -> RIM; else -> INK }
                    band(p, at, dir, view.cross(dir), width * 1.6, -width, width, color, 1.0)
                }
            }
        }

        // Stagger the lower teeth so the two rows interlock. The outer canines hang far below the incisors.
        private fun jaw(p: Painter, center: Vec3, u: Vec3, v: Vec3, gap: Double, scale: Double, alpha: Double, offset: Double) {
            val x = u.scale(scale)
            val y = v.scale(scale)
            for (i in -4..4) {
                val edge = abs(i)
                val root = center.add(x.scale(i * .30 + offset - .07)).add(y.scale(gap * (1 - .025 * edge * edge)))
                val length = when (edge) { 3 -> .78; 4 -> .24; else -> .36 + .06 * (edge % 2) }
                band(p, root, x, y, .159, -.08, .32, RIM, alpha)
                band(p, root, x, y, .16, -.10, .26, INK, alpha)
                band(p, root, x, y, .15, -.02, .055, 0x712994, alpha)
                for (j in 0..3) {
                    val width = .143 - j * .032
                    val top = -j * length / 4
                    val bottom = top - length / 4
                    band(p, root, x, y, width + .033, bottom - .04, top, INK, alpha)
                    band(p, root, x, y, width, bottom, top, if (j == 0) RIM else EDGE, alpha)
                }
            }
        }

        private fun imprint(p: Painter, age: Double) {
            val (u, v) = Painter.basis(normal)
            val fade = min(1.0, (64 - age) / 30)
            for (side in listOf(-1, 1)) for (i in -3..3) {
                val y = v.scale(side * size)
                val root = end.add(u.scale(i * .27 * size)).add(y.scale(.49 - i * i * .027))
                val depth = if (abs(i) == 3) 5 else 3
                for (j in 0 until depth) {
                    val at = root.add(y.scale(-j * .06))
                    if (!supported(at)) continue
                    val width = (.105 - j * .018) * size
                    band(p, at.add(normal.scale(.008)), u, y, width, -.03, .03, INK, fade)
                    if (age < 20) band(p, at.add(normal.scale(.01)), u, y, width * .6, -.03, .03, RIM, 1 - age / 20)
                }
            }
        }

        private fun band(p: Painter, at: Vec3, u: Vec3, v: Vec3, width: Double, low: Double, high: Double, rgb: Int, alpha: Double) {
            val a = at.add(v.scale(low))
            val b = at.add(v.scale(high))
            val w = u.scale(width)
            p.quad(a.subtract(w), a.add(w), b.add(w), b.subtract(w), rgb, alpha)
        }
    }
}
