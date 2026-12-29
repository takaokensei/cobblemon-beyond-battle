package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal enum class EdgeReaction { STEP_BACK, OPEN_WINGS }

internal object EdgeAwarenessPolicy {
    const val MIN_DROP = 4

    fun choose(dropBlocks: Int, flyer: Boolean, free: Boolean): EdgeReaction? = when {
        !free || dropBlocks < MIN_DROP -> null
        flyer -> EdgeReaction.OPEN_WINGS
        else -> EdgeReaction.STEP_BACK
    }
}

/** A calm nearby partner notices a ledge, glances down, and gives it room. */
internal object EdgeAwareness {
    private const val SCAN_TICKS = 10L
    private const val NEARBY_RANGE_SQUARED = 100.0
    private const val REACTION_TICKS = 50
    private const val MAX_DROP_SCAN = 16
    private val nextReaction = WeakHashMap<PokemonEntity, Long>()
    private val reactingUntil = WeakHashMap<PokemonEntity, Int>()

    private data class Ledge(val direction: Direction, val drop: Int, val block: BlockPos)

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) {
                nextReaction.remove(entity)
                reactingUntil.remove(entity)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            nextReaction.clear()
            reactingUntil.clear()
        }
    }

    fun isReacting(actor: PokemonEntity) = actor.tickCount < (reactingUntil[actor] ?: 0)

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for (owner in server.playerList.players) {
            if ((now + owner.id) % SCAN_TICKS != 0L) continue
            for (pokemon in Cobblemon.storage.getParty(owner)) {
                val actor = pokemon.entity ?: continue
                if (!eligible(owner, actor) || now < (nextReaction[actor] ?: 0L)) continue
                val ledge = nearestLedge(actor.serverLevel(), actor) ?: continue
                val flyer = actor.pokemon.types.any { it.showdownId == "flying" }
                val response = EdgeAwarenessPolicy.choose(ledge.drop, flyer, Turn.free(actor)) ?: continue
                if (!Turn.answer(actor, REACTION_TICKS)) continue

                PartnerMind.yieldToOrder(actor)
                reactingUntil[actor] = actor.tickCount + REACTION_TICKS
                nextReaction[actor] = now + 400L + Math.floorMod(actor.id * 37, 501).toLong()
                val look = Vec3.atCenterOf(ledge.block).add(0.0, -1.15, 0.0)
                actor.lookControl.setLookAt(look.x, look.y, look.z, 30f, 25f)
                if (response == EdgeReaction.STEP_BACK) {
                    actor.setDeltaMovement(actor.deltaMovement.add(
                        -ledge.direction.stepX * 0.14,
                        0.035,
                        -ledge.direction.stepZ * 0.14,
                    ))
                    actor.hasImpulse = true
                }

                val clips = linkedSetOf(Gesture.CURIOUS)
                if (response == EdgeReaction.OPEN_WINGS) clips += Gesture.EDGE_WINGS
                val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(owner) }
                PlayPosableAnimationPacket(actor.id, clips, emptyList()).sendToPlayers(viewers)
            }
        }
    }

    private fun eligible(owner: ServerPlayer, actor: PokemonEntity): Boolean =
        actor.level() === owner.level() && actor.onGround() && actor.navigation.isDone &&
            actor.distanceToSqr(owner) <= NEARBY_RANGE_SQUARED && PartnerOrder.ready(owner, actor) &&
            !AwayPartners.contains(actor.uuid) && !Turn.ordered(actor) &&
            PartnerMind.activity(actor) == null &&
            PartnerMind.mood(actor)?.let { it != PartnerMood.CALM } != true &&
            actor.serverLevel().isPositionEntityTicking(actor.blockPosition())

    private fun nearestLedge(level: ServerLevel, actor: PokemonEntity): Ledge? {
        val feet = actor.blockPosition()
        var best: Ledge? = null
        for (direction in Direction.Plane.HORIZONTAL) {
            val edge = feet.relative(direction)
            val headroom = edge.above()
            if (!level.getBlockState(edge).getCollisionShape(level, edge).isEmpty ||
                !level.getBlockState(headroom).getCollisionShape(level, headroom).isEmpty
            ) continue
            val floor = edge.below()
            val drop = dropDepth(level, floor)
            if (drop < EdgeAwarenessPolicy.MIN_DROP || (best != null && drop <= best.drop)) continue
            best = Ledge(direction, drop, edge)
        }
        return best
    }

    private fun dropDepth(level: ServerLevel, floor: BlockPos): Int {
        for (depth in 0..MAX_DROP_SCAN) {
            val at = floor.below(depth)
            if (at.y < level.minBuildHeight) return MAX_DROP_SCAN + 1
            if (!level.getFluidState(at).isEmpty) return 0
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty) return depth
        }
        return MAX_DROP_SCAN + 1
    }
}
