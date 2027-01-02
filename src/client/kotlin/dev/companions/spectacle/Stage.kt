package dev.companions.spectacle

import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.settings.Settings
import java.util.UUID
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import kotlin.math.pow
import kotlin.math.sin

/** Keeps the effects of every move until they fade, even after the move itself is gone. */
object Stage {
    private class Shake(val at: Vec3, val born: Double, val strength: Double, val ticks: Double)

    private const val MOST = 8
    private val blocked = java.lang.Boolean.getBoolean("companions.particlesOnly")
    val enabled get() = !blocked && Settings.now.effects
    private var level: ClientLevel? = null
    private val fireSprites = listOf(Sprite.PUFF, Sprite.EMBER)
    private val shows = ArrayDeque<FlameShow>()
    private val blasts = ArrayDeque<Blast>()
    private val splashes = ArrayDeque<Splash>()
    private val bolts = linkedMapOf<UUID, Thunderbolt>()
    private val orbs = linkedMapOf<UUID, ShadowBall>()
    private val auras = linkedMapOf<UUID, AuraSphere>()
    private val shakes = ArrayDeque<Shake>()

    /** Client ticks since the game started. The partial tick is added when painting. */
    @JvmStatic
    var now = 0.0
        private set

    internal fun add(show: FlameShow) { if (enabled) shows += show }

    internal fun add(blast: Blast) {
        if (!enabled) return
        blasts += blast
        while (blasts.size > MOST) blasts.removeFirst()
    }

    internal fun add(splash: Splash) {
        splashes += splash
        while (splashes.size > MOST) splashes.removeFirst()
        shake(splash.at, 0.45, 5.0)
    }

    internal fun thunder(world: ClientLevel, frame: CastFrame) {
        if (!enabled || world !== level || !frame.end.lengthSqr().isFinite()) return
        // A spectator who first sees FIRE must not see a second strike.
        if (frame.phase == Phase.CHARGE && !frame.canceled && frame.action !in bolts) {
            bolts[frame.action] = Thunderbolt(world, frame)
            if (bolts.size > MOST) bolts.remove(bolts.keys.first())
        }
        bolts[frame.action]?.receive(frame)
    }

    internal fun shadow(world: ClientLevel, frame: CastFrame) {
        if (!enabled || world !== level || !frame.end.lengthSqr().isFinite()) return
        val start = frame.phase == Phase.CHARGE || (frame.phase == Phase.AIM && frame.power > 0f)
        if (start && !frame.canceled && frame.action !in orbs) {
            orbs[frame.action] = ShadowBall(world, frame)
            if (orbs.size > MOST) orbs.remove(orbs.keys.first())
        }
        orbs[frame.action]?.receive(frame)
        Umbra.receive(world, frame)
    }

    internal fun aura(world: ClientLevel, frame: CastFrame) {
        if (!enabled || world !== level || !frame.end.lengthSqr().isFinite()) return
        if (frame.phase == Phase.CHARGE && !frame.canceled && frame.action !in auras) {
            auras[frame.action] = AuraSphere(world, frame)
            if (auras.size > MOST) auras.remove(auras.keys.first())
        }
        auras[frame.action]?.receive(frame)
    }

    internal fun shake(at: Vec3, strength: Double, ticks: Double) {
        if (enabled) shakes += Shake(at, now, strength, ticks)
    }

    fun tick(mc: Minecraft) {
        if (mc.level !== level) {
            level = mc.level
            shows.clear(); blasts.clear(); splashes.clear(); bolts.clear(); orbs.clear(); auras.clear(); shakes.clear()
        }
        if (mc.isPaused) return
        now += 1
        Umbra.tick(mc)
        shows.removeIf { it.over(now) }
        blasts.removeIf { it.over(now) }
        splashes.removeIf { it.over(now) }
        bolts.values.removeIf { it.over(now) }
        orbs.values.removeIf { it.over() }
        auras.values.removeIf { it.over() }
        shakes.removeIf { now - it.born > it.ticks }
    }

    fun paint(ctx: WorldRenderContext) {
        if (shows.isEmpty() && blasts.isEmpty() && splashes.isEmpty() && bolts.isEmpty() && orbs.isEmpty() && auras.isEmpty()) return
        val partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false).toDouble()
        val time = now + partial
        val eye = ctx.camera().position
        if (bolts.isNotEmpty()) {
            Painter.marks(ctx, light = false) { bolts.values.forEach { it.paint(this, time) } }
            Painter.sprites(ctx, Sprite.SPARK) { bolts.values.forEach { it.sparks(this, time) } }
        }
        if (orbs.isNotEmpty() || auras.isNotEmpty()) {
            val right = Vec3(ctx.camera().leftVector).scale(-1.0)
            val up = Vec3(ctx.camera().upVector)
            Painter.marks(ctx, light = false) { orbs.values.forEach { it.paint(this, right, up, time) } }
            Painter.marks(ctx, light = false) { auras.values.forEach { it.paint(this, right, up, time) } }
        }
        if (splashes.isNotEmpty()) {
            Painter.marks(ctx, light = false) { splashes.forEach { it.wet(this, time) } }
            Painter.sprites(ctx, Sprite.FOAM) { splashes.forEach { it.spray(this, time) } }
        }
        if (shows.isEmpty() && blasts.isEmpty()) return
        val near = blasts.filter { it.at.distanceToSqr(eye) < 64.0 * 64.0 }
        if (near.isNotEmpty()) {
            Painter.marks(ctx, light = false) { near.forEach { it.paintBurn(this, time) } }
            Painter.marks(ctx, light = true) { near.forEach { it.paintHeat(this, time) } }
        }
        for (sprite in fireSprites) Painter.sprites(ctx, sprite) {
            near.forEach { it.paint(this, sprite, time) }
            shows.forEach { it.paint(this, sprite, time, partial) }
        }
    }

    /** Block light around the moves, as `position -> level`. */
    @JvmStatic
    fun lights(add: java.util.function.ObjIntConsumer<BlockPos>) {
        shows.forEach { it.lights { at, light -> add.accept(BlockPos.containing(at), light) } }
        for (bolt in bolts.values) bolt.lights { at, light -> add.accept(BlockPos.containing(at), light) }
        for (aura in auras.values) aura.lights { at, light -> add.accept(BlockPos.containing(at), light) }
        ChargeUp.lights { at, light -> add.accept(BlockPos.containing(at), light) }
        for (blast in blasts) blast.light(now).takeIf { it > 0 }?.let { add.accept(blast.lamp, it) }
    }

    /**
     * Degrees to turn the camera, as yaw and pitch. The player does not turn, so the aim stays put. Minecraft's own
     * "Distortion Effects" and our own setting scale it, and 0% in either turns it off.
     */
    @JvmStatic
    fun sway(eye: Vec3, partial: Float): DoubleArray? {
        if (shakes.isEmpty()) return null
        val scale = Minecraft.getInstance().options.screenEffectScale().get() * Settings.now.shake / 100
        if (scale <= 0.0) return null
        val time = now + partial
        val power = shakes.sumOf {
            val left = (1 - (time - it.born) / it.ticks).coerceIn(0.0, 1.0)
            it.strength * left.pow(2) * (1 - it.at.distanceTo(eye) / 16).coerceIn(0.0, 1.0)
        }.coerceAtMost(1.2) * scale
        return doubleArrayOf(sin(time * 2.9) * power * 0.7, sin(time * 3.7 + 1) * power * 0.9)
    }
}
