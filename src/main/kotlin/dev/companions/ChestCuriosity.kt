package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.core.BlockPos
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.inventory.CraftingMenu
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.CraftingTableBlock
import net.minecraft.world.phys.Vec3
import java.util.UUID

internal object ChestCuriosityPolicy {
    fun mayApproach(partnerReady: Boolean, calmAndIdle: Boolean, turnFree: Boolean) =
        partnerReady && calmAndIdle && turnFree

    fun closeEnough(distanceSqr: Double) = distanceSqr <= 4.0
}

/** Lets a nearby, idle partner approach and peer into the container its trainer opened. */
internal object ChestCuriosity {
    // A partner that has just arrived has no mood yet.
    private val RELAXED = setOf(null, PartnerMood.CALM)
    private const val APPROACH_TICKS = 100
    private const val TURN_TICKS = 120
    private val menus = mutableMapOf<UUID, AbstractContainerMenu>()
    private val nextLook = mutableMapOf<UUID, Int>()
    private val reactions = mutableMapOf<PokemonEntity, Reaction>()

    private data class Reaction(
        val trainer: ServerPlayer,
        val menu: AbstractContainerMenu,
        val target: BlockPos,
        val began: Int,
        var peeked: Boolean = false,
    )

    fun tick(server: MinecraftServer, isBusy: (UUID) -> Boolean) {
        for (trainer in server.playerList.players) {
            val menu = trainer.containerMenu
            val interesting = menu is ChestMenu || menu is CraftingMenu
            val previous = menus.put(trainer.uuid, menu)
            if (!interesting || menu === previous || trainer.tickCount < (nextLook[trainer.uuid] ?: 0) || isBusy(trainer.uuid)) continue
            val target = nearbyContainer(trainer, menu is ChestMenu) ?: continue
            val partner = Cobblemon.storage.getParty(trainer)
                .mapNotNull { it.entity }
                .filter {
                    it.distanceToSqr(trainer) <= 36.0 && PartnerOrder.ready(trainer, it) &&
                        PartnerMind.activity(it) == null && PartnerMind.mood(it) in RELAXED &&
                        it !in reactions
                }
                .minByOrNull { it.distanceToSqr(trainer) } ?: continue
            notice(trainer, partner, target)
        }

        for ((actor, reaction) in reactions.toMap()) {
            val stillOpen = reaction.trainer.containerMenu === reaction.menu
            val usable = stillOpen && !isBusy(reaction.trainer.uuid) &&
                PartnerOrder.ready(reaction.trainer, actor) && actor.level() === reaction.trainer.level() &&
                actor.tickCount - reaction.began < APPROACH_TICKS
            if (!usable) {
                finish(actor)
                continue
            }

            val focus = Vec3.atCenterOf(reaction.target).add(0.0, 0.35, 0.0)
            actor.lookControl.setLookAt(focus.x, focus.y, focus.z, 20f, 15f)
            if (ChestCuriosityPolicy.closeEnough(actor.distanceToSqr(focus))) {
                actor.navigation.stop()
                if (!reaction.peeked) {
                    reaction.peeked = true
                    if (!actor.isSilent) {
                        Viewers.playGesture(actor, setOf(Gesture.CURIOUS), reaction.trainer)
                        actor.cry()
                    }
                }
            } else if (actor.navigation.isDone) {
                finish(actor)
            }
        }

        val connected = server.playerList.players.mapTo(mutableSetOf()) { it.uuid }
        menus.keys.retainAll(connected)
        nextLook.keys.retainAll(connected)
    }

    fun notice(trainer: ServerPlayer, actor: PokemonEntity, target: BlockPos): Boolean {
        val calmAndIdle = PartnerMind.activity(actor) == null && PartnerMind.mood(actor) in RELAXED
        if (actor in reactions || !ChestCuriosityPolicy.mayApproach(
                PartnerOrder.ready(trainer, actor), calmAndIdle, Turn.free(actor)) ||
            !Turn.answer(actor, TURN_TICKS)) return false
        PartnerMind.yieldToOrder(actor)
        val goal = approachGoal(actor, target)
        if (goal == null) {
            Turn.done(actor)
            return false
        }
        val path = actor.navigation.createPath(goal, 0)
        if (path == null || !path.canReach() || !actor.navigation.moveTo(path, 0.85)) {
            Turn.done(actor)
            return false
        }
        nextLook[trainer.uuid] = trainer.tickCount + 100
        reactions[actor] = Reaction(trainer, trainer.containerMenu, target.immutable(), actor.tickCount)
        return true
    }

    private fun nearbyContainer(trainer: ServerPlayer, chest: Boolean): BlockPos? {
        val level = trainer.serverLevel()
        val center = trainer.blockPosition()
        var best: BlockPos? = null
        var distance = 36.0
        for (pos in BlockPos.betweenClosed(center.offset(-5, -2, -5), center.offset(5, 2, 5))) {
            val block = level.getBlockState(pos).block
            if (if (chest) block !is ChestBlock else block !is CraftingTableBlock) continue
            val next = trainer.distanceToSqr(Vec3.atCenterOf(pos))
            if (next < distance) {
                distance = next
                best = pos.immutable()
            }
        }
        return best
    }

    private fun approachGoal(actor: PokemonEntity, target: BlockPos): BlockPos? {
        val level = actor.level()
        val options = listOf(
            BlockPos(0, 0, -1), BlockPos(1, 0, 0), BlockPos(0, 0, 1), BlockPos(-1, 0, 0),
            BlockPos(1, 0, -1), BlockPos(1, 0, 1), BlockPos(-1, 0, 1), BlockPos(-1, 0, -1),
        ).map { target.offset(it.x, 0, it.z) }
            .filter { feet ->
                val floor = feet.below()
                level.hasChunkAt(feet) && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty &&
                    level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty &&
                    !level.getBlockState(floor).getCollisionShape(level, floor).isEmpty
            }
            .sortedBy { actor.distanceToSqr(Vec3.atCenterOf(it)) }
        return options.firstOrNull { feet -> actor.navigation.createPath(feet, 0)?.canReach() == true }
    }

    fun isReacting(actor: PokemonEntity) = actor in reactions
    fun isPeeking(actor: PokemonEntity) = reactions[actor]?.peeked == true

    internal fun cancel(actor: PokemonEntity) { finish(actor) }

    private fun finish(actor: PokemonEntity) {
        if (reactions.remove(actor) == null) return
        Turn.done(actor)
        if (!actor.isRemoved) actor.navigation.stop()
    }
}
