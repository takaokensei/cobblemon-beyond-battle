package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import dev.companions.work.Trip
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.BlockPos
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.FluidTags
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal object HotFloorPolicy {
    fun canReact(hotNearby: Boolean, idle: Boolean, cooldownReady: Boolean, turnAvailable: Boolean) =
        hotNearby && idle && cooldownReady && turnAvailable

    fun enjoysHeat(types: Set<String>) = "fire" in types

    fun active(age: Int, duration: Int) = age in 0 until duration
}

/** A small, reversible reaction to magma or exposed lava. */
internal object HotFloorRest {
    private const val CHECK_TICKS = 20L
    private const val COOLDOWN_TICKS = 600L
    private val nextAt = WeakHashMap<Pokemon, Long>()
    private val reactions = mutableMapOf<PokemonEntity, Reaction>()

    private data class Reaction(
        val owner: ServerPlayer,
        val began: Int,
        val duration: Int,
        val enjoysHeat: Boolean,
        val presence: PartnerPresence?,
    )

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ -> if (entity is PokemonEntity) cancel(entity) }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            reactions.keys.toList().forEach(::finish)
            nextAt.clear()
        }
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for (owner in server.playerList.players) {
            if ((now + owner.id) % CHECK_TICKS != 0L) continue
            for (pokemon in Cobblemon.storage.getParty(owner)) pokemon.entity?.let { tryStart(owner, it) }
        }
        for ((actor, reaction) in reactions.toMap()) {
            val age = actor.tickCount - reaction.began
            if (!HotFloorPolicy.active(age, reaction.duration) || reaction.owner.level() !== actor.level() ||
                !PartnerOrder.ready(reaction.owner, actor) || nearestHeat(actor) == null) {
                finish(actor)
                continue
            }
            if (reaction.enjoysHeat) Trip.hold(actor)
        }
    }

    private fun tryStart(owner: ServerPlayer, actor: PokemonEntity): Boolean {
        if (actor in reactions || !PartnerOrder.ready(owner, actor) || PartnerMind.mood(actor) !in setOf(null, PartnerMood.CALM) ||
            PartnerMind.activity(actor) != null || AwayPartners.contains(actor.uuid)) return false
        val now = owner.level().gameTime
        val hazard = nearestHeat(actor) ?: return false
        if (!HotFloorPolicy.canReact(true, true, now >= (nextAt[actor.pokemon] ?: 0L), Turn.free(actor))) return false
        val duration = 32 + actor.random.nextInt(17)
        val enjoysHeat = HotFloorPolicy.enjoysHeat(actor.pokemon.types.map { it.showdownId }.toSet())
        if (enjoysHeat) {
            if (!Turn.take(actor, duration, "stretch")) return false
        } else Turn.hold(actor, duration)
        PartnerMind.yieldToOrder(actor) // This voluntary gesture owns one short turn and wakes any existing pose.
        val presence = if (enjoysHeat) PartnerPresence(owner, actor) else null
        if (enjoysHeat) {
            Trip.hold(actor)
            presence?.idleReaction(Pastime.NAP)
        } else {
            val goal = stepAway(actor, hazard)
            if (goal == null || !actor.navigation.moveTo(goal.x, goal.y, goal.z, 0.55)) {
                Turn.done(actor)
                return false
            }
            if (actor.onGround()) actor.jumpControl.jump()
        }
        reactions[actor] = Reaction(owner, actor.tickCount, duration, enjoysHeat, presence)
        nextAt[actor.pokemon] = now + COOLDOWN_TICKS
        return true
    }

    fun notice(owner: ServerPlayer, actor: PokemonEntity) = tryStart(owner, actor)

    private fun nearestHeat(actor: PokemonEntity): BlockPos? {
        val level = actor.level()
        val origin = actor.blockPosition()
        var closest: BlockPos? = null
        var distance = 9.0
        for (pos in BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 1, 2))) {
            if (!level.hasChunkAt(pos) || !isHot(level, pos)) continue
            val next = actor.distanceToSqr(Vec3.atCenterOf(pos))
            if (next < distance) {
                distance = next
                closest = pos.immutable()
            }
        }
        return closest
    }

    private fun isHot(level: Level, pos: BlockPos) =
        level.getBlockState(pos).`is`(Blocks.MAGMA_BLOCK) || level.getFluidState(pos).`is`(FluidTags.LAVA)

    private fun stepAway(actor: PokemonEntity, hazard: BlockPos): Vec3? {
        val level = actor.level()
        val away = actor.position().subtract(Vec3.atCenterOf(hazard)).let { Vec3(it.x, 0.0, it.z) }
        val direction = if (away.lengthSqr() > 1e-5) away.normalize()
            else actor.lookAngle.scale(-1.0).let { Vec3(it.x, 0.0, it.z).normalize() }
        val steps = listOf(BlockPos(0, 0, -1), BlockPos(1, 0, 0), BlockPos(0, 0, 1), BlockPos(-1, 0, 0),
            BlockPos(1, 0, -1), BlockPos(1, 0, 1), BlockPos(-1, 0, 1), BlockPos(-1, 0, -1))
            .sortedByDescending { it.x * direction.x + it.z * direction.z }
        for (step in steps) {
            val feet = actor.blockPosition().offset(step.x, 0, step.z)
            val floor = feet.below()
            if (!level.hasChunkAt(feet) || isHot(level, feet) || isHot(level, floor) ||
                !level.getBlockState(feet).isAir || level.getBlockState(floor).getCollisionShape(level, floor).isEmpty) continue
            return Vec3(feet.x + 0.5, feet.y.toDouble(), feet.z + 0.5)
        }
        return null
    }

    fun isReacting(actor: PokemonEntity) = actor in reactions

    fun cancel(actor: PokemonEntity) { finish(actor) }

    private fun finish(actor: PokemonEntity) {
        val reaction = reactions.remove(actor) ?: return
        reaction.presence?.release()
        Turn.done(actor)
        if (!reaction.enjoysHeat && !actor.isRemoved) actor.navigation.stop()
    }
}
