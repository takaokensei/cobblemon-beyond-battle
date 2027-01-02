package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import dev.companions.settings.Settings
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.ShaderInstance
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL30
import org.slf4j.LoggerFactory
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Gengar's Shadow Ball as a scene: the ball is a black hole, the world around it gives way to a realm with a grinning
 * sky, and the hit pulls everything back in. umbra.fsh draws the whole screen from the picture and its two depths.
 */
internal object Umbra {
    const val LAUNCH = 60.0
    const val HIT = 68.0
    private const val END = 100.0
    private const val BACK = 17.0
    private val log = LoggerFactory.getLogger("companions/umbra")

    private var shader: ShaderInstance? = null
    private var copy: RenderTarget? = null
    private var ground: RenderTarget? = null
    private var grounded = false
    private var broken = false
    private var scene: Scene? = null
    private val iris = if (FabricLoader.getInstance().isModLoaded("iris")) runCatching {
        val type = Class.forName("net.irisshaders.iris.api.v0.IrisApi")
        type.getMethod("isShaderPackInUse") to type.getMethod("getInstance").invoke(null)
    }.getOrNull() else null

    /** A shader pack draws the world in its own way, so the older drawing plays there. */
    private val ready get() = !broken && Settings.now.scenes && Stage.enabled && shader != null &&
        iris?.let { (use, api) -> use.invoke(api) == true } != true

    fun register() {
        CoreShaderRegistrationCallback.EVENT.register { it.register(id("umbra"), DefaultVertexFormat.POSITION) { s -> shader = s } }
        // Creatures come after this point, so what is nearer than this depth is a creature.
        WorldRenderEvents.BEFORE_ENTITIES.register { ctx ->
            grounded = false
            if (scene == null || ctx.world() !== scene?.world) return@register
            grounded = attempt { ground = take(ground, color = false) }
        }
        WorldRenderEvents.LAST.register(::paint)
    }

    private fun id(path: String) = ResourceLocation.fromNamespaceAndPath("companions", path)

    private fun attempt(work: () -> Unit): Boolean = runCatching(work).onFailure {
        broken = true
        scene = null
        log.warn("The scene of Shadow Ball is off for this game: {}", it.toString())
    }.isSuccess

    fun plays(frame: CastFrame) = scene?.action == frame.action

    fun receive(world: ClientLevel, frame: CastFrame) {
        val now = scene
        if (now?.action == frame.action) return now.receive(frame)
        if (frame.phase != Phase.CHARGE || frame.canceled || !ready) return
        val actor = world.getEntity(frame.actorId) as? PokemonEntity ?: return
        if (actor.uuid != frame.actorUuid || actor.pokemon.species.showdownId() != "gengar") return
        val player = Minecraft.getInstance().player ?: return
        val mine = actor.ownerUUID == player.uuid
        // Somebody else's scene does not take the sky of a player who is busy elsewhere.
        if (!mine && (now != null || actor.distanceToSqr(player) > 24.0 * 24.0)) return
        scene = Scene(world, actor, frame, mine).also { it.receive(frame) }
    }

    fun tick(mc: Minecraft) {
        val now = scene ?: return
        if (mc.level !== now.world || now.over()) { scene = null; return }
        val player = mc.player ?: return
        if (player.hurtTime > 0 || player.isShiftKeyDown || player.distanceToSqr(now.actor) > 40.0 * 40.0) now.leave()
    }

    /** Where the camera stands instead of at the eyes of the player. Null outside a scene. */
    @JvmStatic
    fun view(eye: Vec3, yaw: Float, pitch: Float, partial: Float): Shot? = scene?.view(eye, yaw, pitch, Stage.now + partial)

    @JvmStatic
    fun away(): Boolean = scene?.away == true

    /** From [far] on the player is in the picture. Nearer, the camera would look out from inside the head. */
    class Shot(@JvmField val at: Vec3, @JvmField val yaw: Float, @JvmField val pitch: Float, @JvmField val far: Boolean)

