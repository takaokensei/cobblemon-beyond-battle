package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.block.Blocks
import java.util.WeakHashMap

/** Occasional, visual-only reactions to cold weather. */
object WinterGestures {
    enum class Action { ROLL_IN_SNOW, SHIVER }

    private val nextReaction = WeakHashMap<PokemonEntity, Int>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server -> tick(server) }
        ServerLifecycleEvents.SERVER_STOPPED.register { nextReaction.clear() }
    }

    internal fun action(isCold: Boolean, freshSnow: Boolean, isIce: Boolean): Action? = when {
        isIce && freshSnow -> Action.ROLL_IN_SNOW
        isCold -> Action.SHIVER
        else -> null
    }

    private fun tick(server: MinecraftServer) {
        if (server.overworld().gameTime % 10L != 0L) return
        for (trainer in server.playerList.players) {
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                react(trainer, actor)
            }
        }
    }

    private fun react(trainer: ServerPlayer, actor: PokemonEntity) {
        if (actor.ownerUUID != trainer.uuid || actor.level() !== trainer.level() ||
            actor.distanceToSqr(trainer) > 144.0 || !PartnerOrder.ready(trainer, actor) ||
            AwayPartners.contains(actor.uuid) || !actor.navigation.isDone ||
            !actor.serverLevel().isPositionEntityTicking(actor.blockPosition()) ||
            PartnerMind.mood(actor)?.let { it != PartnerMood.CALM } == true || PartnerMind.activity(actor) != null
        ) return

        val now = actor.tickCount
        if (now < (nextReaction[actor] ?: 0)) return
        val level = actor.serverLevel()
        val floor = actor.blockPosition().below()
        val freshSnow = level.getBlockState(floor).`is`(Blocks.SNOW) ||
            level.getBlockState(floor).`is`(Blocks.SNOW_BLOCK) ||
            level.getBlockState(floor).`is`(Blocks.POWDER_SNOW)
        val cold = freshSnow || level.getBiome(actor.blockPosition()).value().baseTemperature <= 0.15f
        val isIce = actor.pokemon.types.any { it.showdownId == "ice" }
        val action = action(cold, freshSnow, isIce) ?: return
        if (action == Action.ROLL_IN_SNOW && !actor.onGround()) return
        if (!Turn.take(actor, 40, if (action == Action.ROLL_IN_SNOW) Gesture.HAPPY else "recoil")) return
        // Now and then. Every few seconds, it would look ill.
        nextReaction[actor] = now + 400 + actor.random.nextInt(400)

        val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(trainer) }
        val clip = if (action == Action.ROLL_IN_SNOW) linkedSetOf(Gesture.HAPPY, "cry") else linkedSetOf("recoil", "cry")
        PlayPosableAnimationPacket(actor.id, clip, emptyList()).sendToPlayers(viewers)
        if (action == Action.ROLL_IN_SNOW) {
            actor.jumpControl.jump()
            level.sendParticles(ParticleTypes.SNOWFLAKE, actor.x, actor.y + 0.15, actor.z,
                10, 0.32, 0.08, 0.32, 0.02)
        } else {
            level.sendParticles(ParticleTypes.CLOUD, actor.x, actor.eyeY - 0.12, actor.z,
                2, 0.035, 0.025, 0.035, 0.005)
        }
    }
}
