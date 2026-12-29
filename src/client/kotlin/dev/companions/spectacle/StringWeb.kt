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
 * Signature presentation for String Shot. Ariados's own body clips are played by
 * [dev.companions.AttackMotion] and [ChargeUp].
 * Draws hard-pixel sprites read directly from Cobblemon and Minecraft at runtime:
 * several pale silk threads fly in uneven arcs, stick to the target, and pull into a small
 * sagging web that fades. Scales cleanly with server-authoritative [CastFrame.power].
 * Visual only: never changes blocks or applies slowness.
 */
object StringWeb {
    private val SILK_BEAD = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/orb/orbshrink_white.png")
    private val IMPACT = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/impact/impact_bug.png")
    private val WEB = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/cobweb.png")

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
            if (frame.moveId != "stringshot") return@registerGlobalReceiver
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

            drawStrip(ctx, SILK_BEAD, 7, vertical = false) { put -> active.forEach { it.paintSilk(time, put) } }
            drawStrip(ctx, IMPACT, 7, vertical = true) { put -> active.forEach { it.paintImpact(time, put) } }
            drawStrip(ctx, WEB, 1, vertical = false) { put -> active.forEach { it.paintWeb(time, put) } }
        }
    }

    private class Cast(val world: ClientLevel, var frame: CastFrame) {
        private val bodyScale = actor().moveScale()
        val born = Stage.now
        private var holdPower: Double = frame.power.toDouble().coerceIn(0.0, 1.0)
        private var firedAt: Double? = null
        private var contactAt: Double? = null
        private var endedAt: Double? = null
        private var fireSounded = false
        private var hitSounded = false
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
            if (next.phase == Phase.FIRE && firedAt == null) {
                firedAt = Stage.now
                if (!fireSounded) {
                    fireSounded = true
                    world.playLocalSound(
                        lastOrigin.x, lastOrigin.y, lastOrigin.z,
                        SoundEvents.LLAMA_SPIT, SoundSource.NEUTRAL,
                        (0.45f + 0.25f * holdPower.toFloat()).coerceAtMost(0.9f),
                        1.45f - 0.25f * holdPower.toFloat(), false,
                    )
                }
            }
            if (next.contact && contactAt == null) {
                contactAt = Stage.now
                Stage.shake(next.end, 0.14 * (1.0 + 0.65 * holdPower), 3.0 + 2.0 * holdPower)
                if (!hitSounded) {
                    hitSounded = true
                    world.playLocalSound(
                        next.end.x, next.end.y, next.end.z,
                        SoundEvents.SLIME_BLOCK_PLACE, SoundSource.NEUTRAL,
                        (0.55f + 0.25f * holdPower.toFloat()).coerceAtMost(0.95f),
                        1.3f - 0.2f * holdPower.toFloat(), false,
                    )
                }
            }
            if (next.phase == Phase.REST || next.phase == Phase.DONE) {
                endedAt = endedAt ?: Stage.now
            }
        }

        fun tick(): Boolean {
            if (frame.canceled) return false
            actor()?.let { lastOrigin = computeOrigin(it) }
            val now = Stage.now
            if (now - born > 240.0) return false
            val end = endedAt
            if (end != null && now - end > 36.0 + 18.0 * holdPower) return false
            return true
        }

        private fun actor(): PokemonEntity? = world.getEntity(frame.actorId) as? PokemonEntity

        private fun computeOrigin(entity: PokemonEntity): Vec3 {
            val state = entity.delegate as? PosableState
            val mouth = state?.locatorStates?.get("mouth")?.getOrigin()
                ?: state?.locatorStates?.get("item")?.getOrigin()
            return mouth ?: entity.position().add(0.0, entity.bbHeight * 0.55, 0.0)
        }

        private fun originNow(): Vec3 = actor()?.let(::computeOrigin) ?: lastOrigin

        fun paintSilk(time: Double, put: (Vec3, Float, Int, Float, Int) -> Unit) {
            if (frame.canceled) return
            val origin = originNow()
            val target = frame.end
            val power = holdPower
            val to = target.subtract(origin)
            val dist = to.length().coerceAtLeast(0.01)
            val dir = to.scale(1.0 / dist)
            val side = dir.cross(Vec3(0.0, 1.0, 0.0)).let {
                if (it.lengthSqr() < 1e-4) Vec3(1.0, 0.0, 0.0) else it.normalize()
            }
            val up = side.cross(dir).normalize()

            // During charge: small silk knot pulsing at the mouth, growing with holdPower.
            if (frame.phase == Phase.CHARGE || frame.phase == Phase.AIM) {
                val pulse = 1.0 + 0.16 * sin(time * 0.9)
                val size = (0.16 + 0.24 * power) * pulse * bodyScale
                val count = 2 + (power * 3.0).toInt()
                for (i in 0 until count) {
                    val ang = time * 0.45 + i * (Math.PI * 2.0 / count)
                    val off = side.scale(cos(ang) * 0.08 * (1.0 + power)).add(up.scale(sin(ang) * 0.08 * (1.0 + power)))
                    put(origin.add(off), size.toFloat(), i % 3, 0.92f, 0xF4F2EA)
                }
                return
            }

            // During fire: several pale pixel threads flying in uneven arcs!
            val f0 = firedAt ?: born
            val age = (time - f0).coerceAtLeast(0.0)
            if (age > 24.0) return
            val threads = 4 + (power * 6.0).toInt() // 4 on tap, up to 10 on full charge
            val beads = 6 + (power * 4.0).toInt()
            for (tIdx in 0 until threads) {
                val seed = tIdx * 1.913 + 0.4
                val arcSide = bodyScale * sin(seed) * (0.28 + 0.35 * power)
                val arcUp = (0.22 + 0.32 * absFrac(cos(seed * 1.3))) * (1.0 + 0.55 * power)
                val lead = ((age - tIdx * 0.45) / (10.0 - 2.0 * power)).coerceIn(0.0, 1.0)
                if (lead <= 0.0) continue
                val fade = (1.0 - (age - 10.0) / 14.0).coerceIn(0.0, 1.0)
                if (fade <= 0.02) continue
                for (b in 0 until beads) {
                    val u = (lead - b * 0.055).coerceIn(0.0, 1.0)
                    if (u <= 0.0) continue
                    val bump = sin(u * Math.PI)
                    val pos = origin.add(to.scale(u))
                        .add(side.scale(arcSide * bump))
                        .add(up.scale(arcUp * bump))
                    val size = (0.11 + 0.10 * power) * (1.0 - b * 0.05) * bodyScale
                    val frameIdx = ((b + (age * 0.5).toInt()) % 5).coerceIn(0, 6)
                    val tint = if (b % 2 == 0) 0xF7F5EE else 0xDCDAD0
                    put(pos, size.toFloat(), frameIdx, (fade * 0.94).toFloat(), tint)
                }
            }
        }

        fun paintImpact(time: Double, put: (Vec3, Float, Int, Float, Int) -> Unit) {
            val c = contactAt ?: return
            val age = time - c
            if (age < 0.0 || age > 10.0) return
            val f = ((age / 10.0) * 6.0).toInt().coerceIn(0, 6)
            val size = bodyScale * (0.65 + 0.65 * holdPower) * (0.8 + 0.35 * (age / 10.0))
            val alpha = (1.0 - age / 10.0).coerceIn(0.0, 1.0).toFloat()
            put(frame.end, size.toFloat(), f, alpha, 0xF5F4EC)
        }

        fun paintWeb(time: Double, put: (Vec3, Float, Int, Float, Int) -> Unit) {
            val c = contactAt ?: return
            val age = time - c
            val life = 34.0 + 22.0 * holdPower
            if (age < 0.0 || age > life) return
            // Small web sticks, pulls tight, then gently sags downward and fades.
            val grow = (age / 4.0).coerceIn(0.0, 1.0)
            val sag = (age / life) * (0.28 + 0.18 * holdPower)
            val alpha = (1.0 - ((age - life * 0.45) / (life * 0.55)).coerceIn(0.0, 1.0)).toFloat() * 0.92f
            if (alpha <= 0.02f) return
            val baseSize = bodyScale * (0.58 + 0.56 * holdPower) * (0.55 + 0.45 * grow)
            val center = frame.end.add(0.0, -sag, 0.0)
            put(center, baseSize.toFloat(), 0, alpha, 0xF2F0E8)
            if (holdPower > 0.25) {
                val extra = 1 + (holdPower * 3.0).toInt()
                for (i in 0 until extra) {
                    val ang = i * 2.1 + 0.4
                    val r = bodyScale * (0.28 + 0.28 * holdPower)
                    val pos = center.add(cos(ang) * r, -0.06 * i - sag * 0.4, sin(ang) * r)
                    put(pos, (baseSize * 0.62).toFloat(), 0, alpha * 0.85f, 0xE2DFD4)
                }
            }
        }

        private fun absFrac(v: Double): Double = if (v < 0.0) -v else v
    }

    private fun drawStrip(
        ctx: WorldRenderContext,
        texture: ResourceLocation,
        frames: Int,
        vertical: Boolean,
        fill: ((Vec3, Float, Int, Float, Int) -> Unit) -> Unit,
    ) {
        val cam = ctx.camera()
        val eye = cam.position
        val right = Vec3(cam.leftVector).scale(-1.0)
        val up = Vec3(cam.upVector)

        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        RenderSystem.disableCull()
        RenderSystem.depthMask(false)
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader)
        RenderSystem.setShaderTexture(0, texture)
        val buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
        var any = false

        fill { pos, size, frameIdx, alpha, rgb ->
            if (alpha <= 0.01f || size <= 0.005f) return@fill
            any = true
            val f = frameIdx.coerceIn(0, frames - 1)
            val u0 = if (vertical) 0f else f.toFloat() / frames
            val u1 = if (vertical) 1f else (f + 1).toFloat() / frames
            val v0 = if (vertical) f.toFloat() / frames else 0f
            val v1 = if (vertical) (f + 1).toFloat() / frames else 1f
            val r = (rgb shr 16) and 0xFF
            val g = (rgb shr 8) and 0xFF
            val b = rgb and 0xFF
            val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
            val c = pos.subtract(eye)
            val rx = right.scale(size * 0.5)
            val uy = up.scale(size * 0.5)
            val p0 = c.subtract(rx).subtract(uy)
            val p1 = c.add(rx).subtract(uy)
            val p2 = c.add(rx).add(uy)
            val p3 = c.subtract(rx).add(uy)
            buf.addVertex(p0.x.toFloat(), p0.y.toFloat(), p0.z.toFloat()).setUv(u0, v1).setColor(r, g, b, a)
            buf.addVertex(p1.x.toFloat(), p1.y.toFloat(), p1.z.toFloat()).setUv(u1, v1).setColor(r, g, b, a)
            buf.addVertex(p2.x.toFloat(), p2.y.toFloat(), p2.z.toFloat()).setUv(u1, v0).setColor(r, g, b, a)
            buf.addVertex(p3.x.toFloat(), p3.y.toFloat(), p3.z.toFloat()).setUv(u0, v0).setColor(r, g, b, a)
        }
        if (any) {
            buf.build()?.let { com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(it) }
        }
        RenderSystem.depthMask(true)
        RenderSystem.enableCull()
        RenderSystem.disableBlend()
    }
}
