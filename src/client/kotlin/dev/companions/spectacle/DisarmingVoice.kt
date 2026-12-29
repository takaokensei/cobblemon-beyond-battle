package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.blaze3d.systems.RenderSystem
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
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The native song supplies the thin rings. Three crests carry the hearts into a single closing bloom. */
object DisarmingVoice {
    private const val IMPACT = 45.0
    private val hearts = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/status/infatuation_heart.png")
    private val stars = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/sparkle/mediumsparkle.png")
    private val songs = linkedMapOf<UUID, Song>()

    @JvmStatic fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (frame.moveId != "disarmingvoice") return@registerGlobalReceiver
            val current = songs[frame.action]
            if (frame.canceled) {
                songs.remove(frame.action)
                return@registerGlobalReceiver
            }
            val world = ctx.client().level ?: return@registerGlobalReceiver
            val actor = world.getEntity(frame.actorId) as? PokemonEntity ?: return@registerGlobalReceiver
            if (actor.uuid != frame.actorUuid || actor.pokemon.species.showdownId() != "gardevoir" ||
                !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            if (current != null && current.actor === actor) {
                current.receive(frame)
            } else if (frame.phase == Phase.CHARGE || frame.contact) {
                songs[frame.action] = Song(actor, frame).also { it.receive(frame) }
                if (songs.size > 8) songs.remove(songs.keys.first())
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            songs.values.removeIf {
                it.actor.level() !== client.level || !it.actor.isAlive || it.actor.isRemoved || !it.tick()
            }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (songs.isEmpty()) return@draw
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val notes = ArrayList<Note>()
            Painter.marks(ctx, false) {
                for (song in songs.values) {
                    val actor = song.actor
                    if (actor.level() === ctx.world() && actor.isAlive && !actor.isInvisible && near(actor.position(), 56.0))
                        song.draw(this, notes, now)
                }
            }
            strip(ctx, hearts, 10, notes, true)
            strip(ctx, stars, 7, notes, false)
        }
    }

    private class Note(val at: Vec3, val size: Double, val age: Double, val heart: Boolean, val color: Int = 0xFFFFFF)

    private class Song(val actor: PokemonEntity, private var frame: CastFrame) {
        val born = Stage.now - frame.phaseAge - if (frame.phase == Phase.FIRE) IMPACT else 0.0
        private var contact: Double? = null
        private var singing = false
        private val strength = 1.0 + frame.power.coerceIn(0f, 1f) * 0.32

        fun receive(next: CastFrame) {
            if (next.totalAge < frame.totalAge || contact != null) return
            frame = next
            if (next.contact) {
                contact = Stage.now
                val at = next.end
                actor.level().playLocalSound(at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.NEUTRAL, 0.55f, 1.6f, false)
            }
        }

        fun tick(): Boolean {
            val age = Stage.now - born
            if (age >= 25 && !singing && frame.phase == Phase.CHARGE) {
                singing = true
                val from = mouth()
                actor.level().playLocalSound(from.x, from.y, from.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.NEUTRAL, 0.65f, 1.25f, false)
            }
            return age <= 65 && (frame.phase != Phase.DONE || contact != null)
        }

        // This rig exposes eye1 and eye2 but no mouth. Follow their midpoint through the head lift.
        private fun mouth(): Vec3 {
            val anchors = (actor.delegate as? PosableState)?.locatorStates
            val left = anchors?.get("eye1")?.getOrigin()
            val right = anchors?.get("eye2")?.getOrigin()
            val eyes = if (left != null && right != null) left.lerp(right, 0.5) else actor.eyePosition
            return (eyes.takeIf { it.distanceToSqr(actor.eyePosition) < 4 } ?: actor.eyePosition)
                .add(0.0, -actor.bbHeight * 0.055, 0.0)
        }

