package dev.companions.spectacle

import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import org.slf4j.LoggerFactory
import java.util.Locale
import kotlin.math.abs

/** The colors of one element as it cools, in the same steps that Cobblemon uses, and the color of its burn. */
internal class Palette(val steps: IntArray, val burnt: Int) {
    fun at(age: Double) = steps[(age * steps.size).toInt().coerceIn(0, steps.size - 1)]

    companion object {
        val FIRE = Palette(intArrayOf(0xFFF6B3, 0xFFE872, 0xFFCC00, 0xFF8700, 0xFF4700, 0xA31F00), 0x140A06)
    }
}

/** A strip of square frames that Cobblemon already ships. It is read from the installed mod and never copied. */
internal enum class Sprite(path: String, val frames: Int, val vertical: Boolean = false) {
    FIST("hollowfist", 6),
    PUFF("fire/cloudyfire_white", 10),
    EMBER("fire/ember", 5),
    SPARK("electricity/electricity_yellow", 6, vertical = true),
    FOAM("water/fishsplash", 5),
    SLEEP("status/sleep_zzz", 16);

    val texture: ResourceLocation = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/$path.png")
}

/** Draws straight into the world. Everything takes world coordinates, an RGB color and an opacity from 0 to 1. */
internal class Painter private constructor(private val out: BufferBuilder, val eye: Vec3, left: Vector3f, up: Vector3f) {
    private val u = Vec3(left).scale(-1.0)
    private val v = Vec3(up)

    fun near(at: Vec3, blocks: Double) = eye.distanceToSqr(at) < blocks * blocks

    private fun put(p: Vec3, rgb: Int, alpha: Double) = out
        .addVertex((p.x - eye.x).toFloat(), (p.y - eye.y).toFloat(), (p.z - eye.z).toFloat())
        .setColor(rgb shr 16 and 255, rgb shr 8 and 255, rgb and 255, (alpha.coerceIn(0.0, 1.0) * 255).toInt())

