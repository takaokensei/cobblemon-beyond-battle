package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import dev.companions.action.MoveCatalog
import dev.companions.clipBlock
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import java.util.function.ObjIntConsumer
import org.slf4j.LoggerFactory
import kotlin.math.*

private val trace = java.lang.Boolean.getBoolean("companions.trace")
private val spec = MoveCatalog.SOLAR_BEAM
private const val SUN = 0xFFF065
private const val GOLD = 0xFFAE17
private const val LIME = 0x7CD837
private const val WHITE = 0xFFFFEB

/** Solar Beam has no battle timeline in 1.8.4. Follow the same authoritative frames as the other beams. */
class SolarBeam : ClientModInitializer {
    companion object {
        private val rays = mutableMapOf<UUID, Ray>()
        private var world: ClientLevel? = null

        @JvmStatic fun lights(level: ClientLevel, add: ObjIntConsumer<BlockPos>) {
            if (level === world && Stage.enabled) rays.values.forEach { it.light(add) }
        }
    }

    private fun switchWorld(level: ClientLevel?) {
        if (world === level) return
        rays.values.forEach { it.detach() }
        rays.clear()
        world = level
    }

    override fun onInitializeClient() {
        // Fabric has one handler per payload. This entrypoint runs after FieldClient.
        @Suppress("UNCHECKED_CAST")
        val other = checkNotNull(ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>)
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            if (frame.moveId != spec.id) {
                other.receive(frame, ctx)
                return@registerGlobalReceiver
            }
            val level = ctx.client().level ?: return@registerGlobalReceiver
            switchWorld(level)
            ChargeUp.receive(level, frame)
            if (frame.canceled || frame.phase == Phase.DONE || !frame.end.lengthSqr().isFinite()) {
                val ray = rays[frame.action] ?: return@registerGlobalReceiver
                ray.detach()
                // DONE carries the stopped bit even after a full cast. Only a completed
                // recovery leaves the short-lived mark behind.
                if (!ray.completed(frame)) rays.remove(frame.action)
                return@registerGlobalReceiver
            }
            val actor = level.getEntity(frame.actorId) as? PokemonEntity ?: return@registerGlobalReceiver
            if (actor.uuid != frame.actorUuid || !actor.isAlive) return@registerGlobalReceiver
            rays.getOrPut(frame.action) { Ray(actor, level) }.receive(frame)
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            switchWorld(mc.level)
            if (!mc.isPaused) rays.values.removeIf { !it.tick() }
        }
        WorldRenderEvents.LAST.register { ctx ->
            if (rays.isEmpty() || ctx.world() !== world || !Stage.enabled) return@register
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val eye = ctx.camera().position
            Painter.marks(ctx, light = false) { rays.values.forEach { it.paint(this, eye, now) } }
            Painter.sprites(ctx, Sprite.PUFF) { rays.values.forEach { it.sparks(this, now) } }
        }
    }
}

private class Ray(val actor: PokemonEntity, val level: ClientLevel) {
    private val bodyScale = actor.moveScale()
    val playback = Playback()
    var contact: Double? = null
    private var end = Vec3.ZERO
    private var normal = Vec3.ZERO
    private var face: BlockPos? = null
    private var phaseStart = Stage.now
    private var clip: BedrockActiveAnimation? = null
    private var pose: PosableState? = null
    private var finished = false
    private var pulse = -1
    private val phase get() = playback.phase

    private fun source(): Vec3 {
        val locators = (actor.delegate as? PosableState)?.locatorStates
        for (name in listOf("flower", "special", "mouth")) {
            val p = locators?.get(name)?.getOrigin() ?: continue
            if (p.distanceToSqr(actor.eyePosition) < 9.0) return p
        }
        return actor.eyePosition.add(actor.lookAngle.scale(actor.bbWidth * 0.4))
    }

    fun receive(frame: CastFrame) {
        if (finished || frame.totalAge < playback.totalAge) return
        val old = phase
        val hit = playback.update(frame.phase, frame.phaseAge, frame.totalAge, false, frame.contact)
        end = frame.end
        if (old != phase) {
            phaseStart = Stage.now - frame.phaseAge
            if (phase == Phase.FIRE && frame.phaseAge == 0) {
                Stage.shake(source(), 0.37, 4.0)
                level.playLocalSound(actor.x, actor.eyeY, actor.z, SoundEvents.BEACON_POWER_SELECT,
                    SoundSource.NEUTRAL, 0.9f, 1.5f, false)
            }
        }
        if (!hit) return
        contact = Stage.now
        normal = frame.hitNormal.normalize()
        val block = BlockPos.containing(end.subtract(normal.scale(0.02)))
        if (level.getBlockState(block).isCollisionShapeFullBlock(level, block)) face = block
        else normal = source().subtract(end).normalize()
        Stage.shake(end, 0.65, 6.0)
        level.playLocalSound(end.x, end.y, end.z, SoundEvents.FIREWORK_ROCKET_BLAST,
            SoundSource.NEUTRAL, 0.75f, 0.76f, false)
    }

