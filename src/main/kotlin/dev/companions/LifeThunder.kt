package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LightningBolt
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import java.util.WeakHashMap

internal enum class ThunderReaction { NONE, STARTLE, ELECTRIC }

/** A quick server-side reaction to a nearby strike. It never changes health, blocks or items. */
internal object LifeThunder {
    private const val RADIUS = 16.0
    private const val SMALL_WIDTH = 0.85
    private const val COOLDOWN = 100
    private val nextReaction = WeakHashMap<PokemonEntity, Int>()
    private var hasOrder: (PokemonEntity) -> Boolean = { false }

    fun reaction(isElectric: Boolean, width: Double, canReact: Boolean): ThunderReaction = when {
        !canReact -> ThunderReaction.NONE
        isElectric -> ThunderReaction.ELECTRIC
        width <= SMALL_WIDTH -> ThunderReaction.STARTLE
        else -> ThunderReaction.NONE
    }

    fun register(activeOrder: (PokemonEntity) -> Boolean = { false }) {
        hasOrder = activeOrder
        ServerEntityEvents.ENTITY_LOAD.register { entity, level ->
            val bolt = entity as? LightningBolt ?: return@register
            val serverLevel = level as? ServerLevel ?: return@register
            val area = bolt.boundingBox.inflate(RADIUS)
            for (actor in serverLevel.getEntitiesOfClass(PokemonEntity::class.java, area)) {
                val trainer = actor.pokemon.getOwnerPlayer() ?: continue
                val canReact = trainer.level() === serverLevel && trainer.isAlive && !trainer.isSpectator &&
                    actor.pokemon.entity === actor && !actor.isBattling && !actor.isBusy && !actor.isSleeping &&
                    actor.beamMode == 0 && actor.target == null && actor.navigation.isDone &&
                    !actor.brain.hasMemoryValue(MemoryModuleType.WALK_TARGET) &&
                    !hasOrder(actor) &&
                    trainer.distanceToSqr(bolt) <= RADIUS * RADIUS && actor.tickCount >= (nextReaction[actor] ?: 0)
                val isElectric = actor.pokemon.types.any { it.showdownId == "electric" }
                when (reaction(isElectric, actor.bbWidth.toDouble(), canReact)) {
                    ThunderReaction.NONE -> continue
                    ThunderReaction.STARTLE -> {
                        Turn.hold(actor, 40)
                        startle(serverLevel, trainer, actor)
                    }
                    ThunderReaction.ELECTRIC -> {
                        if (!Turn.take(actor, 40, Gesture.HAPPY)) continue
                        spark(serverLevel, trainer, actor, bolt)
                    }
                }
                nextReaction[actor] = actor.tickCount + COOLDOWN
            }
        }
    }

    fun coolingDown(actor: PokemonEntity) = actor.tickCount < (nextReaction[actor] ?: 0)

    private fun startle(level: ServerLevel, trainer: ServerPlayer, actor: PokemonEntity) {
        actor.lookControl.setLookAt(trainer, 35f, 25f)
        if (actor.distanceToSqr(trainer) > 9.0) actor.navigation.moveTo(trainer, 1.15)
        if (!actor.isSilent) Viewers.playGesture(actor, setOf("cry"), trainer)
        level.sendParticles(ParticleTypes.CLOUD,
            actor.x, actor.boundingBox.minY + 0.08, actor.z, 3, 0.12, 0.02, 0.12, 0.02)
    }

    private fun spark(level: ServerLevel, trainer: ServerPlayer, actor: PokemonEntity, bolt: LightningBolt) {
        actor.lookControl.setLookAt(bolt.x, bolt.y + 2.0, bolt.z, 35f, 25f)
        val top = actor.boundingBox.maxY - 0.08
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
            actor.x, top, actor.z, 8, 0.22, 0.14, 0.22, 0.04)
        if (!actor.isSilent) Viewers.playGesture(actor, setOf(Gesture.HAPPY), trainer)
    }
}
