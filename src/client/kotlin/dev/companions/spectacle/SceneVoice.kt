package dev.companions.spectacle

import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.phys.Vec3
import org.slf4j.LoggerFactory

/**
 * The two recordings of a scene: one leads up to the hit, the other starts at it. The scene plays them itself, because
 * a sound sent by the server could not be stopped when the move ends early.
 */
internal class SceneVoice(private val name: String, private val mine: Boolean) {
    private val sounds = Minecraft.getInstance().soundManager
    private var lead: Take? = null

    /** Without recordings of its own, a scene keeps the sounds the move has elsewhere. */
    val recorded = sounds.getSoundEvent(id("prep")) != null


    fun begin(at: Vec3) { if (recorded) lead = play("prep", at) }

    fun hit(at: Vec3) {
        lead?.fade(1)
        if (recorded) play("hit", at)
    }

    /** The move ended early. A hit that already sounds rings out by itself. */
    fun fade() { lead?.fade(6) }

    private fun id(part: String) = ResourceLocation.fromNamespaceAndPath("companions", "scene.$name.$part")

    private fun play(part: String, at: Vec3) = Take(id(part), at, mine).also {
        sounds.play(it)
        if (trace) log.info("SceneVoice play={} mine={}", it.location, mine)
    }

    /** The camera of the trainer leaves the player, so the trainer hears it at the ear. Others hear where it happens. */
    private class Take(id: ResourceLocation, at: Vec3, mine: Boolean) :
        AbstractTickableSoundInstance(SoundEvent.createVariableRangeEvent(id), SoundSource.NEUTRAL, RandomSource.create()) {
        private var left = -1
        private var all = 1

        init {
            if (mine) { relative = true; attenuation = SoundInstance.Attenuation.NONE } else { x = at.x; y = at.y; z = at.z }
        }

        fun fade(ticks: Int) { if (left < 0) { left = ticks; all = ticks } }

        override fun tick() {
            if (left < 0) return
            volume = left.toFloat() / all
            if (left-- == 0) stop()
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger("companions/sound")
        private val trace = java.lang.Boolean.getBoolean("companions.trace")
    }
}
