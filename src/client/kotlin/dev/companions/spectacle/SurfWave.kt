package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.SurfProfile
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sin

object SurfWave {
    private val waves = linkedMapOf<UUID, Wave>()

    @JvmStatic fun lift(actor: PokemonEntity, partial: Float): Double =
        waves.values.firstOrNull { it.actor === actor }?.lift(Stage.now + partial) ?: 0.0

    @JvmStatic fun register() {
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            if (frame.moveId != "surf") {
                previous?.receive(frame, ctx)
                return@registerGlobalReceiver
            }
            val world = ctx.client().level ?: return@registerGlobalReceiver
            ChargeUp.receive(world, frame)
            if (frame.canceled || frame.phase == Phase.DONE || !Stage.enabled) {
                waves.remove(frame.action)?.detach()
                return@registerGlobalReceiver
            }
            if (frame.phase == Phase.APPROACH || frame.phase == Phase.AIM && frame.power <= 0f) return@registerGlobalReceiver
            val actor = world.getEntity(frame.actorId) as? PokemonEntity ?: return@registerGlobalReceiver
            if (actor.uuid != frame.actorUuid || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            waves.getOrPut(frame.action) { Wave(world, actor) }.receive(frame)
            if (waves.size > 8) waves.remove(waves.keys.first())?.detach()
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            waves.values.removeIf {
                val remove = !Stage.enabled || it.world !== mc.level || !it.actor.isAlive ||
                    it.actor.isRemoved || Stage.now - it.updated > 30
                if (remove) it.detach()
                remove
            }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (waves.isEmpty()) return@draw
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            Painter.marks(ctx, false) { waves.values.forEach { it.paint(this, now, false) } }
            Painter.sprites(ctx, Sprite.FOAM) { waves.values.forEach { it.paint(this, now, true) } }
        }
    }

    private class Wave(val world: ClientLevel, val actor: PokemonEntity) {
        private var phase = Phase.APPROACH
        private var power = 0f
        private var forward = Vec3.ZERO
        private var front = actor.position()
        private var previous = front
        private var burst: Double? = null
        private val trail = mutableListOf<Vec3>()
        private var animation: BedrockActiveAnimation? = null
        private var pose: PosableState? = null
        var updated = Stage.now
            private set

        private fun sound(at: Vec3, event: SoundEvent, volume: Float, pitch: Float) {
            if (!actor.isSilent) world.playLocalSound(at.x, at.y, at.z, event, SoundSource.NEUTRAL,
                volume, pitch + actor.random.nextFloat() * 0.08f, false)
        }