    fun completed(frame: CastFrame) = contact != null && frame.phase == Phase.DONE &&
        phase == Phase.REST && frame.totalAge - playback.totalAge + playback.phaseAge >= spec.restTicks

    fun light(add: ObjIntConsumer<BlockPos>) {
        if (finished || actor.isRemoved) return
        val start = source()
        if (phase == Phase.CHARGE) {
            add.accept(BlockPos.containing(start), (5 + (Stage.now - phaseStart) / 2).toInt().coerceIn(5, 15))
        } else if (phase == Phase.FIRE) {
            val reach = ((Stage.now - phaseStart) / spec.contactDelayTicks).coerceIn(0.0, 1.0)
            for (i in 0..4) add.accept(BlockPos.containing(start.lerp(end, reach * i / 5)), 13)
            if (contact != null) add.accept(BlockPos.containing(end.add(normal.scale(0.2))), 15)
        }
    }

    fun detach() {
        clip?.let { pose?.activeAnimations?.remove(it) }
        pose = null
        clip = null
        finished = true
    }

    fun tick(): Boolean {
        val age = Stage.now - phaseStart
        if (finished) return face != null && Stage.now - (contact ?: return false) < 47
        if (actor.isRemoved || !actor.isAlive || age > 160) {
            detach()
            return false
        }
        if (phase != Phase.CHARGE && phase != Phase.FIRE) return true
        actor.setYBodyRot(actor.yHeadRot)
        if (clip == null) {
            val current = actor.delegate as? PosableState
            if (current?.currentModel != null) {
                val animation = RetimedClips.of(spec.id, actor.pokemon.species.showdownId())
                    ?: BedrockAnimationRepository.tryGetAnimation("companions_solar", "animation.companions_solar.solarbeam")
                if (animation != null) {
                    val active = BedrockActiveAnimation(animation)
                    current.addActiveAnimation(active)
                    active.startedSeconds -= (age.toFloat() + if (phase == Phase.FIRE) spec.chargeTicks else 0) / 20f
                    pose = current
                    clip = active
                    if (trace) LoggerFactory.getLogger("companions").info("FieldLab Solar Beam recoil attached age={}", age)
                }
            }
        }
        if (phase == Phase.CHARGE) {
            val step = (age.toInt() / 7).coerceAtMost(2)
            if (pulse < step) {
                pulse = step
                level.playLocalSound(actor.x, actor.eyeY, actor.z, SoundEvents.AMETHYST_BLOCK_HIT,
                    SoundSource.NEUTRAL, 0.75f, 0.75f + 0.35f * step, false)
            }
        }
        return true
    }

    fun paint(p: Painter, eye: Vec3, now: Double) {
        if (!p.near(end, 64.0)) return
        val age = now - phaseStart
        if (!finished && (phase == Phase.CHARGE || phase == Phase.FIRE)) {
            val start = source()
            val clip = clipBlock(actor, start, end)
            val target = if (clip.type == HitResult.Type.MISS) end else clip.location
            val axis = target.subtract(start).normalize()
            val side = axis.cross(eye.subtract(start)).normalize()
            if (phase == Phase.CHARGE) {
                val size = 0.085 + 0.061 * floor(age.coerceIn(0.0, 20.0) / 7) + 0.015 * sin(age * 1.8)
                p.star(start.add(axis.scale(0.17)), eye, size * bodyScale, age)
            } else {
                val reach = (age / spec.contactDelayTicks).coerceIn(0.0, 1.0)
                val tip = start.lerp(target, reach)
                val width = bodyScale * (0.35 + 0.072 * cos(age * 1.4)) * ((spec.emitTicks - age) / 3).coerceIn(0.0, 1.0)
                p.shaft(start, tip, side, width, age)
                p.star(start, eye, width * 0.78, age)
            }
        }
        val t = now - (contact ?: return)
        if (t < 12) p.star(end.add(normal.scale(0.09)), eye, bodyScale * (0.55 + 0.53 * exp(-t * 0.32)) * (1 - t / 12), t)
        // Short shafts race out along the surface and shed flecks as they break apart.
        if (t < 10) {
            val (u, v) = Painter.basis(normal)
            for (k in 0 until 13) {
                val direction = u.scale(cos(k * 2.4)).add(v.scale(sin(k * 2.4)))
                val tangent = normal.cross(direction)
                val progress = (t / 10).coerceIn(0.0, 1.0)
                val reach = (1 - (1 - progress).pow(3)) * (0.8 + (k % 4) * 0.41)
                val origin = end.add(normal.scale(0.08 + 0.28 * sin(progress * PI)))
                val length = (1 - progress) * 0.27
                val tip = origin.add(direction.scale(reach))
                p.tile(tip, direction.scale(length), tangent.scale(length * 0.24), if (k % 2 == 0) SUN else LIME)
                p.tile(tip.add(direction.scale(length)), tangent.scale(length * 0.3), direction.scale(length * 0.3), WHITE)
            }
        }
        val block = face ?: return
        if (t >= 47 || !level.getBlockState(block).isCollisionShapeFullBlock(level, block)) return
        val (x, y) = Painter.basis(normal)
        val center = end.add(normal.scale(0.012))
        val fade = ((47 - t) / 31).coerceIn(0.0, 1.0)
        for (i in -4..4) for (j in -4..4) {
            val r = i * i + j * j
            if (r > 17 || r > 5 && i != 0 && j != 0 && abs(i) != abs(j)) continue
            val at = center.add(x.scale(i * 0.105)).add(y.scale(j * 0.105))
            val under = BlockPos.containing(at.subtract(normal.scale(0.03)))
            if (under != block && !level.getBlockState(under).isCollisionShapeFullBlock(level, under)) continue
            p.tile(at, x.scale(0.052), y.scale(0.052), if (r < 4) SUN else GOLD, fade * 0.86)
        }
    }