    fun quad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, rgb: Int, alpha: Double) {
        if (!SpriteBudget.allowMark()) return
        put(a, rgb, alpha); put(b, rgb, alpha); put(c, rgb, alpha); put(d, rgb, alpha)
    }

    /** Square brush for stepped, full-bright strokes. */
    fun pixel(at: Vec3, radius: Double, color: Int) {
        if (near(at, 0.55)) return
        val x = u.scale(radius)
        val y = v.scale(radius)
        quad(at.subtract(x).subtract(y), at.add(x).subtract(y), at.add(x).add(y), at.subtract(x).add(y), color, 1.0)
    }

    /** One frame of [sprite] facing the viewer. [age] from 0 to 1 picks the frame, and [turn] is in quarter turns. */
    fun sprite(sprite: Sprite, at: Vec3, radius: Double, age: Double, turn: Int = 0, rgb: Int = 0xFFFFFF) {
        if (age !in 0.0..1.0 || eye.distanceToSqr(at) < 0.3) return
        if (!SpriteBudget.allowSprite()) return
        val frame = (age * sprite.frames).toInt().coerceAtMost(sprite.frames - 1)
        for (i in 0..3) {
            val k = (i + turn) and 3
            val x = if (i == 1 || i == 2) 1 else 0
            val y = if (i >= 2) 1 else 0
            val tx = if (k == 1 || k == 2) 1f else 0f
            val ty = if (k >= 2) 0f else 1f
            val vertex = put(at.add(u.scale((x * 2 - 1) * radius)).add(v.scale((y * 2 - 1) * radius)), rgb, 1.0)
            if (sprite.vertical) vertex.setUv(tx, (frame + ty) / sprite.frames)
            else vertex.setUv((frame + tx) / sprite.frames, ty)
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger("companions/frames")
        private var hooksRegistered = false

        private fun ensureHooks() {
            if (hooksRegistered) return
            hooksRegistered = true
            WorldRenderEvents.START.register { SpriteBudget.beginFrame() }
            WorldRenderEvents.END.register {
                val snap = SpriteBudget.endFrame()
                if (SpriteBudget.traceEnabled && (snap.attemptedSprites > 0 || snap.attemptedMarks > 0)) {
                    log.info(
                        "SPECTACLE_FRAME f={} sCap={} mCap={} sStride={} mStride={} sAtt={} sEmit={} sDrop={} mAtt={} mEmit={} mDrop={} draws={} drawMs={} frameMs={}",
                        snap.frame,
                        SpriteBudget.spriteCap,
                        SpriteBudget.markCap,
                        snap.spriteStride,
                        snap.markStride,
                        snap.attemptedSprites,
                        snap.emittedSprites,
                        snap.droppedSprites,
                        snap.attemptedMarks,
                        snap.emittedMarks,
                        snap.droppedMarks,
                        snap.drawCalls,
                        String.format(Locale.ROOT, "%.3f", snap.drawMs),
                        String.format(Locale.ROOT, "%.2f", snap.frameIntervalMs),
                    )
                }
            }
        }

        /** Two directions across [normal]. */
        fun basis(normal: Vec3): Pair<Vec3, Vec3> {
            val u = normal.cross(if (abs(normal.y) < 0.95) Vec3(0.0, 1.0, 0.0) else Vec3(1.0, 0.0, 0.0)).normalize()
            return u to u.cross(normal)
        }

        /** Paints marks that lie on blocks. With [light] the colors add up as light does. Without it they cover. */
        fun marks(ctx: WorldRenderContext, light: Boolean, paint: Painter.() -> Unit) = draw(ctx, DefaultVertexFormat.POSITION_COLOR, paint) {
            RenderSystem.enableBlend()
            if (light) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE)
            else RenderSystem.defaultBlendFunc()
            RenderSystem.depthMask(false)
            // The offset keeps them from flickering with the face of the block.
            RenderSystem.enablePolygonOffset()
            RenderSystem.polygonOffset(-1f, -10f)
            RenderSystem.setShader(GameRenderer::getPositionColorShader)
        }

        /** Paints solid pixels of one [sprite], so nothing needs sorting. */
        fun sprites(ctx: WorldRenderContext, sprite: Sprite, paint: Painter.() -> Unit) = draw(ctx, DefaultVertexFormat.POSITION_TEX_COLOR, paint) {
            RenderSystem.disableBlend()
            RenderSystem.depthMask(true)
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader)
            RenderSystem.setShaderTexture(0, sprite.texture)
        }

        private fun draw(ctx: WorldRenderContext, format: VertexFormat, paint: Painter.() -> Unit, prepare: () -> Unit) {
            ensureHooks()
            val startNanos = if (SpriteBudget.traceEnabled) System.nanoTime() else 0L
            val camera = ctx.camera()
            val out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, format)
            Painter(out, camera.position, camera.leftVector, camera.upVector).paint()
            val mesh = out.build()
            if (mesh == null) {
                if (startNanos != 0L) SpriteBudget.recordDraw(System.nanoTime() - startNanos)
                return
            }
            val view = RenderSystem.getModelViewStack()
            view.pushMatrix()
            view.identity().mul(ctx.positionMatrix())
            RenderSystem.applyModelViewMatrix()
            RenderSystem.enableDepthTest()
            RenderSystem.disableCull()
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            prepare()
            try {
                BufferUploader.drawWithShader(mesh)
            } finally {
                RenderSystem.polygonOffset(0f, 0f)
                RenderSystem.disablePolygonOffset()
                RenderSystem.enableCull()
                RenderSystem.depthMask(true)
                RenderSystem.defaultBlendFunc()
                RenderSystem.disableBlend()
                view.popMatrix()
                RenderSystem.applyModelViewMatrix()
                if (startNanos != 0L) SpriteBudget.recordDraw(System.nanoTime() - startNanos)
            }
        }
    }
}