        fun receive(frame: CastFrame) {
            updated = Stage.now
            power = frame.power
            if (phase == Phase.APPROACH) sound(actor.position(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 0.45f, 1.2f)
            if (frame.phase == Phase.FIRE || frame.phase == Phase.REST) {
                forward = frame.hitNormal
                previous = front
                front = frame.end
                if (phase != Phase.FIRE && frame.phase == Phase.FIRE)
                    sound(front, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6f + power * 0.4f, 1.12f - power * 0.4f)
                if (burst == null && frame.phase == Phase.FIRE) {
                    trail.add(front)
                    if (frame.phaseAge % 6 == 3) sound(front, SoundEvents.PLAYER_SWIM, 0.48f, 0.9f)
                }
                if (burst == null && (frame.contact || frame.phase == Phase.REST)) {
                    burst = updated
                    sound(front, SoundEvents.GENERIC_SPLASH, 0.65f + power * 0.45f, 0.95f - power * 0.36f)
                    Stage.shake(front, 0.12 + power * 0.5, 4.0)
                }
            } else {
                front = actor.position()
                previous = front
                forward = frame.end.subtract(front).multiply(1.0, 0.0, 1.0).normalize()
            }
            phase = frame.phase
            if (animation == null && (phase == Phase.CHARGE || phase == Phase.FIRE)) {
                val state = actor.delegate as? PosableState ?: return
                val species = actor.pokemon.species.showdownId()
                val group = "companions_$species"
                val clip = BedrockAnimationRepository.tryGetAnimation(group, "animation.$group.surf")
                    // Generated entries are emitted only for rigs with one compatible model.
                    // The experiment pack is absent from normal builds until visual approval.
                    ?: BedrockAnimationRepository.tryGetAnimation("companions_surf_generated",
                        "animation.companions_surf_generated.$species")
                    ?: BedrockAnimationRepository.tryGetAnimation("companions_surf",
                        "animation.companions_surf.surf") ?: return
                pose = state
                animation = BedrockActiveAnimation(clip).also {
                    state.addActiveAnimation(it)
                    it.startedSeconds -= (frame.phaseAge + if (phase == Phase.FIRE) 8 else 0) / 20f
                }
            }
        }

        fun detach() { animation?.let { pose?.activeAnimations?.remove(it) } }

        private fun size(now: Double): Double = when (phase) {
            Phase.AIM -> 0.14 + power * 0.32
            Phase.CHARGE -> 0.46 + 0.35 * ((now - updated) / 8).coerceIn(0.0, 1.0)
            else -> burst?.let { (1 - (now - it) / 6).coerceIn(0.0, 1.0) } ?: 1.0
        }

        fun lift(now: Double): Double {
            if (actor.position().distanceToSqr(front) > 4) return 0.0
            return SurfProfile.height(power) * size(now) * 0.69
        }

        fun paint(p: Painter, now: Double, spray: Boolean) {
            if (!p.near(front, 64.0)) return
            val side = Vec3(-forward.z, 0.0, forward.x)
            val center = previous.lerp(front, (now - updated).coerceIn(0.0, 1.0))
            val scale = size(now)
            val radius = SurfProfile.radius(power)
            val height = SurfProfile.height(power) * scale
            val elapsed = burst?.let { now - it } ?: 0.0
            if (!spray) {
                // Short staggered tiles stay on the sampled ground after the water has passed.
                val fade = (1 - elapsed / 12).coerceIn(0.0, 1.0)
                trail.forEachIndexed { i, at ->
                    val a = at.add(0.0, 0.014, 0.0)
                    val across = side.scale(radius * (0.62 + 0.15 * sin(i * 3.7)) * fade)
                    val along = forward.scale(0.34)
                    p.quad(a.subtract(across).subtract(along), a.add(across).subtract(along),
                        a.add(across).add(along), a.subtract(across).add(along), 0x317ab0, 0.38 * fade)
                }
            }
            if (elapsed > 9 || !spray && scale <= 0) return
            if (!spray && (phase == Phase.AIM || phase == Phase.CHARGE)) {
                // Little streams close in from both sides while the water rises.
                for (i in 0 until 18) {
                    val t = (now * 0.08 + i * 0.37) % 1
                    val from = side.scale((if (i % 2 == 0) 1 else -1) * radius * (1.25 - t))
                    val at = center.add(from).add(forward.scale(sin(i * 2.2) * (1 - t)))
                    p.pixel(at.add(0.0, 0.06 + t * t * height, 0.0), 0.045 + 0.04 * t, 0x8cefff)
                }
            }
            val lanes = 10 + (power * 12).toInt()
            for (i in 0 until lanes) {
                val u = (2.0 * i + 1) / lanes - 1
                val at = center.add(side.scale(u * radius))
                val h = height * (1 - 0.32 * u * u + 0.055 * sin(i * 2.4 + now * 0.8))
                val depth = (0.42 + 0.5 * power) * scale
                fun point(z: Double, y: Double) = at.add(forward.scale(z * depth)).add(0.0, h * y, 0.0)
                if (spray) {
                    val t = if (burst == null) (now * 0.14 + i * 0.618) % 1 else elapsed / 9
                    val foam = point(0.34, 0.96)
                    p.sprite(Sprite.FOAM, foam, 0.23 + power * 0.14, t, i % 4)
                    val drop = foam.add(forward.scale(t * if (burst == null) 0.45 else -0.7))
                        .add(side.scale(u * t * 0.56)).add(0.0, 4 * t * (1 - t) * (0.24 + power * 0.66), 0.0)
                    p.sprite(Sprite.FOAM, drop, 0.11 + 0.09 * abs(sin(i.toDouble())), t, i % 4)
                } else {
                    val edge = side.scale(radius / lanes)
                    fun band(a: Vec3, b: Vec3, color: Int) =
                        p.quad(a.subtract(edge), a.add(edge), b.add(edge), b.subtract(edge), color, 0.84)
                    val back = point(-1.65, 0.02)
                    val shoulder = point(-0.48, 0.76)
                    val lip = point(0.22, 1.0)
                    val curl = point(0.54, 0.80 + 0.08 * sin(now + i))
                    band(back, shoulder, if (i % 3 == 0) 0x2178c3 else 0x1661af)
                    band(shoulder, lip, 0x32bce4)
                    band(lip, curl, 0xc8faff)
                    band(curl, point(0.35, 0.64), 0x87e8ff)
                    band(point(-0.1, 0.87), point(0.55, 0.0), 0x268ed4)
                }
            }
        }
    }
}
