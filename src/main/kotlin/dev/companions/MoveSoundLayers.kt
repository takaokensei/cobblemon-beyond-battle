package dev.companions

import net.minecraft.sounds.SoundEvent
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.phys.Vec3

/** Quiet type-colored windup and travel cues layered under Cobblemon's own move sound. */
internal object MoveSoundLayers {
    private val supported = setOf("dragon", "flying", "normal", "fighting")

    fun supports(type: String?) = type?.lowercase()?.let { it in supported } == true

    fun play(level: ServerLevel, at: Vec3, type: String, stage: Stage, actorWidth: Double = 1.0) {
        val event = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("cobblemon", "impact.${type.lowercase()}"),
        )
        val random = RandomSource.create()
        val sizePitch = (1.15 - actorWidth.coerceIn(0.35, 2.5) * 0.12).toFloat()
        val (volume, centerPitch) = when (stage) {
            Stage.GATHER -> 0.24f to 0.78f
            Stage.TRAVEL -> 0.16f to 1.12f
        }
        val pitch = (centerPitch * sizePitch * (0.96f + random.nextFloat() * 0.08f)).coerceIn(0.55f, 1.5f)
        level.playSound(null, at.x, at.y, at.z, event, SoundSource.NEUTRAL, volume, pitch)
    }

    enum class Stage { GATHER, TRAVEL }
}