    fun sparks(p: Painter, now: Double) {
        if (!p.near(end, 64.0)) return
        val age = now - phaseStart
        if (!finished && phase == Phase.CHARGE) {
            val hub = source()
            for (i in 0 until 36) {
                val t = ((age + i * 3.78) % 11) / 11
                val angle = i * 2.4 + t * 0.65
                val r = (1 - t) * (0.7 + i % 4 * 0.26)
                val at = hub.add(r * cos(angle), (1 - t) * (0.38 + i % 5 * 0.31), r * sin(angle))
                p.sprite(Sprite.PUFF, at, 0.045 + 0.05 * t, 0.2 + t * 0.48, i, if (i % 3 == 0) LIME else SUN)
            }
        }
        val t = now - (contact ?: return)
        if (t !in 0.0..23.0) return
        val (u, v) = Painter.basis(normal)
        for (i in 0 until 60) {
            val f = (t - i % 7) / (9 + i % 9)
            if (f !in 0.0..1.0) continue
            val a = i * 2.4
            val r = (2 * f - f * f) * (0.48 + i % 8 * 0.18)
            val at = end.add(u.scale(r * cos(a))).add(v.scale(r * sin(a)))
                .add(normal.scale(0.08 + sin(PI * f) * (0.12 + i % 6 * 0.11)))
            p.sprite(Sprite.PUFF, at, 0.118 - 0.068 * f, 0.31 + f * 0.55, i, when (i % 3) { 0 -> LIME; 1 -> SUN; else -> WHITE })
        }
    }
}

private fun Painter.tile(p: Vec3, x: Vec3, y: Vec3, rgb: Int, opacity: Double = 1.0) =
    quad(p.subtract(x).subtract(y), p.add(x).subtract(y), p.add(x).add(y), p.subtract(x).add(y), rgb, opacity)

private fun Painter.star(center: Vec3, eye: Vec3, size: Double, age: Double) {
    val (u, v) = Painter.basis(eye.subtract(center).normalize())
    for (i in 0..7) {
        val angle = i * PI / 4
        val length = size * (if (i % 2 == 0) 1.9 else 1.1) * (1 + 0.13 * cos(age * 2 + i))
        val ray = u.scale(cos(angle)).add(v.scale(sin(angle)))
        val side = u.scale(-sin(angle)).add(v.scale(cos(angle)))
        for (step in 1..4) {
            tile(center.add(ray.scale(step * length / 4)), ray.scale(length / 7),
                side.scale(size * (5 - step) / 12), if (step < 3) SUN else GOLD)
        }
    }
    tile(center, u.scale(size * 0.8), v.scale(size * 0.8), SUN)
    tile(center, u.scale(size * 0.57), v.scale(size * 0.57), WHITE)
}

private fun Painter.shaft(a: Vec3, b: Vec3, side: Vec3, radius: Double, age: Double) {
    val count = ceil(a.distanceTo(b) * 7).toInt().coerceIn(1, 120)
    for (i in 0 until count) {
        val f = i.toDouble() / count
        val start = a.lerp(b, f)
        val end = a.lerp(b, (i + 1.0) / count)
        val wave = cos(i * 0.46 - age * 1.32)
        val width = radius * (0.44 + 0.63 * f + 0.12 * wave)
        fun band(size: Double, rgb: Int) {
            val w = side.scale(width * size)
            quad(start.subtract(w), start.add(w), end.add(w), end.subtract(w), rgb, 1.0)
        }
        band(1.42, LIME)
        band(1.19, if (wave > 0.5) SUN else GOLD)
        band(0.95, SUN)
        band(0.52 + wave * 0.14, WHITE)
        if (wave > 0.35) {
            val offset = side.scale(width * (1.65 + 0.25 * wave) * if (i % 14 < 7) -1 else 1)
            tile(start.lerp(end, 0.5).add(offset), end.subtract(start).scale(0.5), side.scale(0.038), SUN)
        }
    }
}
