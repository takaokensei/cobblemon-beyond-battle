package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.AttackMotion
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import dev.companions.Timing
import dev.companions.action.MoveCatalog
import dev.companions.clipBlock
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import java.util.function.ObjIntConsumer
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** A cast owns its clip and sounds. Session alone decides contact, damage and recovery. */
object HyperBeam {
    private val spec = MoveCatalog.HYPER_BEAM
    private val casts = linkedMapOf<UUID, Beam>()
    private const val WHITE = 0xFFFFED
    private const val GOLD = 0xFFCB50
    private const val RED = 0xF45C39

    @JvmStatic fun register() {
        // Like Solar Beam, bypass FieldClient's generic flamethrower playback for this custom move.
        @Suppress("UNCHECKED_CAST")
        val previous = checkNotNull(ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>)
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            if (frame.moveId != spec.id) {
                previous.receive(frame, ctx)
                return@registerGlobalReceiver
            }
            val world = ctx.client().level ?: return@registerGlobalReceiver
            ChargeUp.receive(world, frame)
            if (frame.canceled || frame.phase == Phase.DONE || !frame.end.lengthSqr().isFinite()) {
                casts.remove(frame.action)?.stop()
                return@registerGlobalReceiver
            }
            if (frame.phase != Phase.CHARGE && frame.phase != Phase.FIRE && frame.phase != Phase.REST)
                return@registerGlobalReceiver
            val actor = world.getEntity(frame.actorId) as? PokemonEntity ?: return@registerGlobalReceiver
            if (actor.uuid != frame.actorUuid || actor.isRemoved || actor.beamMode != 0) return@registerGlobalReceiver
            casts.getOrPut(frame.action) { Beam(actor) }.receive(frame)
            if (casts.size > 8) casts.remove(casts.keys.first())?.stop()
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            casts.values.forEach { it.stop() }
            casts.clear()
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            casts.values.removeIf {
                if (!it.live(mc.level)) {
                    it.stop()
                    true
                } else {
                    if (!mc.isPaused) it.tick()
                    false
                }
            }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (!Stage.enabled || casts.isEmpty()) return@draw
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val visible = casts.values.filter { it.live(ctx.world()) && it.near(ctx.camera().position) }
            if (visible.isEmpty()) return@draw
            Painter.marks(ctx, false) { visible.forEach { it.draw(this, now) } }
            Painter.sprites(ctx, Sprite.PUFF) { visible.forEach { it.burst(this, now) } }
        }
    }

    @JvmStatic fun lights(level: ClientLevel, add: ObjIntConsumer<BlockPos>) {
        if (Stage.enabled) casts.values.forEach { if (it.live(level)) it.light(add) }
    }

    private class Beam(val actor: PokemonEntity) {
        private val playback = Playback()
        private val phase get() = playback.phase
        private var start = Stage.now
        private var end = Vec3.ZERO
        private var power = 0.0
        private var hit: Double? = null
        private var normal = Vec3.ZERO
        private var pose: PosableState? = null
        private var clip: BedrockActiveAnimation? = null
        private val sounds = mutableListOf<SimpleSoundInstance>()
        private var pulse = -1
        private val radius get() = actor.bbWidth.toDouble().coerceIn(.6, 2.0) * (.22 + .16 * power)

        fun live(level: ClientLevel?) = actor.level() === level && actor.isAlive && !actor.isRemoved &&
            actor.beamMode == 0 && Stage.now - start < spec.castDurationTicks + 20
        fun near(eye: Vec3) = eye.distanceToSqr(end) < 4096

        private fun mouth(): Vec3 {
            val locators = (actor.delegate as? PosableState)?.locatorStates
            val at = (locators?.get("mouth") ?: locators?.get("special"))?.getOrigin()
            if (at != null && at.distanceToSqr(actor.eyePosition) < 16) return at
            return actor.eyePosition.add(actor.lookAngle.scale(actor.bbWidth * .4))
        }

        private fun sound(event: SoundEvent, at: Vec3, volume: Float, pitch: Float) {
            val cue = SimpleSoundInstance(event.location, SoundSource.NEUTRAL, volume, pitch,
                RandomSource.create(), false, 0, SoundInstance.Attenuation.LINEAR, at.x, at.y, at.z, false)
            sounds += cue
            Minecraft.getInstance().soundManager.play(cue)
        }

        private fun silence() {
            val manager = Minecraft.getInstance().soundManager
            sounds.forEach { manager.stop(it) }
            sounds.clear()
        }

        fun stop() {
            silence()
            clip?.let { pose?.activeAnimations?.remove(it) }
        }

        fun receive(frame: CastFrame) {
            if (frame.totalAge < playback.totalAge) return
            val changed = phase != frame.phase
            val contact = playback.update(frame.phase, frame.phaseAge, frame.totalAge, false, frame.contact)
            end = frame.end
            power = frame.power.coerceIn(0f, 1f).toDouble()
            if (changed) {
                start = Stage.now - frame.phaseAge
                if (phase == Phase.FIRE) {
                    silence()
                    if (frame.phaseAge == 0) sound(SoundEvents.BEACON_POWER_SELECT, mouth(), .9f, .75f)
                }
            }
            if (contact) {
                hit = Stage.now
                normal = frame.hitNormal.normalize().takeIf { it.lengthSqr() > .5 } ?: mouth().subtract(end).normalize()
                sound(SoundEvents.FIREWORK_ROCKET_BLAST, end, .9f, .62f)
                Stage.shake(end, .45 + .55 * power, 5.0)
            }
        }

        private fun animate(elapsed: Double) {
            val state = actor.delegate as? PosableState ?: return
            val playing = clip
            if (state.currentModel == null || playing != null && state === pose && playing in state.activeAnimations) return
            val species = actor.pokemon.species.showdownId()
            val group = "companions_$species"
            val own = BedrockAnimationRepository.tryGetAnimation(group, "animation.$group.${spec.id}")
                ?: RetimedClips.of(spec.id, species)
            // All generic ranged clips peak at 0.30 s and last 0.80 s. Align that peak with contact.
            val age = if (own != null) elapsed else elapsed - (spec.contactOffsetFromCharge - 6)
            if (own == null && (age < 0 || age >= 16)) return
            val animation = own ?: BedrockAnimationRepository.tryGetAnimation(
                "companions_body", "animation.companions_body.${AttackMotion.body(species)}_ranged"
            ) ?: return
            playing?.let { pose?.activeAnimations?.remove(it) }
            val active = BedrockActiveAnimation(animation)
            state.addActiveAnimation(active)
            active.startedSeconds -= age.toFloat() / 20f
            pose = state
            clip = active
        }

        fun tick() {
            val age = Stage.now - start
            animate(age + when (phase) {
                Phase.CHARGE -> 0
                Phase.FIRE -> spec.chargeTicks
                else -> spec.chargeTicks + spec.emitTicks
            })
            if (phase != Phase.CHARGE) return
            // Cut the rising notes four ticks before launch, even if their samples still ring.
            val step = (age / 6).toInt()
            if (age >= spec.chargeTicks - 4) {
                if (sounds.isNotEmpty()) silence()
            } else if (step > pulse && step < 4) {
                pulse = step
                sound(SoundEvents.AMETHYST_BLOCK_HIT, mouth(), .65f, .65f + .34f * step)
            }
        }

        private fun tip(origin: Vec3, age: Double): Vec3 {
            val block = clipBlock(actor, origin, end)
            val target = if (block.type == HitResult.Type.MISS) end else block.location
            return origin.lerp(target, Timing.reach(age, spec.contactDelayTicks))
        }

        fun light(add: ObjIntConsumer<BlockPos>) {
            val origin = mouth()
            val age = Stage.now - start
            if (phase == Phase.CHARGE) add.accept(BlockPos.containing(origin), (5 + age * .4).toInt().coerceAtMost(15))
            if (phase == Phase.FIRE) {
                val tip = tip(origin, age)
                for (i in 0..5) add.accept(BlockPos.containing(origin.lerp(tip, i / 5.0)), 15)
            }
        }

        fun draw(p: Painter, now: Double) {
            val age = now - start
            val origin = mouth()
            if (phase == Phase.CHARGE) {
                val progress = (age / spec.chargeTicks).coerceIn(0.0, 1.0)
                val (u, v) = Painter.basis(end.subtract(origin).normalize())
                if (age < spec.chargeTicks - 4) repeat(14 + (14 * power).toInt()) { i ->
                    val t = (age + i * 3.7) % 10 / 10
                    val r = (1 - t) * (.7 + .24 * (i % 4))
                    val at = origin.add(u.scale(cos(i * 2.4) * r)).add(v.scale(sin(i * 2.4) * r))
                    p.pixel(at, .018 + .032 * t, if (i % 3 == 0) GOLD else WHITE)
                }
                val size = radius * (.16 + .7 * progress) * if (age >= spec.chargeTicks - 4) .46 else 1.0
                p.pixel(origin, size, GOLD)
                p.pixel(origin, size * .74, WHITE)
            }
            if (phase == Phase.FIRE) {
                val tip = tip(origin, age)
                val axis = tip.subtract(origin).normalize()
                val side = axis.cross(p.eye.subtract(origin)).normalize().takeIf { it.lengthSqr() > .5 }
                    ?: Painter.basis(axis).first
                val count = ceil(tip.distanceTo(origin) * 5).toInt().coerceIn(1, 80)
                val width = radius * ((spec.emitTicks - age) / 3).coerceIn(0.0, 1.0)
                for (i in 0 until count) {
                    val a = origin.lerp(tip, i.toDouble() / count)
                    val b = origin.lerp(tip, (i + 1.0) / count)
                    val crest = (i - (age * 3).toInt()).mod(9)
                    val edge = side.scale(width * if (crest < 2) 1.15 else 1.0)
                    fun band(lo: Double, hi: Double, color: Int) {
                        val left = edge.scale(lo)
                        val right = edge.scale(hi)
                        p.quad(a.add(left), a.add(right), b.add(right), b.add(left), color, 1.0)
                    }
                    band(-1.0, -.82, RED)
                    band(-.82, -.55, GOLD)
                    band(-.55, .55, WHITE)
                    band(.55, .82, GOLD)
                    band(.82, 1.0, RED)
                }
                p.pixel(tip, width, WHITE)
            }
        }

        fun burst(p: Painter, now: Double) {
            val age = now - (hit ?: return)
            if (age !in 0.0..14.0) return
            val (u, v) = Painter.basis(normal)
            repeat(16 + (16 * power).toInt()) { i ->
                val t = age / (8 + i % 7)
                if (t >= 1) return@repeat
                val r = (2 * t - t * t) * (.55 + i % 5 * .31) * (.7 + .5 * power)
                val at = end.add(normal.scale(.12 + t * .65))
                    .add(u.scale(cos(i * 2.4) * r)).add(v.scale(sin(i * 2.4) * r))
                p.sprite(Sprite.PUFF, at, .13 + .14 * (1 - t), t, i % 4, if (i % 2 == 0) GOLD else WHITE)
            }
        }
    }
}