    private fun take(old: RenderTarget?, color: Boolean): RenderTarget {
        val main = Minecraft.getInstance().mainRenderTarget
        var to = old
        if (to == null || to.width != main.width || to.height != main.height) {
            to?.destroyBuffers()
            to = TextureTarget(main.width, main.height, true, Minecraft.ON_OSX)
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId)
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId)
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height,
            GL11.GL_DEPTH_BUFFER_BIT or (if (color) GL11.GL_COLOR_BUFFER_BIT else 0), GL11.GL_NEAREST)
        main.bindWrite(false)
        return to
    }

    private fun paint(ctx: WorldRenderContext) {
        val now = scene ?: return
        val shader = shader ?: return
        if (!grounded || ctx.world() !== now.world || Minecraft.getInstance().isPaused && copy == null) return
        attempt {
            val time = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val eye = ctx.camera().position
            copy = take(copy, color = true)
            val project = Matrix4f(ctx.projectionMatrix()).mul(ctx.positionMatrix())
            shader.safeGetUniform("Project").set(project)
            shader.safeGetUniform("Unproject").set(Matrix4f(project).invert())
            now.light(time, eye) { name, x, y, z, w -> shader.safeGetUniform(name).set(x.toFloat(), y.toFloat(), z.toFloat(), w.toFloat()) }
            shader.setSampler("Scene", copy!!.colorTextureId)
            shader.setSampler("Depth", copy!!.depthTextureId)
            shader.setSampler("Ground", ground!!.depthTextureId)
            RenderSystem.disableDepthTest()
            RenderSystem.depthMask(false)
            RenderSystem.disableBlend()
            RenderSystem.disableCull()
            RenderSystem.setShader { shader }
            val out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION)
            out.addVertex(-1f, -1f, 0f); out.addVertex(1f, -1f, 0f); out.addVertex(1f, 1f, 0f); out.addVertex(-1f, 1f, 0f)
            BufferUploader.drawWithShader(out.buildOrThrow())
        }
        RenderSystem.enableCull()
        RenderSystem.depthMask(true)
        RenderSystem.enableDepthTest()
        RenderSystem.defaultBlendFunc()
    }

    private fun ease(u: Double): Double { val x = u.coerceIn(0.0, 1.0); return x * x * (3 - 2 * x) }
    private fun ramp(t: Double, from: Double, to: Double) = ease((t - from) / (to - from))

    /** Eased through points of tick and value. */
    private fun track(t: Double, vararg keys: Pair<Double, Double>): Double {
        if (t <= keys.first().first) return keys.first().second
        for (i in 1 until keys.size) if (t <= keys[i].first) {
            val (a, x) = keys[i - 1]; val (b, y) = keys[i]
            return x + (y - x) * ease((t - a) / (b - a))
        }
        return keys.last().second
    }

    private class Scene(val world: ClientLevel, val actor: PokemonEntity, private var frame: CastFrame, private val mine: Boolean) {
        val action = frame.action
        private val playback = Playback()
        private val born = Stage.now - frame.phaseAge
        private val size = (actor.pokemon.form.baseScale * actor.pokemon.scaleModifier).toDouble().coerceIn(0.4, 3.0)
        private val start = actor.position()
        private val front = frame.end.subtract(start).multiply(1.0, 0.0, 1.0).let { if (it.lengthSqr() < 0.01) actor.lookAngle else it }.normalize()
        // The camera stays on the side of the player, so the way there never crosses the throw.
        private val side = front.cross(Vec3(0.0, 1.0, 0.0)).let {
            val eye = Minecraft.getInstance().player?.eyePosition ?: start
            if (eye.subtract(start).dot(it) < 0) it.scale(-1.0) else it
        }
        private var hit: Double? = null
        private var left: Double? = null
        private var ball: Vec3? = null
        private var launch: Vec3? = null
        var away = false
            private set

        private fun spot(ahead: Double, aside: Double, up: Double) =
            start.add(front.scale(ahead * size)).add(side.scale(aside * size)).add(0.0, up * size, 0.0)

        /** A little away from the camera, so the ball does not cover the face. */
        private fun aside(blocks: Double) = side.scale(-blocks)

        fun receive(next: CastFrame) {
            if (next.totalAge < frame.totalAge) return
            val now = playback.update(next.phase, next.phaseAge, next.totalAge, next.canceled, next.contact)
            frame = next
            if (now) {
                hit = Stage.now
                Stage.shake(next.end, 1.1, 12.0)
            }
            if (playback.ended && hit == null) leave()
        }

        fun leave() { if (left == null) left = Stage.now }
        fun over() = actor.isRemoved || !actor.isAlive || Stage.now - born > END + 10 || hit == null && left?.let { Stage.now - it > 12 } == true

        /** Between the hands. It grows away from the body, so Gengar stays in view. */
        private fun held(age: Double, radius: Double): Vec3 {
            val spots = (actor.delegate as? PosableState)?.locatorStates
            val at = spots?.let { it["target"] ?: it["special"] }?.getOrigin()?.takeIf { it.distanceToSqr(actor.eyePosition) < 6 * size * size }
                ?: actor.eyePosition
            val reach = frame.end.subtract(at).normalize()
            return at.add(reach.scale(0.32 * size + radius * 2.4)).add(aside(radius * 2.6)).add(0.0, -0.36 * size + 0.02 * sin(age * 0.4), 0.0)
        }

        fun light(time: Double, eye: Vec3, set: (String, Double, Double, Double, Double) -> Unit) {
            val age = time - born
            val after = hit?.let { time - it }
            val gone = left?.takeIf { hit == null }?.let { 1 - ((time - it) / 10).coerceIn(0.0, 1.0) } ?: 1.0
            var radius = track(age, 4.0 to 0.0, 9.0 to 0.03, 13.0 to 0.025, 18.0 to 0.06, 22.0 to 0.05, 30.0 to 0.085, 34.0 to 0.075,
                44.0 to 0.115, 50.0 to 0.12, 58.0 to 0.085, LAUNCH to 0.15) * size * gone * (1 + 0.5 * frame.power)
            var trail = 0.0
            if (after != null) radius = 0.0
            val at = if (age < LAUNCH) held(age, radius) else {
                val from = launch ?: (ball ?: held(age, radius)).also { launch = it }
                trail = ((age - LAUNCH) / 2).coerceIn(0.0, 1.0) * (if (after == null) 1.0 else 0.0)
                from.lerp(frame.end, ((age - LAUNCH) / (HIT - LAUNCH)).coerceIn(0.0, 0.95))
            }
            if (after == null) ball = at
            fun put(name: String, p: Vec3, w: Double) = set(name, p.x - eye.x, p.y - eye.y, p.z - eye.z, w)
            put("Hole", at, radius)
            val lean = front.scale(0.30).add(side.scale(0.22)).add(0.0, 1.0, 0.0).normalize()
            set("Spin", lean.x, lean.y, lean.z, ramp(age, 8.0, 24.0))
            put("Trail", launch ?: at, trail)
            // It opens from the ball, and the hit pulls it back in.
            var reach = if (age < 20) 0.0 else ((age - 20) / 16).coerceIn(0.0, 1.0).let { it * it * it * 62 + it * 4 }
            if (after != null) reach = if (after < 5) 62.0 else 26 * (1 - ((after - 5) / (BACK - 5)).coerceIn(0.0, 1.0)).let { it * it }
            put("Realm", if (after != null) frame.end else ball ?: at, reach * gone)
            val sky = start.add(0.0, 1.1 * size, 0.0).subtract(spot(3.3, 2.0, 0.4)).normalize().add(0.0, 0.40, 0.0).normalize()
            set("Face", sky.x, sky.y, sky.z, ramp(age, 37.0, 43.0) + ramp(age, 47.0, 53.0))
            put("Blast", frame.end, after?.takeIf { it < 24 } ?: -1.0)
            val dark = ramp(age, 4.0, 22.0) * 0.62 * gone * (after?.let { 1 - ramp(it, 3.0, 16.0) } ?: 1.0)
            set("Mood", start.y + 0.01 - eye.y, age / 20, dark, size)
        }

        /** Steps in front of a wall instead of looking through it. */
        private fun free(from: Vec3, to: Vec3): Vec3 {
            val stop = world.clip(ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, actor))
            return if (stop.type == HitResult.Type.MISS) to else stop.location.add(from.subtract(to).normalize().scale(0.25))
        }

        fun view(eye: Vec3, yaw: Float, pitch: Float, time: Double): Shot? {
            away = false
            if (!mine || Settings.now.shake == 0) return null
            val age = time - born
            val quit = left?.let { 1 - ease((time - it) / 8) } ?: 1.0
            val weight = ramp(age, 2.0, 15.0) * (1 - ramp(age, 84.0, 97.0)) * quit
            if (weight <= 0) return null
            val middle = spot(0.25, 0.0, 1.05)
            val at: Vec3
            val look: Vec3
            if (age < LAUNCH - 1) {
                // A slow push toward the ball that stops dead for the grin.
                val near = ramp(age, 8.0, 48.0)
                at = spot(3.9 - 0.6 * near, 2.9 - 0.9 * near, 0.9 - 0.5 * near)
                look = spot(0.3, 0.0, 0.8 + 1.05 * near)
            } else {
                // One cut, to behind the shoulder, and it runs beside the ball to the target.
                val rush = ramp(age, LAUNCH - 1, HIT + 1)
                val beside = frame.end.subtract(front.scale(2.9)).add(side.scale(2.1)).add(0.0, 0.25, 0.0)
                at = spot(-3.3, 3.3, 1.8).lerp(beside, rush)
                look = frame.end.lerp(middle, 0.45 * (1 - rush))
            }
            val stand = free(middle.add(0.0, 0.4 * size, 0.0), at)
            val to = look.subtract(stand)
            val turn = Math.toDegrees(-atan2(to.x, to.z))
            val tilt = Math.toDegrees(-atan2(to.y, hypot(to.x, to.z)))
            away = weight > 0.02
            val around = ((turn - yaw) % 360 + 540) % 360 - 180
            val place = eye.lerp(stand, weight)
            return Shot(place, (yaw + around * weight).toFloat(), (pitch + (tilt - pitch) * weight).toFloat(), place.distanceTo(eye) > 1.1)
        }
    }
}
