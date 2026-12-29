package dev.companions.life

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.Gesture
import dev.companions.PartnerOrder
import dev.companions.Turn
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.BellBlock
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal object BellPolicy {
    fun shouldReact(ready: Boolean, closeToSound: Boolean, offCooldown: Boolean, freeTurn: Boolean) =
        ready && closeToSound && offCooldown && freeTurn
}

/** Nearby partners turn toward a bell or goat horn and give the sound a curious little look. */
internal object BellManners {
    private const val RANGE = 12.0
    private const val TURN_TICKS = 32
    private const val MIN_COOLDOWN = 400L
    private const val COOLDOWN_SPREAD = 500
    private val nextReaction = WeakHashMap<PokemonEntity, Long>()

    fun register() {
        UseBlockCallback.EVENT.register { player, level, hand, hit ->
            if (hand == InteractionHand.MAIN_HAND && level is ServerLevel &&
                level.getBlockState(hit.blockPos).block is BellBlock
            ) react(level, Vec3.atCenterOf(hit.blockPos))
            InteractionResult.PASS
        }
        UseItemCallback.EVENT.register { player, level, hand ->
            if (hand == InteractionHand.MAIN_HAND && level is ServerLevel && player is ServerPlayer &&
                player.getItemInHand(hand).`is`(Items.GOAT_HORN)
            ) react(level, player.eyePosition)
            InteractionResultHolder.pass(player.getItemInHand(hand))
        }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) nextReaction.remove(entity)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register { nextReaction.clear() }
    }

    /** Shared by the two vanilla interaction hooks and the GameTest. */
    fun react(level: ServerLevel, sound: Vec3) {
        val now = level.gameTime
        val area = AABB.ofSize(sound, RANGE * 2, RANGE * 2, RANGE * 2)
        for (actor in level.getEntitiesOfClass(PokemonEntity::class.java, area)) {
            val trainer = actor.pokemon.getOwnerPlayer() ?: continue
            val close = actor.distanceToSqr(sound) <= RANGE * RANGE
            val eligible = PartnerOrder.ready(trainer, actor) && trainer.level() === level &&
                actor.navigation.isDone && !actor.brain.hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET)
            val offCooldown = now >= (nextReaction[actor] ?: 0L)
            if (!BellPolicy.shouldReact(eligible, close, offCooldown, Turn.free(actor)) ||
                !Turn.take(actor, TURN_TICKS, "bell")
            ) continue

            nextReaction[actor] = now + MIN_COOLDOWN + actor.random.nextInt(COOLDOWN_SPREAD + 1)
            actor.lookControl.setLookAt(sound.x, sound.y, sound.z, 35f, 25f)
            if (!actor.isSilent) {
                val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(trainer) }
                PlayPosableAnimationPacket(actor.id, setOf(Gesture.CURIOUS), emptyList()).sendToPlayers(viewers)
            }
        }
    }

    fun coolingDown(actor: PokemonEntity) = actor.level().gameTime < (nextReaction[actor] ?: 0L)
}
