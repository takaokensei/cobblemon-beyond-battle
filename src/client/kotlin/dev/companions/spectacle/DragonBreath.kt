package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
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
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.*

/** Keep the installed timeline. Only server contact can trigger the burst and leave a scar. */
object DragonBreath {
    private val casts = linkedMapOf<UUID, Breath>()
    private const val HOT = 0xFFE6A1
    private const val ROSE = 0xFF3B8F
    private const val VIOLET = 0xA300FF
    private const val INDIGO = 0x3E00C7

    @JvmStatic fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (frame.moveId != "dragonbreath" || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val world = ctx.client().level ?: return@registerGlobalReceiver
            val cast = casts[frame.action]
            if (cast != null && cast.world === world) cast.receive(frame)
            else if (!frame.canceled && (frame.phase == Phase.CHARGE || (frame.phase == Phase.AIM && frame.power > 0f))) {
                casts[frame.action] = Breath(world, frame).also { it.receive(frame) }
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
            Painter.sprites(ctx, Sprite.PUFF) { visible.forEach { it.jet(this, time) } }
            Painter.marks(ctx, false) { visible.forEach { it.scar(this, time) } }
        }
    }

    private class Breath(val world: ClientLevel, private val first: CastFrame) {
        private val bodyScale = actor().moveScale()
        private val playback = Playback()
        private val createdAt = Stage.now
        private var born: Double? = if (first.phase == Phase.AIM) null else Stage.now - first.phaseAge
        private var holdPower = first.power.toDouble().coerceIn(0.0, 1.0)
        private var struck: Double? = null
        private var released = false
        private var normal = Vec3.ZERO
        var end = first.end
            private set

        private fun scarLife(): Double = 58.0 + 52.0 * holdPower

        private fun actor() = (world.getEntity(first.actorId) as? PokemonEntity)?.takeIf {
            it.uuid == first.actorUuid && it.isAlive && !it.isInvisible && !it.isRemoved
        }

        fun receive(frame: CastFrame) {
            if (frame.totalAge < playback.totalAge || frame.actorUuid != first.actorUuid) return
            if (frame.phase != Phase.FIRE && struck == null) {
                val p = frame.power.toDouble().coerceIn(0.0, 1.0)
                if (p > holdPower) holdPower = p
            }
            if (born == null && (frame.phase == Phase.CHARGE || frame.phase == Phase.FIRE)) {
                born = Stage.now - frame.phaseAge
            }
            val hit = playback.update(frame.phase, frame.phaseAge, frame.totalAge, frame.canceled, frame.contact)
            if (playback.ended || struck != null) return
            end = frame.end
            if (hit && actor() != null) {
                struck = Stage.now
                normal = frame.hitNormal.normalize()
                Stage.shake(end, 0.52 * (1.0 + 0.72 * holdPower), 5.0 + 3.0 * holdPower)
                world.playLocalSound(end.x, end.y, end.z, SoundEvents.DRAGON_FIREBALL_EXPLODE,
                    SoundSource.NEUTRAL, (0.52f + 0.28f * holdPower.toFloat()).coerceAtMost(1f), 1.45f - 0.25f * holdPower.toFloat(), false)
            }
        }

        fun tick(): Boolean {
            struck?.let { return Stage.now - it < scarLife() }
            val source = actor() ?: return false
            if (playback.ended) return false
            val b = born ?: return Stage.now - createdAt <= 180
            val age = Stage.now - b
            if (age > 70) return false
            if (!released && age >= RELEASE) {
                released = true
                Stage.shake(source.eyePosition, 0.22 * (1.0 + 0.65 * holdPower), 3.0 + 2.0 * holdPower)
                world.playLocalSound(source.x, source.eyeY, source.z, SoundEvents.ENDER_DRAGON_SHOOT,
                    SoundSource.NEUTRAL, (0.55f + 0.25f * holdPower.toFloat()).coerceAtMost(1f), 1.28f - 0.22f * holdPower.toFloat(), false)
            }
            return true
        }

        private fun supported(p: Vec3): Boolean {
            val depth = p.dot(normal)
            if (abs(depth - round(depth)) > 0.001) return false
            val under = BlockPos.containing(p.subtract(normal.scale(0.02)))
            return world.getBlockState(under).isCollisionShapeFullBlock(world, under) &&
                world.getBlockState(BlockPos.containing(p.add(normal.scale(0.02)))).isAir
        }

