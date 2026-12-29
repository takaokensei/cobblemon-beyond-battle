package dev.companions.spectacle

import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import dev.companions.clipBlock
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.*

/** The server owns movement, sound and the single damage event. Only the steel afterimage rushes. */
object BulletPunch {
    private val casts = linkedMapOf<UUID, Strike>()
    // 1.23 s in Cobblemon 1.8.4. Never predict the impact from this delay.
    private const val CONTACT = 25
    private val hits = doubleArrayOf(0.0, 1.8, 3.6, 6.0)
    // 60 Hz, exported with tools/blender/steel_burst.py. Eight ticks from recoil to full reach.
    private val travel = doubleArrayOf(
        .14, .1385, .1341, .1272, .1183, .1076, .0956, .0826, .0689, .055, .0413, .0284,
        .0171, .0081, .0021, .0, .003, .0237, .08, .2134, .4192, .6453, .84, .9604, 1.0
    )

    @JvmStatic fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (frame.moveId != "bulletpunch" || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val world = ctx.client().level ?: return@registerGlobalReceiver
            if (frame.canceled) {
                // A confirmed hit can share a client tick with DONE. Only discard the wind-up.
                if (casts[frame.action]?.landed() != true) casts.remove(frame.action)
                return@registerGlobalReceiver
            }
            if (frame.phase == Phase.CHARGE && frame.action !in casts) {
                casts[frame.action] = Strike(world, frame)
                if (casts.size > 8) casts.remove(casts.keys.first())
            }
            casts[frame.action]?.receive(frame)
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            casts.values.removeIf { it.world !== mc.level || !it.live() }
        }
        WorldRenderEvents.LAST.register render@{ ctx ->
            if (casts.isEmpty()) return@render
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val visible = casts.values.filter { it.world === ctx.world() && it.prepare(now) }
            if (visible.isEmpty()) return@render
            Painter.sprites(ctx, Sprite.FIST) { visible.forEach { it.fists(this, now) } }
            Painter.marks(ctx, true) { visible.forEach { it.flashes(this, now) } }
            Painter.marks(ctx, false) { visible.forEach { it.dent(this, now) } }
        }
    }

    private class Strike(val world: ClientLevel, private val first: CastFrame) {
        private val bodyScale = actor().moveScale()
        private val born = Stage.now - first.phaseAge
        private val playback = Playback()
        private var aim = first.end
        private var start = Vec3.ZERO
        private var stop = Vec3.ZERO
        private var normal = Vec3.ZERO
        private var wall: BlockPos? = null
        private var surface: net.minecraft.world.level.block.state.BlockState? = null
        private var impact: Double? = null

        private fun actor() = (world.getEntity(first.actorId) as? LivingEntity)?.takeIf {
            it.uuid == first.actorUuid && it.isAlive && !it.isInvisible && !it.isRemoved
        }

        fun receive(frame: CastFrame) {
            if (first.actorUuid != frame.actorUuid || playback.totalAge > frame.totalAge || impact != null) return
            aim = frame.end
            if (playback.update(frame.phase, frame.phaseAge, frame.totalAge, frame.canceled, frame.contact) && trace()) {
                surface = wall?.let { world.getBlockState(it) }
                impact = Stage.now
                Stage.shake(stop, .36, 4.0)
            }
        }

        fun landed() = impact != null

        fun live() = impact?.let { Stage.now - it < 44 } ?:
            (!playback.ended && Stage.now - born < CONTACT + 8 && actor() != null)

        // A mob aim is its centre. Stop at the entry plane instead, even when another body steps in.
        private fun trace(): Boolean {
            val source = actor() ?: return false
            start = source.eyePosition
            val delta = aim.subtract(start)
            if (delta.lengthSqr() !in .04..36.0) return false
            val ray = delta.normalize()
            val beyond = aim.add(ray.scale(.035))
            val hit = clipBlock(source, start, beyond)
            wall = null
            normal = ray.scale(-1.0)
            stop = aim
            if (hit.type == HitResult.Type.BLOCK) {
                if (hit.location.distanceToSqr(aim) > .01) return false
                wall = hit.blockPos
                normal = Vec3.atLowerCornerOf(hit.direction.normal)
                stop = hit.location
            }
            for (body in world.getEntitiesOfClass(LivingEntity::class.java, AABB(start, beyond).inflate(.1)) {
                it !== source && it.isAlive && !it.isSpectator && it.isPickable
            }) {
                val box = body.boundingBox.inflate(.02)
                if (box.contains(start)) return false
                val entry = box.clip(start, beyond).orElse(null) ?: continue
                if (start.distanceToSqr(entry) < start.distanceToSqr(stop)) {
                    if (!box.inflate(.15).contains(aim)) return false
                    stop = entry
                    normal = ray.scale(-1.0)
                    wall = null
                }
            }
            return start.distanceToSqr(stop) > .04
        }

        fun prepare(time: Double): Boolean {
            if (impact != null) return true
            return time - born in (CONTACT - 8.0)..CONTACT.toDouble() && trace()
        }

        private fun progress(time: Double): Double {
            val sample = ((time - born - CONTACT + 8) * 3).coerceIn(.0, 24.0)
            val i = min(23, sample.toInt())
            return travel[i] + (travel[i + 1] - travel[i]) * (sample - i)
        }

        fun fists(p: Painter, time: Double) {
            val at = impact
            if (at == null) {
                val t = progress(time)
                val clearance = start.subtract(stop).dot(normal)
                if (clearance < .32) return
                val point = start.lerp(stop, t * (1 - .32 / clearance))
                p.sprite(Sprite.FIST, point, .21 * bodyScale, .22 + .35 * t, rgb = 0xC2EEFF)
                return
            }
            val side = Painter.basis(normal).first
            for ((i, beat) in hits.withIndex()) {
                val age = (time - at - beat) / 2.4
                if (age !in 0.0..1.0) continue
                val point = stop.add(normal.scale(.38)).add(side.scale(if (i == 3) .0 else if (i % 2 == 0) .16 else -.16))
                p.sprite(Sprite.FIST, point, bodyScale * (if (i == 3) .26 else .18), age, rgb = 0xB8DFFF)
            }
        }

        fun flashes(p: Painter, time: Double) {
            val (u, v) = Painter.basis(normal)
            val at = impact
            if (at == null) {
                val flash = (1 - abs(time - born - CONTACT + 4) / 2.0).coerceAtLeast(.0)
                if (flash <= 0) return
                val center = start.lerp(stop, progress(time))
                for (axis in listOf(u, v)) {
                    val length = axis.scale(bodyScale * flash * if (axis == u) .56 else .32)
                    val width = axis.cross(normal).scale(.046 * bodyScale)
                    p.quad(center.subtract(length), center.add(width), center.add(length), center.subtract(width), 0xC1F6FF, flash)
                }
                return
            }
            for ((i, beat) in hits.withIndex()) {
                val last = i == hits.lastIndex
                val t = (time - at - beat) / if (last) 8.0 else 4.0
                if (t !in 0.0..1.0) continue
                val root = stop.add(normal.scale(.055))
                val count = if (last) 21 else 11
                for (k in 0 until count) {
                    val angle = k * 2 * PI / count + i * .71
                    val out = u.scale(cos(angle)).add(v.scale(sin(angle)))
                    val reach = bodyScale * (if (last) 1.12 else .64) * (.68 + .1 * (k % 5))
                    val velocity = out.scale(reach).add(normal.scale(.14 + .09 * (k % 4)))
                    val head = root.add(velocity.scale(.2 + t * (2 - t)))
                    val tail = root.add(velocity.scale(max(.0, t * 1.3 - .25)))
                    val edge = head.lerp(tail, .64)
                    val width = out.cross(normal).scale(bodyScale * (1 - t) * if (last) .042 else .025)
                    val color = if (t < .24) 0xFFFFFF else if (k % 3 == 0) 0xFFAD43 else 0x77CBFF
                    p.quad(tail, edge.add(width), head, edge.subtract(width), color, 1 - t*t)
                }
            }
        }

        fun dent(p: Painter, time: Double) {
            val face = wall ?: return
            val t = (time - (impact ?: return) - hits.last()) / 38
            if (t !in .0..1.0 || !world.hasChunkAt(face) || world.getBlockState(face) != surface ||
                surface?.isCollisionShapeFullBlock(world, face) != true) return
            val (u, v) = Painter.basis(normal)
            val center = stop.add(normal.scale(.009))
            val alpha = .82 * (1 - t*t)
            for (x in -4..4) for (y in -4..4) {
                val r = x*x + y*y
                if (r > 17) continue
                val point = center.add(u.scale(x * .061)).add(v.scale(y * .061))
                if (BlockPos.containing(point.subtract(normal.scale(.02))) != face) continue
                val a = u.scale(.031)
                val b = v.scale(.031)
                val color = when {
                    r < 5 -> 0x121B2A
                    r < 11 -> 0x37465E
                    y < 0 -> 0xC9EDFF
                    else -> 0x23304A
                }
                p.quad(point.subtract(a).subtract(b), point.add(a).subtract(b),
                    point.add(a).add(b), point.subtract(a).add(b), color, alpha)
            }
        }
    }
}
