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
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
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
 * Moves that are a whole scene. For some seconds a shader of their own draws the full screen from the picture and its
 * two depths, and the camera is led. What a scene shows is in its own file, and the older drawing plays without it.
 */
internal object Scenes {
    private val log = LoggerFactory.getLogger("companions/scenes")

    private val all = mapOf<Pair<String, String>, (ClientLevel, PokemonEntity, CastFrame, Boolean) -> Scene>(
        ("gengar" to "shadowball") to ::Umbra,
        ("mewtwo" to "psychic") to ::Mindbreak,
        ("dragonite" to "dracometeor") to ::Starfall,
        ("articuno" to "blizzard") to ::Stillness,
    )
    private val shaders = mutableMapOf<String, ShaderInstance>()
    private var copy: RenderTarget? = null
    private var ground: RenderTarget? = null
    private var bodies: RenderTarget? = null
    private var grounded = false
    private var broken = false
    private var scene: Scene? = null
    private val iris = if (FabricLoader.getInstance().isModLoaded("iris")) runCatching {
        val type = Class.forName("net.irisshaders.iris.api.v0.IrisApi")
        type.getMethod("isShaderPackInUse") to type.getMethod("getInstance").invoke(null)
    }.getOrNull() else null

    /** A shader pack draws the world in its own way, so the older drawing plays there. */
    private val ready get() = !broken && Settings.now.scenes && Stage.enabled &&
        iris?.let { (use, api) -> use.invoke(api) == true } != true

    fun register() {
        CoreShaderRegistrationCallback.EVENT.register { ctx ->
            for (name in listOf("umbra", "mindbreak", "starfall", "stillness")) ctx.register(id(name), DefaultVertexFormat.POSITION) { shaders[name] = it }
        }
        // Creatures come after this point, so what is nearer than this depth is a creature.
        WorldRenderEvents.BEFORE_ENTITIES.register { ctx ->
            grounded = false
            if (scene == null || ctx.world() !== scene?.world) return@register
            grounded = attempt { ground = take(ground, color = false) }
        }
        // Clouds, rain, water and particles come later. They must not count as creatures, so the depth is taken here.
        WorldRenderEvents.AFTER_ENTITIES.register { if (grounded) grounded = attempt { bodies = take(bodies, color = false) } }
        WorldRenderEvents.LAST.register(::paint)
    }

    private fun id(path: String) = ResourceLocation.fromNamespaceAndPath("companions", path)

    private fun attempt(work: () -> Unit): Boolean = runCatching(work).onFailure {
        broken = true
        scene?.leave()
        scene = null
        log.warn("Move scenes are off for this game: {}", it.toString())
    }.isSuccess

    fun plays(frame: CastFrame) = scene?.action == frame.action

    fun receive(world: ClientLevel, frame: CastFrame) {
        val now = scene
        if (now?.action == frame.action) return now.receive(frame)
        if (frame.phase != Phase.CHARGE || frame.canceled || !ready) return
        val actor = world.getEntity(frame.actorId) as? PokemonEntity ?: return
        if (actor.uuid != frame.actorUuid) return
        val make = all[actor.pokemon.species.showdownId() to frame.moveId] ?: return
        val player = Minecraft.getInstance().player ?: return
        val mine = actor.ownerUUID == player.uuid
        // Somebody else's scene does not take the sky of a player who is busy elsewhere.
        if (!mine && (now != null || actor.distanceToSqr(player) > 24.0 * 24.0)) return
        now?.leave()
        scene = make(world, actor, frame, mine).also { it.receive(frame) }
    }

    fun tick(mc: Minecraft) {
        val now = scene ?: return
        if (mc.level !== now.world || now.over()) { now.leave(); scene = null; return }
        val player = mc.player ?: return
        if (player.hurtTime > 0 || player.isShiftKeyDown || player.distanceToSqr(now.actor) > 40.0 * 40.0) now.leave()
    }

    /** Where the camera stands instead of at the eyes of the player. Null outside a scene. */
    @JvmStatic
    fun view(eye: Vec3, yaw: Float, pitch: Float, partial: Float): Shot? = scene?.view(eye, yaw, pitch, Stage.now + partial)

    @JvmStatic
    fun away(): Boolean = scene?.away == true

    @JvmStatic
    fun fov(chosen: Double): Double = scene?.let { chosen + (70.0 - chosen) * it.weight } ?: chosen

    /** Every player but one who is being hit, and sometimes the partner. */
    @JvmStatic
    fun leavesOut(entity: Entity): Boolean = scene?.let { it.away && (entity is Player && !it.hits(entity) || it.alone(entity)) } == true

    /** The scene draws the move itself, so Cobblemon's particles of that move stay out of it. */
    @JvmStatic
    fun hides(effect: ResourceLocation): Boolean = scene?.let { it !is Umbra && effect.path.startsWith(it.move) } == true

    /** The scene brings its own sound, so the one the move has elsewhere stays out of it. */
    @JvmStatic
    fun mutes(sound: SoundInstance): Boolean = scene?.mutes(sound.location, Vec3(sound.x, sound.y, sound.z)) == true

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
        val shader = shaders[now.shader] ?: return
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
            shader.setSampler("Depth", bodies!!.depthTextureId)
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
}
