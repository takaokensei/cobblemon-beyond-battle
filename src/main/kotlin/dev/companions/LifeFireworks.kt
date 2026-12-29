package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.projectile.FireworkRocketEntity
import java.util.WeakHashMap

internal enum class FireworkReaction { NONE, WATCH, CHEER, DUCK }

/** Let a nearby owned partner notice a firework without interrupting an order or another gesture. */
internal object LifeFireworks {
    private const val RADIUS = 14.0
    private const val COOLDOWN = 600
    private val nextReaction = WeakHashMap<PokemonEntity, Int>()
    private var calmIdle: (PokemonEntity) -> Boolean = { false }

    fun reaction(nature: String, canReact: Boolean): FireworkReaction = when {
        !canReact -> FireworkReaction.NONE
        nature.equals("brave", ignoreCase = true) -> FireworkReaction.CHEER
        nature.equals("timid", ignoreCase = true) -> FireworkReaction.DUCK
        else -> FireworkReaction.WATCH
    }

    fun register(isCalmIdle: (PokemonEntity) -> Boolean) {
        calmIdle = isCalmIdle
        ServerEntityEvents.ENTITY_LOAD.register { entity, level ->
            val rocket = entity as? FireworkRocketEntity ?: return@register
            val serverLevel = level as? ServerLevel ?: return@register
            for (actor in serverLevel.getEntitiesOfClass(PokemonEntity::class.java, rocket.boundingBox.inflate(RADIUS))) {
                val trainer = actor.pokemon.getOwnerPlayer() ?: continue
                val canReact = trainer.level() === serverLevel && trainer.isAlive && !trainer.isSpectator &&
                    actor.pokemon.entity === actor && !actor.isBattling && !actor.isBusy && !actor.isSleeping &&
                    actor.beamMode == 0 && actor.target == null && actor.navigation.isDone &&
                    !actor.brain.hasMemoryValue(MemoryModuleType.WALK_TARGET) && calmIdle(actor) &&
                    actor.tickCount >= (nextReaction[actor] ?: 0)
                when (reaction(actor.pokemon.nature.name.path, canReact)) {
                    FireworkReaction.NONE -> continue
                    FireworkReaction.WATCH -> {
                        if (!Turn.take(actor, 30, "watch_firework")) continue
                        watch(actor, rocket)
                    }
                    FireworkReaction.CHEER -> {
                        if (!Turn.take(actor, 30, Gesture.HAPPY)) continue
                        cheer(serverLevel, trainer, actor, rocket)
                    }
                    FireworkReaction.DUCK -> {
                        Turn.hold(actor, 30)
                        duck(trainer, actor, rocket)
                    }
                }
                nextReaction[actor] = actor.tickCount + COOLDOWN
            }
        }
    }

    fun coolingDown(actor: PokemonEntity) = actor.tickCount < (nextReaction[actor] ?: 0)

    private fun watch(actor: PokemonEntity, rocket: FireworkRocketEntity) {
        actor.lookControl.setLookAt(rocket, 35f, 25f)
    }

    private fun cheer(level: ServerLevel, trainer: ServerPlayer, actor: PokemonEntity, rocket: FireworkRocketEntity) {
        actor.lookControl.setLookAt(rocket, 35f, 25f)
        if (actor.onGround()) actor.jumpControl.jump()
        if (!actor.isSilent) Viewers.playGesture(actor, setOf(Gesture.HAPPY, "cry"), trainer)
        level.sendParticles(ParticleTypes.NOTE,
            actor.x, actor.boundingBox.maxY, actor.z, 0, 0.45, 0.0, 0.0, 1.0)
    }

    private fun duck(trainer: ServerPlayer, actor: PokemonEntity, rocket: FireworkRocketEntity) {
        actor.lookControl.setLookAt(rocket, 35f, 25f)
        if (!actor.isSilent) Viewers.playGesture(actor, setOf("sad", "cry"), trainer)
        trainer.serverLevel().sendParticles(ParticleTypes.CLOUD,
            actor.x, actor.boundingBox.minY + 0.08, actor.z, 2, 0.1, 0.02, 0.1, 0.01)
    }
}
