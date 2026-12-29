package dev.companions

import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.phys.Vec3
import org.slf4j.LoggerFactory

private val soundLog = LoggerFactory.getLogger("companions/sound")
private val traceAudio = java.lang.Boolean.getBoolean("companions.trace")

/** One non-repeating Cobblemon sample spans the wind-up, jet and release. */
private class FlameVoice(origin: Vec3) : AbstractTickableSoundInstance(
    CompanionsSounds.ACTOR, SoundSource.NEUTRAL, RandomSource.create(),
) {
    private var follow: (() -> Vec3?)? = null
    private var fadeTicks = 0

    init {
        volume = 0.65f
        moveTo(origin)
    }

    private fun moveTo(pos: Vec3) {
        x = pos.x
        y = pos.y
        z = pos.z
    }

    // The envelope and mouth tracking share one playback instance.
    // Neither the sustain nor the tail starts a second copy of the recording.
    fun ignite(origin: Vec3, mouth: () -> Vec3?) {
        moveTo(origin)
        volume = 1f
        if (traceAudio) soundLog.info("FieldAudio stage=ignite gain={}", volume)
        follow = mouth
        if (traceAudio) soundLog.info("FieldAudio stage=follow tracking=mouth")
    }

    fun release() {
        follow = null
        if (traceAudio) soundLog.info("FieldAudio stage=detach tracking=off")
        fadeTicks = RELEASE_TICKS
        if (traceAudio) soundLog.info("FieldAudio stage=fade fadeTicks={}", fadeTicks)
    }

    override fun tick() {
        if (fadeTicks > 0) {
            fadeTicks--
            volume = fadeTicks.toFloat() / RELEASE_TICKS
            if (fadeTicks == 0) stop()
            return
        }
        val mouth = follow ?: return
        val pos = mouth() ?: return stop()
        moveTo(pos)
    }

    fun halt() = stop()

    private companion object {
        const val RELEASE_TICKS = 6
    }
}

internal class FieldSoundController(private val client: Minecraft) {
    private var mouth: Vec3? = null
    private var voice: FlameVoice? = null
    private var impact: SimpleSoundInstance? = null
    private var firing = false
    private var released = false
    private var disposed = false

    fun updatePhase(phase: Phase, origin: Vec3, originSupplier: () -> Vec3?) {
        if (disposed || released) return
        if (phase == Phase.REST) {
            released = true
            if (firing) voice?.release() else voice?.halt()
            firing = false
            return
        }
        if (phase != Phase.CHARGE && phase != Phase.FIRE) return
        mouth = origin

        // Start the built-in attack transient during the eight-tick wind-up.
        // An observer who first sees FIRE still gets the actor sound exactly once.
        val actor = voice ?: FlameVoice(origin).also {
            voice = it
            client.soundManager.play(it)
            if (traceAudio) soundLog.info("FieldAudio play=actor event={}", it.location)
        }
        if (phase == Phase.FIRE && !firing) {
            firing = true
            actor.ignite(origin, originSupplier)
        }
    }

    fun playImpact(phase: Phase, endPos: Vec3) {
        if (disposed || !firing || impact != null || phase != Phase.FIRE) return
        val surface = mouth?.let { flameSurface(client, it, endPos) }
        val distance = client.gameRenderer.mainCamera.position.distanceToSqr(endPos)
        val random = RandomSource.create()
        val volume = surface?.flameGain(distance) ?: 1f
        val pitch = surface?.flamePitch(distance, (random.nextFloat() - 0.5f) * 0.07f) ?: 1f
        val hit = SimpleSoundInstance(
            CompanionsSounds.TARGET.location, SoundSource.NEUTRAL, volume, pitch,
            random, false, 0, SoundInstance.Attenuation.LINEAR,
            endPos.x, endPos.y, endPos.z, false,
        )
        impact = hit
        client.soundManager.play(hit)
        if (traceAudio) soundLog.info("FieldAudio play=target event={} pos={} surface={} volume={} pitch={}",
            hit.location, endPos, surface, volume, pitch)
    }

    /** The cast ended by itself. After a lag spike its last phase may never have been seen, so fade instead of cutting. */
    fun finish(pos: Vec3?) {
        if (disposed || released || !firing) return cancel(pos)
        voice?.release()
        released = true
        disposed = true
        if (traceAudio) soundLog.info("FieldAudio disposed pos={}", pos)
    }

    fun cancel(pos: Vec3?) {
        if (disposed) return
        disposed = true
        // Stop only this order's instances. Cancel never starts a release sound.
        voice?.let {
            it.halt()
            client.soundManager.stop(it)
        }
        impact?.let { client.soundManager.stop(it) }
        if (traceAudio) soundLog.info("FieldAudio disposed pos={}", pos)
    }
}
