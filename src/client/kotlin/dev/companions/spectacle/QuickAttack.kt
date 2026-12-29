package dev.companions.spectacle

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin

/** Same paw plants as the Blender clip. Offsets are visual only, relative to the caster. */
class QuickAttackPath(private val reach: Vec3, private val side: Vec3) {
    fun at(age: Double): Vec3 {
        if (age <= 6 || age >= 33) return Vec3.ZERO
        val leg = when {
            age < 11 -> 0
            age < 16 -> 1
            age < 21 -> 2
            age < 27 -> 3
            else -> 4
        }
        val t = (age - ticks[leg]) / (ticks[leg + 1] - ticks[leg])
        fun blend(values: DoubleArray) = values[leg] + (values[leg + 1] - values[leg]) * t
        return reach.scale(blend(forward)).add(side.scale(blend(across)))
            .add(0.0, sin(PI * t) * heights[leg], 0.0)
    }

    companion object {
        private val ticks = intArrayOf(6, 11, 16, 21, 27, 33)
        private val forward = doubleArrayOf(0.0, .21, .44, .67, 1.0, 0.0)
        private val across = doubleArrayOf(0.0, .85, -1.0, .78, 0.0, 0.0)
        private val heights = doubleArrayOf(.13, .18, .14, .09, .28)
    }
}

