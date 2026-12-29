package dev.companions.spectacle

import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3

/** The trainer holds the key and the partner gathers strength. The server decides how much. */
object ChargeUp {
    private val holds = linkedMapOf<UUID, Hold>()
    private const val MOST = 8

    fun receive(world: ClientLevel, frame: CastFrame) {
        if (!Stage.enabled || !frame.end.lengthSqr().isFinite()) return
        val hold = holds[frame.action]
        if (hold == null) {
            // Someone who starts to watch after the release only sees the move.
            if (frame.power <= 0f || frame.phase != Phase.AIM || frame.canceled) return
            holds[frame.action] = Hold(world, frame)
            if (holds.size > MOST) holds.remove(holds.keys.first())?.let { it.settle() }
        } else hold.receive(frame)
    }

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (!mc.isPaused) holds.values.removeIf { it.world !== mc.level || !it.tick() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (holds.isEmpty()) return@draw
            val partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            Painter.marks(ctx, light = false) { holds.values.forEach { it.paint(this, Stage.now + partial, partial) } }
        }
        HudRenderCallback.EVENT.register { g, _ ->
            val mc = Minecraft.getInstance()
            if (mc.options.hideGui || mc.screen != null) return@register
            val hold = holds.values.firstOrNull { it.gathering && it.actor()?.ownerUUID == mc.player?.uuid } ?: return@register
            // Ten pixel cells right under the crosshair, where the trainer already looks.
            val left = g.guiWidth() / 2 - 20
            val top = g.guiHeight() / 2 + 11
            g.fill(left - 2, top - 2, left + 41, top + 5, 0xC0101820.toInt())
            val full = hold.power >= 1f
            for (i in 0..9) {
                val color = when {
                    full -> if ((Stage.now.toInt() / 2 + i) % 5 == 0) 0xFFFFFF else 0xFFD84A
                    hold.power * 10 > i -> hold.color
                    else -> 0x3A4650
                }
                g.fill(left + i * 4, top, left + i * 4 + 3, top + 3, 0xFF000000.toInt() or color)
            }
        }
    }

    internal fun lights(add: (Vec3, Int) -> Unit) = holds.values.forEach { hold ->
        if (hold.gathering) hold.actor()?.let { add(it.boundingBox.center, (5 + 9 * hold.power).toInt()) }
    }

    private class Hold(val world: ClientLevel, private var frame: CastFrame) {
        private val born = Stage.now
        private val seed = frame.action.hashCode()
        private val type = Moves.getByName(frame.moveId)?.elementalType
        val color = type?.hue ?: 0xFFFFFF
        private val electric = type?.name.equals("electric", ignoreCase = true)
        var gathering = true
            private set
        var power = frame.power
            private set
        private var full: Double? = null

        /** The strength stays around the body until the move leaves it. */
        private val alive get() = gathering || (frame.phase == Phase.CHARGE && !frame.canceled)
        private var blow: Double? = null
        private var clip: Pair<PosableState, BedrockActiveAnimation>? = null

        private var airborne = false

        private fun inAir(actor: PokemonEntity) = when (actor.getCurrentPoseType()) {
            PoseType.FLY, PoseType.HOVER -> true
            else -> false
        }

        init { motion("hold") }

        fun actor() = (world.getEntity(frame.actorId) as? PokemonEntity)?.takeIf {
            it.uuid == frame.actorUuid && it.isAlive && !it.isRemoved && !it.isInvisible
        }

        /** Only some species have a body clip for the wait. `release` undoes the pose while the move's own clip begins. */
        private fun motion(name: String, started: Float? = null) {
            clip?.let { (pose, playing) -> pose.activeAnimations.remove(playing) }
            clip = null
            val actor = actor() ?: return
            val pose = actor.delegate as? PosableState ?: return
            val group = "companions_${actor.pokemon.species.showdownId()}"
            airborne = inAir(actor)
            fun find(key: String) = BedrockAnimationRepository.tryGetAnimation(group, "animation.$group.$key")
            val found = (if (airborne) find("${name}_flying") else null) ?: find(name) ?: return
            clip = pose to BedrockActiveAnimation(found).also {
                pose.addActiveAnimation(it)
                if (started != null) it.startedSeconds = started
            }
        }

        fun settle() {
            if (!gathering) return
            gathering = false
            motion("release")
        }

        fun receive(next: CastFrame) {
            if (next.totalAge < frame.totalAge || next.actorUuid != frame.actorUuid) return
            frame = next
            power = next.power
            if (next.canceled || next.phase != Phase.AIM) settle()
            val body = actor() ?: return
            if (gathering && ChargeSoundPolicy.shouldPlayFullTick(power, full != null)) {
                full = Stage.now
                Stage.shake(body.position(), 0.4, 5.0)
                sound(body, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.8f, 1.5f)
            }
            if (next.contact && blow == null) {
                blow = Stage.now
                Stage.shake(next.end, 0.3 + 0.6 * power, 5.0 + 5 * power)
            }
        }

        private fun sound(body: PokemonEntity, event: net.minecraft.sounds.SoundEvent, volume: Float, pitch: Float) =
            world.playLocalSound(body.x, body.y, body.z, event, SoundSource.NEUTRAL, volume, pitch, false)

        fun tick(): Boolean {
            val body = actor()
            if (gathering) {
                if (body == null) return false
                val age = (Stage.now - born).toInt()
                // A pose change can drop the clip. Keep the charge clock across takeoff and landing.
                clip?.let { (pose, playing) ->
                    val flying = inAir(body)
                    if (flying != airborne || playing !in pose.activeAnimations) {
                        motion("hold", playing.startedSeconds.takeIf { flying || airborne })
                    }
                }
                if (ChargeSoundPolicy.shouldPulse(age, gathering, full != null)) {
                    sound(body, SoundEvents.AMETHYST_BLOCK_CHIME, 0.35f + 0.25f * power, ChargeSoundPolicy.pitch(power))
                }
                if (age % 3 == 0) Stage.shake(body.position(), 0.05 + 0.13 * power, 4.0)
                return age < 200
            }
            return blow?.let { Stage.now - it < BLOW } ?: (body != null && frame.phase != Phase.DONE && !frame.canceled && Stage.now - born < 400)
        }

        fun paint(p: Painter, time: Double, partial: Float) {
            blow?.let { strike(p, time - it) }
            if (!alive) return
            val body = actor() ?: return
            val feet = body.getPosition(partial)
            if (!p.near(feet, 48.0)) return
            val age = time - born
            val size = body.bbWidth * 0.5 + 0.35
            val middle = feet.add(0.0, body.bbHeight * 0.55, 0.0)
            val toViewer = p.eye.subtract(middle).normalize()
            // Motes rush in from all sides, more and faster as it grows. None crosses the body on the viewer's side.
            val many = 14 + (power * 34).toInt()
            for (i in 0 until many) {
                val span = 11.0 - 5 * power
                val turn = (age + i * 3.7) / span
                val t = turn % 1.0
                val random = Random(seed + i * 31 + turn.toInt() * 977)
                val angle = random.nextDouble(2 * PI)
                val out = Vec3(cos(angle), random.nextDouble(-0.35, 1.1), sin(angle)).normalize()
                if (out.dot(toViewer) > 0.45) continue
                val far = size + (1.1 + 1.6 * power) * (1 - t.pow(1.7))
                val at = middle.add(out.scale(far))
                if (at.y < feet.y) continue
                val wide = 0.024 + 0.03 * power
                // Three pixels in a row read as speed.
                for (tail in 0..2) p.pixel(at.add(out.scale(tail * wide * 2.1)), wide * (1 - tail * 0.27), if (tail == 0 && t > 0.5) WHITE else color)
            }
            // Dust and chips lift off the ground around it.
            for (i in 0 until (power * 22).toInt()) {
                val turn = (age * 0.055 + i * 0.37)
                val t = turn % 1.0
                val random = Random(seed + 5 + i * 17 + turn.toInt() * 131)
                val angle = random.nextDouble(2 * PI)
                val far = size + random.nextDouble(0.1, 1.5)
                p.pixel(feet.add(cos(angle) * far, 0.05 + t * t * (0.6 + 1.1 * power), sin(angle) * far), 0.045 * (1 - t * 0.7), if (i % 3 == 0) WHITE else color)
            }
            if (electric) {
                Arcs.crackle(p, body, seed, age, 0.25 + 1.2 * power)
                if (power > 0.35) Arcs.burst(p, body, seed, age, (power - 0.35) * 0.6, 0.7, 0.35 + 0.35 * power)
            }
            full?.let { ring(p, middle, toViewer, size, time - it) }
        }

        /** One burst of pixels says that it cannot get any stronger. */
        private fun ring(p: Painter, middle: Vec3, toViewer: Vec3, size: Double, age: Double) {
            val t = age / 7
            if (t >= 1) return
            val (u, v) = Painter.basis(toViewer)
            for (i in 0 until 28) {
                val angle = i * PI / 14
                val far = size + 0.3 + (if (i % 2 == 0) 2.3 else 1.5) * t * (2 - t)
                p.pixel(middle.add(u.scale(cos(angle) * far)).add(v.scale(sin(angle) * far)), 0.085 * (1 - t), if (i % 2 == 0) WHITE else color)
            }
        }

        /** Chips of the element fly off the target, on top of what the move itself leaves there. */
        private fun strike(p: Painter, age: Double) {
            val t = age / BLOW
            if (t >= 1 || !p.near(frame.end, 48.0)) return
            val (u, v) = Painter.basis(frame.hitNormal.let { if (it.lengthSqr() > 0.1) it.normalize() else Vec3(0.0, 1.0, 0.0) })
            val random = Random(seed)
            repeat((20 + 50 * power).toInt()) { i ->
                val angle = random.nextDouble(2 * PI)
                val out = u.scale(cos(angle)).add(v.scale(sin(angle))).add(frame.hitNormal.scale(random.nextDouble(0.2, 1.4))).normalize()
                val far = random.nextDouble(1.2, 2.2 + 2.4 * power) * t * (2 - t)
                p.pixel(frame.end.add(out.scale(far)).add(0.0, -1.3 * t * t, 0.0), (0.05 + 0.05 * power) * (1 - t), if (i % 4 == 0) WHITE else color)
            }
        }
    }

    private const val WHITE = 0xFFFFFF
    private const val BLOW = 16.0
}