        // Three tapered, staggered furrows (wider and longer when charged). Cool from the outer tips back to contact.
        fun scar(p: Painter, time: Double) {
            val age = time - (struck ?: return)
            val life = scarLife()
            if (age >= life || !supported(end)) return
            val (u, v) = Painter.basis(normal)
            val quadSize = 0.047 * (1.0 + 0.22 * holdPower)
            val x = u.scale(quadSize)
            val y = v.scale(quadSize)
            val maxRadius = 6.0 + 3.0 * holdPower
            val stepLimit = 6 + (3 * holdPower).roundToInt()
            val laneLimit = if (holdPower >= 0.5) 2 else 1
            val heatScale = 1.0 + 0.9 * holdPower
            for (lane in -laneLimit..laneLimit) for (step in -stepLimit..stepLimit) {
                val radius = abs(step) + 1.5 * abs(lane)
                if (radius > maxRadius || age < radius * 0.65) continue
                val offset = lane * 3 + floor(step * 0.52)
                val point = end.add(u.scale(offset * 0.09375)).add(v.scale(step * 0.09375))
                if (!supported(point)) continue
                val at = point.add(normal.scale(0.008))
                val heat = (age - radius * 0.65) / heatScale
                val color = when {
                    heat < 2 -> HOT
                    heat < 7 -> ROSE
                    heat < 15 -> VIOLET
                    else -> 0x321142
                }
                val alpha = ((life - age - radius * 3) / (18 + 10 * holdPower)).coerceIn(0.0, 0.94)
                p.quad(at.subtract(x).subtract(y), at.add(x).subtract(y), at.add(x).add(y), at.subtract(x).add(y), color, alpha)
            }
        }

        fun jet(p: Painter, time: Double) {
            if (!p.near(end, 64.0)) return
            struck?.let { burst(p, time - it) }
            if (playback.ended || playback.phase == Phase.REST) return
            val source = actor() ?: return
            val points = (source.delegate as? PosableState)?.locatorStates
            val from = (points?.get("mouth") ?: points?.get("special"))?.getOrigin()
                ?.takeIf { it.distanceToSqr(source.eyePosition) < 9.0 } ?: source.eyePosition
            val target = clipBlock(source, from, end).location
            val delta = target.subtract(from)
            if (delta.length() !in 0.1..40.0) return
            val (u, v) = Painter.basis(delta.normalize())
            val b = born
            if (b == null) {
                // Holding G: draw hot violet/rose energy straight into the mouth.
                if (holdPower <= 0.0) return
                val holdAge = time - createdAt
                val motes = 16 + (20 * holdPower).toInt()
                for (i in 0 until motes) {
                    val f = (holdAge + i * 2.17) % 9 / 9
                    val angle = i * 2.4 + f * 1.5
                    val r = (1 - f) * (0.35 + holdPower * 0.72)
                    val point = from.add(u.scale(r * cos(angle))).add(v.scale(r * sin(angle)))
                    p.sprite(Sprite.PUFF, point, (0.05 + 0.08 * f * holdPower) * (1.0 + 0.35 * holdPower), 0.2 + f * 0.35, i,
                        if (f > 0.72) HOT else if (i % 2 == 0) ROSE else VIOLET)
                }
                p.sprite(Sprite.PUFF, from, 0.08 + holdPower * 0.26 + 0.03 * sin(holdAge * 1.1), 0.32, 0, HOT)
                return
            }
            val age = time - b
            val endAge = IMPACT + 6 + 4.0 * holdPower
            if (age >= endAge) return
            if (age < RELEASE) {
                val strength = (age / RELEASE).coerceIn(0.0, 1.0)
                val count = 23 + (16 * holdPower).toInt()
                for (i in 0..count) {
                    val f = (age + i * 2.17) % 9 / 9
                    val angle = i * 2.4 + f * 1.5
                    val r = (1 - f) * (0.35 + strength * 0.6) * (1.0 + 0.35 * holdPower)
                    val point = from.add(u.scale(r * cos(angle))).add(v.scale(r * sin(angle)))
                    p.sprite(Sprite.PUFF, point, (0.05 + 0.075 * f * strength) * (1.0 + 0.45 * holdPower), 0.2 + f * 0.35, i,
                        if (f > 0.75) HOT else if (i % 2 == 0) ROSE else VIOLET)
                }
                p.sprite(Sprite.PUFF, from, 0.08 + strength * strength * 0.23 * (1.0 + 0.85 * holdPower), 0.32, 0, HOT)
                return
            }
            val reach = if (struck != null) 1.0 else ((age - RELEASE) / (IMPACT - RELEASE)).coerceIn(0.0, 0.97)
            val power = ((endAge - age) / (3 + 2 * holdPower)).coerceIn(0.0, 1.0)
            val thickScale = bodyScale * (1.0 + 0.78 * holdPower)
            // Tight cream core and two broken, counter-rotating plumes. Keep the tip on the clipped ray.
            val steps = ceil(delta.length() * 8).toInt().coerceIn(10, 112)
            for (i in 0..steps) {
                val f = i.toDouble() / steps
                if (f > reach) break
                val point = from.add(delta.scale(f))
                val beat = age * 1.16 - f * 18
                val width = (0.096 + 0.27 * f) * (1 + 0.25 * cos(beat)) * power * thickScale
                p.sprite(Sprite.PUFF, point, width, 0.23 + f * 0.31, i, if (f < 0.5) HOT else ROSE)
                for (side in -1..1 step 2) {
                    val angle = side * (f * 13 - age * 0.78) + side * 1.57
                    val r = width * (1.1 + 0.4 * sin(beat + side))
                    val edge = point.add(u.scale(r * cos(angle))).add(v.scale(r * sin(angle)))
                    p.sprite(Sprite.PUFF, edge, width * (0.75 + 0.15 * holdPower), 0.27 + f * 0.41, i + side,
                        if (f < 0.28) ROSE else if (cos(beat) > 0) VIOLET else INDIGO)
                }
                if (holdPower >= 0.45 && i % 2 == 0) {
                    val coreAngle = -age * 0.95 + f * 15
                    val coreOffset = width * 0.52
                    val inner = point.add(u.scale(coreOffset * cos(coreAngle))).add(v.scale(coreOffset * sin(coreAngle)))
                    p.sprite(Sprite.PUFF, inner, width * 0.58, 0.22 + f * 0.28, i + 7, if (f < 0.65) HOT else ROSE)
                }
            }
        }

