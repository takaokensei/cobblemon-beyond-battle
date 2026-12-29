package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.AwayPartners
import dev.companions.PartnerMind
import dev.companions.PartnerMood
import dev.companions.PartnerOrder
import dev.companions.Turn
import dev.companions.serverLevel
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.tags.BlockTags
import net.minecraft.world.level.block.state.BlockState
import java.util.WeakHashMap

internal object PartnerLeavesPolicy {
    fun canStart(touchingLeaves: Boolean, moving: Boolean, ready: Boolean, free: Boolean, now: Long, nextAt: Long) =
        touchingLeaves && moving && ready && free && now >= nextAt

    fun nextAt(now: Long, variation: Int) = now + 600 + variation.coerceIn(0, 400)
}

/** A walking partner shakes a few leaf flecks loose, spaced out like they fell from its coat. */
internal object PartnerLeaves {
    private const val CHECK_TICKS = 5L
    private const val DROP_COUNT = 3
    private const val DROP_GAP = 8L
    private val nextAt = WeakHashMap<PokemonEntity, Long>()
    private val pending = WeakHashMap<PokemonEntity, FallingLeaves>()

    private class FallingLeaves(val leaf: BlockState, var nextDrop: Long, var remaining: Int)

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) {
                nextAt.remove(entity)
                pending.remove(entity)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            nextAt.clear()
            pending.clear()
        }
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for ((actor, leaves) in pending.toMap()) {
            if (!actor.isAlive || actor.isRemoved) {
                pending.remove(actor)
                continue
            }
            if (now < leaves.nextDrop) continue
            val side = if (actor.id and 1 == 0) 1.0 else -1.0
            actor.serverLevel().sendParticles(
                BlockParticleOption(ParticleTypes.BLOCK, leaves.leaf),
                actor.x + side * (0.12 + (DROP_COUNT - leaves.remaining) * 0.06),
                actor.boundingBox.maxY - 0.12,
                actor.z - side * 0.08,
                1, 0.035, 0.025, 0.035, 0.015,
            )
            leaves.remaining--
            if (leaves.remaining <= 0) pending.remove(actor)
            else leaves.nextDrop = now + DROP_GAP
        }

        for (trainer in server.playerList.players) {
            if ((now + trainer.id) % CHECK_TICKS != 0L) continue
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                if (actor.level() !== trainer.level() || !actor.isAlive || actor.isRemoved || actor in pending) continue
                val movement = actor.deltaMovement
                val moving = movement.x * movement.x + movement.z * movement.z > 0.0016
                val leaf = touchingLeaf(actor) ?: continue
                val mood = PartnerMind.mood(actor)
                val free = !Turn.ordered(actor) && !AwayPartners.contains(actor.uuid) &&
                    PartnerMind.activity(actor) == null && (mood == null || mood == PartnerMood.CALM)
                if (!PartnerLeavesPolicy.canStart(
                        touchingLeaves = true,
                        moving = moving,
                        ready = PartnerOrder.ready(trainer, actor),
                        free = free,
                        now = now,
                        nextAt = nextAt[actor] ?: 0L,
                    )
                ) continue

                nextAt[actor] = PartnerLeavesPolicy.nextAt(now, actor.random.nextInt(401))
                pending[actor] = FallingLeaves(leaf, now + 1, DROP_COUNT)
            }
        }
    }

    private fun touchingLeaf(actor: PokemonEntity): BlockState? {
        val box = actor.boundingBox.inflate(0.10, 0.04, 0.10)
        val level = actor.serverLevel()
        return BlockPos.betweenClosed(
            BlockPos.containing(box.minX, box.minY, box.minZ),
            BlockPos.containing(box.maxX, box.maxY, box.maxZ),
        ).firstOrNull { level.getBlockState(it).`is`(BlockTags.LEAVES) }?.let(level::getBlockState)
    }

    fun coolingDown(actor: PokemonEntity) = (nextAt[actor] ?: 0L) > actor.level().gameTime
    fun hasPendingDrops(actor: PokemonEntity) = actor in pending
}
