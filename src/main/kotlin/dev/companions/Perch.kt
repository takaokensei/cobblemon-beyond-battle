package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.work.Trip
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.tags.BlockTags
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.Level
import net.minecraft.world.level.pathfinder.Path
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

/** Short perches on nearby fences or foliage for small flying partners. */
internal object Perch {
    data class Spot(val block: BlockPos, val position: Vec3)
    private class Pause(val owner: ServerPlayer, var anchor: Vec3) {
        var stillTicks = 0
        var spot: Spot? = null
        var ownerAtStart = Vec3.ZERO
        var age = 0
        var searchAt = 0
        var arrived = false
        var walk: WalkTarget? = null
        var path: Path? = null
    }

    private val pauses = WeakHashMap<PokemonEntity, Pause>()

    fun isSmallFlyer(canFly: Boolean, width: Float) = canFly && width in 0.1f..0.8f
    fun isPerching(actor: PokemonEntity) = pauses[actor]?.arrived == true

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            for (owner in server.playerList.players) {
                for (pokemon in Cobblemon.storage.getParty(owner)) pokemon.entity?.let { tick(owner, it) }
            }
        }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ -> if (entity is PokemonEntity) release(entity) }
        ServerLifecycleEvents.SERVER_STOPPED.register { pauses.keys.toList().forEach(::release) }
    }

    private fun tick(owner: ServerPlayer, actor: PokemonEntity) {
        if (!PartnerOrder.ready(owner, actor) || Turn.ordered(actor) || AwayPartners.contains(actor.uuid) ||
            actor.distanceToSqr(owner) > 49 || !isSmallFlyer(actor.canFly(), actor.bbWidth)) {
            release(actor)
            return
        }
        val pause = pauses.getOrPut(actor) { Pause(owner, owner.position()) }
        if (pause.owner !== owner) {
            release(actor)
            return
        }
        val moved = owner.position().distanceToSqr(pause.anchor) > 0.04
        if (pause.spot != null && (moved || owner.position().distanceToSqr(pause.ownerAtStart) > 0.25)) {
            release(actor)
            return
        }
        if (moved) {
            pause.anchor = owner.position()
            pause.stillTicks = 0
        } else pause.stillTicks++

        if (pause.spot == null) {
            if (PartnerMind.activity(actor) != null || pause.stillTicks < 40 || actor.tickCount < pause.searchAt) return
            pause.searchAt = actor.tickCount + 40
            if (!Turn.free(actor)) return
            val spot = find(owner.level(), actor) ?: return
            if (!Turn.answer(actor, 120)) return
            pause.spot = spot
            pause.ownerAtStart = owner.position()
            pause.age = 0
            PartnerMind.yieldToOrder(actor)
        } else {
            // Keep voluntary idles from taking the same partner while it is perched.
            PartnerMind.yieldToOrder(actor)
        }

        val spot = pause.spot ?: return
        if (pause.age++ > (if (pause.arrived) 600 else 120) || !isPerch(owner.level(), spot.block)) {
            release(actor)
            return
        }
        if (!pause.arrived && actor.distanceToSqr(spot.position) < 0.45) {
            pause.arrived = true
            actor.setPos(spot.position) // The last hand of height. The feet close around the rail.
            actor.setDeltaMovement(0.0, 0.0, 0.0)
            pause.walk?.let { if (actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, it)) actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET) }
            pause.walk = null
            if (pause.path != null && actor.navigation.path === pause.path) actor.navigation.stop()
            if (Turn.accent(actor, Gesture.HAPPY))
                Viewers.playGesture(actor, linkedSetOf(Gesture.HAPPY, "cry"), owner)
        }
        if (pause.arrived) {
            actor.navigation.stop()
            actor.lookControl.setLookAt(owner.eyePosition.x, owner.eyePosition.y, owner.eyePosition.z)
            Trip.hold(actor)
        } else if (actor.tickCount % 10 == 0 && (actor.onGround() || actor.canFly())) {
            val gap = spot.position.subtract(actor.position())
            if (gap.x * gap.x + gap.z * gap.z < 4.0 && gap.y > 0.5) {
                // No path leads onto a fence. A bird hops up with its wings.
                actor.setDeltaMovement(gap.x * 0.13, 0.3 + gap.y * 0.2, gap.z * 0.13)
                actor.hasImpulse = true
                return
            }
            val step = WalkTarget(spot.position, 0.65f, 0)
            pause.walk = step
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, step, 20L)
            if (actor.navigation.moveTo(spot.position.x, spot.position.y, spot.position.z, 0.65)) pause.path = actor.navigation.path
        }
    }

    fun find(level: Level, actor: PokemonEntity): Spot? {
        if (!isSmallFlyer(actor.canFly(), actor.bbWidth)) return null
        val origin = actor.blockPosition()
        return BlockPos.betweenClosed(origin.offset(-4, -2, -4), origin.offset(4, 2, 4))
            .asSequence()
            .filter(level::hasChunkAt)
            .mapNotNull { pos ->
                val state = level.getBlockState(pos)
                if (!state.`is`(BlockTags.FENCES) && !state.`is`(BlockTags.LEAVES)) return@mapNotNull null
                val top = state.getCollisionShape(level, pos).max(Direction.Axis.Y)
                val point = Vec3(pos.x + 0.5, pos.y + top, pos.z + 0.5)
                val movedBox = actor.boundingBox.move(point.subtract(actor.position()))
                if (!level.noCollision(actor, movedBox) || actor.distanceToSqr(point) > 25.0) return@mapNotNull null
                Spot(pos.immutable(), point)
            }
            .minByOrNull { actor.distanceToSqr(it.position) }
    }

    private fun isPerch(level: Level, block: BlockPos): Boolean {
        val state = level.getBlockState(block)
        return state.`is`(BlockTags.FENCES) || state.`is`(BlockTags.LEAVES)
    }

    private fun release(actor: PokemonEntity) {
        val pause = pauses.remove(actor) ?: return
        pause.walk?.let { if (actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, it)) actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET) }
        if (pause.path != null && actor.navigation.path === pause.path) actor.navigation.stop()
    }
}