        private fun burst(p: Painter, t: Double) {
            val burstLife = 21.0 + 10.0 * holdPower
            if (t !in 0.0..burstLife) return
            val (u, v) = Painter.basis(normal)
            if (t < 5 + 3 * holdPower) {
                p.sprite(
                    Sprite.PUFF,
                    end.add(normal.scale(0.2)),
                    (0.86 - t * (0.13 - 0.03 * holdPower)) * (1.0 + 0.6 * holdPower),
                    (0.19 + t * (0.1 / (1.0 + 0.5 * holdPower))).coerceIn(0.0, 0.95),
                    1,
                    HOT,
                )
            }
            val count = 63 + (32 * holdPower).toInt()
            val reachScale = 1.0 + 0.42 * holdPower
            val sizeScale = bodyScale * (1.0 + 0.38 * holdPower)
            for (i in 0..count) {
                val f = (t - (i % 4) * 0.6) / ((10 + i % 10) * (1.0 + 0.35 * holdPower))
                if (f !in 0.0..1.0) continue
                val angle = i * 2.4
                val reach = f * (2 - f) * (0.6 + 0.19 * (i % 7)) * reachScale
                val at = end.add(u.scale(cos(angle) * reach)).add(v.scale(sin(angle) * reach))
                    .add(normal.scale(0.14 + sin(f * PI) * (0.25 + i % 5 * 0.15) * (1.0 + 0.28 * holdPower)))
                val color = when {
                    f < 0.18 -> HOT
                    f < 0.37 -> ROSE
                    f < 0.64 -> VIOLET
                    else -> INDIGO
                }
                p.sprite(Sprite.PUFF, at, (0.14 + 0.045 * (i % 4)) * sizeScale * (1 - f), 0.21 + f * 0.67, i, color)
            }
        }
    }

    // Pinned field trace: impact=30 end=44. The installed actor pilot starts 0.25 s before contact.
    private const val IMPACT = 30.0
    private const val RELEASE = IMPACT - 5
}
