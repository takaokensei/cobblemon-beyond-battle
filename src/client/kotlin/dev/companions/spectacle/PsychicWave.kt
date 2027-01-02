package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import dev.companions.CastFrame
import dev.companions.Phase
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signature presentation for Psychic. Mewtwo's own body clip is played by [dev.companions.AttackMotion].
 * Draws hard-pixel Cobblemon sprite strips read directly from the installed mod, never copied.
 * Quick taps (power == 0) render identically to before; holding G warps the air around rising Mewtwo
 * and scales the telekinetic wave, echo rings, spiral, burst and shake from server-authoritative [CastFrame.power].
 */
object PsychicWave {
    private val RING1 = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/psychic/psyring1.png")
    private val RING2 = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/psychic/psyring2.png")
    private val SPIRAL = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/psychic/psyspiral.png")
    private val IMPACT = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/impact/impact_psychic.png")
    private val SPARKLE = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/sparkle/glowingsparkle_pink.png")

    private val casts = linkedMapOf<UUID, Cast>()
    private var level: ClientLevel? = null

    @JvmStatic
    fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, context ->
            previous?.receive(frame, context)
            if (frame.moveId != "psychic") return@registerGlobalReceiver
            if (Scenes.plays(frame)) {
                // Holding the key starts these rings before the scene takes over.
                casts.remove(frame.action)
                return@registerGlobalReceiver
            }
            val world = context.client().level ?: return@registerGlobalReceiver
            if (world !== level) {
                casts.clear()
                level = world
            }
            if (!frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val existing = casts[frame.action]
            if (existing != null) {
                existing.update(frame)
            } else if (!frame.canceled && (frame.phase == Phase.AIM || frame.phase == Phase.CHARGE || frame.phase == Phase.FIRE)) {
                casts[frame.action] = Cast(world, frame)
                if (casts.size > 6) casts.remove(casts.keys.first())
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (mc.level !== level) {
                casts.clear()
                level = mc.level
            }
            if (mc.isPaused) return@register
            casts.values.removeIf { !it.tick() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (casts.isEmpty()) return@draw
            val time = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val eye = ctx.camera().position
            val active = casts.values.filter { it.world === ctx.world() && eye.distanceToSqr(it.frame.end) < 64.0 * 64.0 }
            if (active.isEmpty()) return@draw

            drawStrip(ctx, RING1, 9, vertical = false) { put -> active.forEach { it.paintRings1(time, put) } }
            drawStrip(ctx, RING2, 9, vertical = false) { put -> active.forEach { it.paintRings2(time, put) } }
            drawStrip(ctx, SPIRAL, 8, vertical = false) { put -> active.forEach { it.paintSpirals(time, put) } }
            drawStrip(ctx, IMPACT, 7, vertical = true) { put -> active.forEach { it.paintImpact(time, put) } }
            drawStrip(ctx, SPARKLE, 4, vertical = true) { put -> active.forEach { it.paintSparkles(time, put) } }
        }
    }

    private class Cast(val world: ClientLevel, var frame: CastFrame) {
        private val bodyScale = actor().moveScale()
        val born = Stage.now
        private var holdPower: Double = frame.power.toDouble().coerceIn(0.0, 1.0)
        private var contactAt: Double? = null
        private var endedAt: Double? = null
        private var chargeSounded = false
        private var burstSounded = false
        private var lastOrigin: Vec3 = frame.end

        fun update(next: CastFrame) {
            if (next.phase != Phase.FIRE) {
                val p = next.power.toDouble().coerceIn(0.0, 1.0)
                if (p > holdPower) holdPower = p
            }
            frame = next
            actor()?.let { lastOrigin = computeOrigin(it) }
            if (next.canceled) {
                endedAt = Stage.now
                return
            }
            if (next.contact && contactAt == null) {
                contactAt = Stage.now
                Stage.shake(next.end, 0.36 * (1.0 + 0.85 * holdPower), 5.0 + 3.0 * holdPower)
                if (!burstSounded) {
                    burstSounded = true
                    world.playLocalSound(
                        next.end.x, next.end.y, next.end.z,
                        SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL,
                        (0.75f + 0.25f * holdPower.toFloat()).coerceAtMost(1.0f),
                        1.35f - 0.15f * holdPower.toFloat(), false,
                    )
                }
            }
            if (next.phase == Phase.REST || next.phase == Phase.DONE) {
                if (endedAt == null) endedAt = Stage.now
            }
        }

        fun tick(): Boolean {
            actor()?.let { lastOrigin = computeOrigin(it) }
            if (!chargeSounded && frame.phase == Phase.CHARGE && !frame.canceled) {
                chargeSounded = true
                world.playLocalSound(
                    lastOrigin.x, lastOrigin.y, lastOrigin.z,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL,
                    0.7f, 0.85f, false,
                )
            }
            val doneAge = endedAt?.let { Stage.now - it }
            val impactAge = contactAt?.let { Stage.now - it }
            if (frame.canceled && doneAge != null && doneAge > 2.0) {
                return false
            }
            if (impactAge != null && impactAge > 50.0) {
                return false
            }
            if (Stage.now - born > 240.0) {
                return false
            }
            return true
        }

        private fun actor(): PokemonEntity? {
            val e = world.getEntity(frame.actorId) as? PokemonEntity ?: return null
            return if (e.uuid == frame.actorUuid && e.isAlive && !e.isInvisible) e else null
        }

        private fun computeOrigin(a: PokemonEntity): Vec3 {
            val state = a.delegate as? PosableState
            val left = state?.locatorStates?.get("hand_secondary")?.getOrigin()
            val right = state?.locatorStates?.get("hand_primary")?.getOrigin()
            if (left != null && right != null) return left.add(right).scale(0.5)
            return right ?: left ?: a.eyePosition.add(a.lookAngle.scale(0.65))
        }

        private fun origin(): Vec3 = actor()?.let(::computeOrigin) ?: lastOrigin

        private fun live(): Boolean = !frame.canceled && (frame.phase == Phase.CHARGE || frame.phase == Phase.FIRE)

        private fun holding(): Boolean = !frame.canceled && frame.phase == Phase.AIM && holdPower > 0.0

        fun paintRings1(time: Double, put: (Vec3, Double, Double, Int, Int) -> Unit) {
            val age = time - born
            if (holding()) {
                // Holding G: warping telekinetic halo rings pull inward around rising Mewtwo.
                val a = actor() ?: return
                val center = a.position().add(0.0, a.bbHeight * 0.58, 0.0)
                val count = 2 + (3 * holdPower).toInt()
                for (i in 0 until count) {
                    val f = ((age * (0.09 + 0.06 * holdPower) + i.toDouble() / count) % 1.0)
                    val radius = (1.1 + 0.9 * holdPower) * (1.0 - f) + 0.25
                    put(center, radius * bodyScale, f, i and 3, 0xF5B5FF)
                }
                return
            }
            if (!live()) return
            val start = origin()
            val end = frame.end
            if (frame.phase == Phase.CHARGE) {
                // Converging telekinetic rings pulling into Mewtwo's hands.
                val count = 3 + (2 * holdPower).toInt()
                for (i in 0 until count) {
                    val f = ((age * 0.10 + i.toDouble() / count) % 1.0)
                    val radius = (0.85 * (1.0 - f) + 0.12) * (1.0 + 0.65 * holdPower)
                    put(start, radius * bodyScale, f, i and 3, 0xF5B5FF)
                }
                return
            }
            // Pulsing wave rings racing straight from Mewtwo's outstretched palms to the target.
            val dir = end.subtract(start)
            val dist = dir.length().coerceAtLeast(0.5)
            val rings = (dist * 1.1 * (1.0 + 0.45 * holdPower)).toInt().coerceIn(5, 22)
            for (i in 0 until rings) {
                val t = ((i.toDouble() / rings) + age * 0.13) % 1.0
                val at = start.add(dir.scale(t))
                val radius = (0.22 + 0.34 * sin(t * Math.PI)) * (1.0 + 0.78 * holdPower)
                put(at, radius * bodyScale, (t * 0.85 + 0.1).coerceIn(0.0, 0.99), i and 3, 0xF08CFF)
            }
        }

        fun paintRings2(time: Double, put: (Vec3, Double, Double, Int, Int) -> Unit) {
            val age = time - born
            if (holding()) {
                val a = actor() ?: return
                val feet = a.position().add(0.0, 0.25 + 0.45 * holdPower, 0.0)
                val f = (age * 0.08) % 1.0
                put(feet, (0.65 + 0.9 * holdPower) * (0.7 + 0.5 * f), f * 0.9, 0, 0xD96BFF)
            }
            val imp = contactAt?.let { time - it }
            if (imp != null && imp in 0.0..44.0) {
                // Expanding psychic echo ring at the impact mark that fades over ~2.2 s.
                val f = (imp / 44.0).coerceIn(0.0, 0.99)
                val out = frame.end.add(frame.hitNormal.scale(0.08))
                put(out, (0.35 + f * 1.55) * (1.0 + 0.85 * holdPower), f, 0, 0xD96BFF)
            }
            if (!live() || frame.phase != Phase.FIRE) return
            val start = origin()
            val dir = frame.end.subtract(start)
            val echoes = 4 + (3 * holdPower).toInt()
            for (i in 0 until echoes) {
                val t = ((i.toDouble() / echoes) + age * 0.09) % 1.0
                put(start.add(dir.scale(t)), (0.36 + 0.22 * t) * (1.0 + 0.75 * holdPower), t * 0.9, i and 3, 0xFF9DF7)
            }
        }

        fun paintSpirals(time: Double, put: (Vec3, Double, Double, Int, Int) -> Unit) {
            val imp = contactAt?.let { time - it } ?: return
            if (imp !in 0.0..18.0) return
            val f = (imp / 18.0).coerceIn(0.0, 0.99)
            put(frame.end.add(frame.hitNormal.scale(0.14)), (0.55 + f * 0.95) * (1.0 + 0.75 * holdPower), f, (imp.toInt()) and 3, 0xE678FF)
        }

        fun paintImpact(time: Double, put: (Vec3, Double, Double, Int, Int) -> Unit) {
            val imp = contactAt?.let { time - it } ?: return
            if (imp !in 0.0..11.0) return
            val f = (imp / 11.0).coerceIn(0.0, 0.99)
            put(frame.end.add(frame.hitNormal.scale(0.18)), (0.65 + f * 0.7) * (1.0 + 0.70 * holdPower), f, 0, 0xFFFFFF)
        }

        fun paintSparkles(time: Double, put: (Vec3, Double, Double, Int, Int) -> Unit) {
            val age = time - born
            if (holding()) {
                val a = actor() ?: return
                val base = a.position()
                val count = 6 + (10 * holdPower).toInt()
                for (i in 0 until count) {
                    val f = (i.toDouble() / count + age * 0.06) % 1.0
                    val spin = age * 0.35 + i * 1.4
                    val r = 0.85 + 0.75 * holdPower * (1.0 - f * 0.4)
                    val at = base.add(cos(spin) * r, 0.15 + f * (1.8 + 1.2 * holdPower), sin(spin) * r)
                    put(at, 0.11 + 0.08 * holdPower, (f * 0.9).coerceIn(0.0, 0.99), i and 3, 0xFFD4FF)
                }
            }
            if (live()) {
                val start = origin()
                val dir = frame.end.subtract(start)
                val up = if (kotlin.math.abs(dir.normalize().y) < 0.9) Vec3(0.0, 1.0, 0.0) else Vec3(1.0, 0.0, 0.0)
                val right = dir.normalize().cross(up).normalize()
                val orthoUp = right.cross(dir.normalize()).normalize()
                val count = (if (frame.phase == Phase.CHARGE) 8 else 12) + (10 * holdPower).toInt()
                for (i in 0 until count) {
                    val f = (i.toDouble() / count + age * 0.08) % 1.0
                    val base = if (frame.phase == Phase.CHARGE) start else start.add(dir.scale(f))
                    val spin = age * 0.55 + i * 1.3
                    val r = (if (frame.phase == Phase.CHARGE) 0.95 * (1.0 - f) + 0.1 else 0.35 + 0.25 * sin(f * Math.PI)) * (1.0 + 0.65 * holdPower)
                    val at = base.add(right.scale(cos(spin) * r)).add(orthoUp.scale(sin(spin) * r))
                    put(at, (0.12 + 0.06 * sin(spin * 2.0)) * (1.0 + 0.4 * holdPower), (f * 0.9).coerceIn(0.0, 0.99), i and 3, 0xFFD4FF)
                }
            }
            val imp = contactAt?.let { time - it } ?: return
            if (imp in 0.0..28.0) {
                val f = imp / 28.0
                val sparks = 8 + (8 * holdPower).toInt()
                for (i in 0 until sparks) {
                    val a = i * (2.0 * Math.PI / sparks) + imp * 0.12
                    val r = (0.25 + f * 1.25) * (1.0 + 0.65 * holdPower)
                    val at = frame.end.add(cos(a) * r, 0.15 + f * 1.1 + 0.2 * sin(i.toDouble()), sin(a) * r)
                    put(at, 0.14 * (1.0 + 0.45 * holdPower) * (1.0 - f * 0.5), f.coerceIn(0.0, 0.99), i and 3, 0xFFB8FF)
                }
            }
        }
    }

    private fun drawStrip(
        ctx: WorldRenderContext,
        texture: ResourceLocation,
        frames: Int,
        vertical: Boolean,
        emit: ((Vec3, Double, Double, Int, Int) -> Unit) -> Unit,
    ) {
        val cam = ctx.camera()
        val eye = cam.position
        val u = Vec3(cam.leftVector).scale(-1.0)
        val v = Vec3(cam.upVector)
        val out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
        var any = false
        emit { at, radius, age, turn, rgb ->
            if (age !in 0.0..1.0 || eye.distanceToSqr(at) < 0.25) return@emit
            any = true
            val frame = (age * frames).toInt().coerceAtMost(frames - 1)
            val rr = rgb shr 16 and 255
            val gg = rgb shr 8 and 255
            val bb = rgb and 255
            for (i in 0..3) {
                val k = (i + turn) and 3
                val x = if (i == 1 || i == 2) 1 else 0
                val y = if (i >= 2) 1 else 0
                val tx = if (k == 1 || k == 2) 1f else 0f
                val ty = if (k >= 2) 0f else 1f
                val p = at.add(u.scale((x * 2 - 1) * radius)).add(v.scale((y * 2 - 1) * radius))
                val vert = out.addVertex((p.x - eye.x).toFloat(), (p.y - eye.y).toFloat(), (p.z - eye.z).toFloat())
                    .setColor(rr, gg, bb, 255)
                if (vertical) vert.setUv(tx, (frame + ty) / frames)
                else vert.setUv((frame + tx) / frames, ty)
            }
        }
        if (!any) return
        val mesh = out.build() ?: return
        val view = RenderSystem.getModelViewStack()
        view.pushMatrix()
        view.identity().mul(ctx.positionMatrix())
        RenderSystem.applyModelViewMatrix()
        RenderSystem.disableBlend()
        RenderSystem.depthMask(true)
        RenderSystem.enableDepthTest()
        RenderSystem.disableCull()
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader)
        RenderSystem.setShaderTexture(0, texture)
        com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(mesh)
        RenderSystem.enableCull()
        view.popMatrix()
        RenderSystem.applyModelViewMatrix()
    }
}