        fun draw(p: Painter, notes: MutableList<Note>, now: Double) {
            val age = now - born
            if (age < 18 || (frame.phase == Phase.DONE && contact == null)) return
            val from = mouth()
            val target = clipBlock(actor, from, frame.end).location
            val line = target.subtract(from)
            if (line.length() !in 0.25..40.0) return
            val axis = line.normalize()
            val (side, up) = Painter.basis(axis)
            val size = strength * (actor.bbHeight / 1.65).coerceIn(0.65, 1.4)
            // Staggered departures, then accelerate the later crests so all three meet at contact.
            for (beat in 0..2) {
                val launch = 25 + beat * 5
                val f = (age - launch) / (IMPACT - launch)
                if (f !in 0.0..1.0 || contact != null) continue
                val wave = sin(PI * f)
                val center = from.lerp(target, f).add(up.scale(wave * 0.22))
                val swell = (f * 6).coerceAtMost(1.0)
                val height = (0.17 + 0.57 * wave) * size * (1 - beat * 0.12) * swell
                val lean = side.scale((beat - 1) * 0.32)
                for (j in -14..14) {
                    val s = j / 14.0
                    val at = center.add(up.add(lean).scale(s * height))
                        .subtract(axis.scale(s * s * height * 0.56))
                    val width = size * swell * (0.027 + 0.028 * (1 - s * s))
                    p.pixel(at, width, if (j % 3 == 0) 0xFFB7DA else 0xFF85BE)
                    p.pixel(at.subtract(axis.scale(width * 1.6)), width * 0.7, 0xFFE3F4)
                    if (j == -13 || j == 13) notes += Note(at, size * swell * 0.13, 0.25 + 0.35 * f, false)
                }
                val bob = sin(f * PI * 2 + beat * 1.7)
                val heart = center.subtract(axis.scale(height * 0.5)).add(up.scale(height * bob * 0.55))
                notes += Note(heart, size * swell * 0.21, 0.11 + 0.58 * f, true)
            }
            val t = now - (contact ?: return)
            if (t !in 0.0..18.0) return
            // Petals fold inward above the hit face, leaving a few motes that lift clear and disappear.
            val normal = frame.hitNormal.normalize()
            val wall = normal.y == 0.0
            val core = frame.end.add(normal.scale(if (wall) 0.18 else 0.38))
            // Spread along the face of a wall. Over land, wrap around the target at different heights.
            val across = if (wall) Painter.basis(normal).first else axis
            val vertical = Vec3(0.0, 1.0, 0.0)
            for (i in 0..9) {
                val close = ((t - i % 2 * 1.5) / 9).coerceIn(0.0, 1.0)
                val a = i * PI / 5 + close * 0.85
                val radius = (if (i % 2 == 0) 0.98 else 0.66) * cos(close * PI / 2) * strength
                val depth = if (wall) normal.scale(0.08 * sin(a)) else side.scale(sin(a) * 0.81)
                val offset = across.scale(cos(a)).add(depth).add(vertical.scale(sin(a) * 0.72))
                val petal = offset.scale(radius)
                val at = core.add(petal).add(0.0, if (wall) 0.0 else radius * 0.52, 0.0)
                if (close < 1) notes += Note(at, 0.19 * strength, 0.17 + close * 0.75, true)
                val dust = at.add(offset.scale(0.17)).add(0.0, t * 0.041, 0.0)
                notes += Note(dust, (0.15 + 0.08 * sin(a * 3)) * strength, t / 18, false, 0xFFE4FB)
            }
            notes += Note(core, strength * 0.45, t / 16, true)
            if (t >= 5) notes += Note(core.add(normal.scale(0.06)), strength * 0.66, (t - 5) / 13, false)
        }
    }

    private fun strip(ctx: WorldRenderContext, texture: ResourceLocation, frames: Int, notes: List<Note>, heart: Boolean) {
        val cam = ctx.camera()
        val eye = cam.position
        val u = Vec3(cam.leftVector).scale(-1.0)
        val v = Vec3(cam.upVector)
        val out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
        for (note in notes) {
            if (note.heart != heart || note.age !in 0.0..1.0 || eye.distanceToSqr(note.at) < 0.3) continue
            val tile = (note.age * frames).toInt().coerceAtMost(frames - 1)
            for (i in 0..3) {
                val x = if (i == 1 || i == 2) 1 else 0
                val y = if (i >= 2) 1 else 0
                val pos = note.at.subtract(eye).add(u.scale((2 * x - 1) * note.size)).add(v.scale((2 * y - 1) * note.size))
                out.addVertex(pos.x.toFloat(), pos.y.toFloat(), pos.z.toFloat())
                    .setColor(note.color shr 16 and 255, note.color shr 8 and 255, note.color and 255, 255)
                    .setUv((tile + x).toFloat() / frames, 1f - y)
            }
        }
        val mesh = out.build() ?: return
        val view = RenderSystem.getModelViewStack()
        view.pushMatrix()
        try {
            view.identity().mul(ctx.positionMatrix())
            RenderSystem.applyModelViewMatrix()
            RenderSystem.disableBlend()
            RenderSystem.depthMask(true)
            RenderSystem.enableDepthTest()
            RenderSystem.disableCull()
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader)
            RenderSystem.setShaderTexture(0, texture)
            com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(mesh)
        } finally {
            RenderSystem.enableCull()
            view.popMatrix()
            RenderSystem.applyModelViewMatrix()
        }
    }
}