object QuickAttack {
    private val runs = linkedMapOf<UUID, Dash>()
    private val rush = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("cobblemon", "move.quickattack.actor"))

    /** Follow the rendered bounds and cut the long actor sample on recall or cancellation. */
    private class Rush(private val dash: Dash) : AbstractTickableSoundInstance(
        rush, SoundSource.NEUTRAL, RandomSource.create()
    ) {
        init {
            volume = (.35 + dash.power * .3).toFloat()
            pitch = 1.12f
            tick()
        }

        override fun tick() {
            val actor = dash.actor
            if (runs[actor.uuid] !== dash || !dash.live()) return stop()
            val at = actor.position().add(dash.path.at(dash.age(Stage.now)))
            x = at.x
            y = at.y
            z = at.z
        }
    }

    @JvmStatic fun offset(actor: PokemonEntity, partial: Float): Vec3 {
        val run = runs[actor.uuid] ?: return Vec3.ZERO
        return if (run.actor === actor && run.live()) run.path.at(run.age(Stage.now + partial)) else Vec3.ZERO
    }

    @JvmStatic fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            val id = frame.actorUuid
            val old = runs[id]
            if (frame.canceled || frame.phase == Phase.DONE) {
                if (old?.action == frame.action) runs.remove(id)
                return@registerGlobalReceiver
            }
            if (old != null && old.action != frame.action) runs.remove(id)
            if (frame.moveId != "quickattack" || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            if (old?.action == frame.action) old.receive(frame)
            else if (frame.phase == Phase.CHARGE) {
                val actor = ctx.client().level?.getEntity(frame.actorId) as? PokemonEntity ?: return@registerGlobalReceiver
                if (actor.uuid != id || actor.pokemon.species.showdownId() != "eevee") return@registerGlobalReceiver
                runs[id] = Dash(actor, frame).also { it.receive(frame) }
                if (runs.size > 8) runs.remove(runs.keys.first())
            }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> runs.clear() }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            runs.values.removeIf { it.actor.level() !== mc.level || !it.live() }
            if (!mc.isPaused) runs.values.forEach { it.tick() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (runs.isEmpty()) return@draw
            val time = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val visible = runs.values.filter {
                it.actor.level() === ctx.world() && it.live() && ctx.camera().position.distanceToSqr(it.actor.position()) < 4096
            }
            if (visible.isEmpty()) return@draw
            Painter.marks(ctx, false) { visible.forEach { it.streaks(this, time) } }
            Painter.sprites(ctx, Sprite.PUFF) { visible.forEach { it.dust(this, time) } }
        }
    }

    private class Dash(val actor: PokemonEntity, first: CastFrame) {
        val action = first.action
        private val playback = Playback()
        private val born = Stage.now - first.phaseAge
        val power = first.power.coerceIn(0f, 1f).toDouble()
        private var end = first.end
        private var hit: Double? = null
        private var returning: Double? = null
        private var sounded = false
        var path = route()
            private set

        fun live() = Stage.enabled && actor.isAlive && !actor.isRemoved && actor.beamMode == 0 && Stage.now - born < 48

        fun age(time: Double) = returning?.let { 27.0 + time - it } ?: (time - born).coerceAtMost(27.0)

        private fun route(): QuickAttackPath {
            val delta = end.subtract(actor.position())
            val direction = Vec3(delta.x, 0.0, delta.z).normalize()
            val reach = direction.scale((delta.horizontalDistance() - actor.bbWidth * .62).coerceIn(0.0, 3.5))
                .add(0.0, (delta.y - actor.bbHeight * .55).coerceIn(0.0, 1.25), 0.0)
            val side = Vec3(-direction.z, 0.0, direction.x).scale(.42 + .39 * power)
            // In a corridor, narrow the turns before giving up the forward run.
            for (width in listOf(1.0, .45, 0.0)) {
                val candidate = QuickAttackPath(reach, side.scale(width))
                if ((7..32).all { actor.level().noCollision(actor, actor.boundingBox.move(candidate.at(it.toDouble()))) }) {
                    return candidate
                }
            }
            return QuickAttackPath(Vec3.ZERO, Vec3.ZERO)
        }

        fun receive(frame: CastFrame) {
            if (frame.totalAge < playback.totalAge || returning != null) return
            if (frame.end != end) {
                end = frame.end
                path = route()
            }
            if (playback.update(frame.phase, frame.phaseAge, frame.totalAge, frame.canceled, frame.contact)) {
                hit = Stage.now
            }
            // A viewer can receive FIRE without a contact flag. Still bring Eevee home.
            if (frame.phase == Phase.FIRE) returning = Stage.now - frame.phaseAge
            if (frame.phase == Phase.REST) returning = Stage.now - 6
        }

        fun tick() {
            if (!sounded && age(Stage.now) >= 6) {
                sounded = true
                Minecraft.getInstance().soundManager.play(Rush(this))
            }
        }

        fun streaks(to: Painter, time: Double) {
            val age = age(time)
            val center = actor.position().add(0.0, actor.bbHeight * .48, 0.0)
            if (age < 6) {
                repeat(4 + (power * 6).toInt()) {
                    val inward = 1 - (age + it) % 6 / 6
                    to.pixel(center.add(sin(it * 2.4) * inward, inward * .55, sin(it * 2.4 + PI / 2) * inward),
                        .023, 0xFFE7B3)
                }
            }
            // Short, stepped flecks on the near side of the existing target sparks.
            hit?.let { stamp ->
                val t = (time - stamp) / 5
                if (t in 0.0..1.0) {
                    val back = center.subtract(end).normalize()
                    val side = Vec3(-back.z, 0.0, back.x)
                    repeat(6 + (power * 8).toInt()) {
                        val angle = it * 2.4
                        val radius = (.18 + .32 * power) * t
                        val at = end.add(back.scale(.06 + t * .36)).add(side.scale(sin(angle) * radius))
                            .add(0.0, (.25 + sin(angle + PI / 2)) * radius, 0.0)
                        to.pixel(at, .06 * (1 - t), if (it % 2 == 0) 0xFFFFFF else 0xFFCE72)
                    }
                }
            }
            repeat(10 + (power * 10).toInt()) {
                val t = age - it * .24
                if (t in 6.0..27.0) {
                    val at = center.add(path.at(t)).add(0.0, (it % 3 - 1) * .065, 0.0)
                    to.pixel(at, .048 - it * .0017, if (it % 3 == 0) 0xFFCA73 else 0xFFF6D6)
                }
            }
        }

        fun dust(to: Painter, time: Double) {
            val age = age(time)
            for (plant in intArrayOf(6, 11, 16, 21, 33)) {
                val t = (age - plant) / 7
                if (t !in 0.0..1.0) continue
                val foot = actor.position().add(path.at(plant.toDouble()))
                repeat(2 + (3 * power).toInt()) {
                    val at = foot.add(sin(it * 2.4) * t * .42, .06 + .24 * t, sin(it * 2.4 + PI / 2) * t * .42)
                    to.sprite(Sprite.PUFF, at, (.09 + power * .06) * (1 + t), t, it % 4, 0xF3D7A8)
                }
            }
        }
    }
}
