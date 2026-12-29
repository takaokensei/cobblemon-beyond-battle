package dev.companions.life

import dev.companions.serverLevel
import dev.companions.Turn
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.PartnerMind
import dev.companions.PartnerMood
import dev.companions.PartnerOrder
import dev.companions.PartnerPresence
import dev.companions.Pastime
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.behavior.BlockPosTracker
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal enum class HeatCue { PANT, STRETCH }

internal object HeatRestPolicy {
    const val HOT_TEMPERATURE = 1.4f
    const val MIN_COOLDOWN = 600
    const val COOLDOWN_VARIANCE = 600
    const val MIN_DURATION = 40
    const val DURATION_VARIANCE = 20

    fun isHot(ultraWarm: Boolean, temperature: Float) = ultraWarm || temperature >= HOT_TEMPERATURE
    fun stretches(typeIds: Collection<String>) = typeIds.any { it == "fire" || it == "ground" }
    fun cooldown(variation: Int) = MIN_COOLDOWN + variation.coerceIn(0, COOLDOWN_VARIANCE - 1)
    fun duration(variation: Int) = MIN_DURATION + variation.coerceIn(0, DURATION_VARIANCE - 1)
}

/** Brief hot-weather reactions. They never move the partner or keep control from an order. */
internal object HeatRest {
    private data class Rest(
        val owner: ServerPlayer,
        val actor: PokemonEntity,
        val presence: PartnerPresence?,
        val look: BlockPosTracker?,
        val until: Long,
        val repeatPantAt: Long?,
    )

    private val nextAt = WeakHashMap<PokemonEntity, Long>()
    private val resting = WeakHashMap<PokemonEntity, Rest>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server -> tick(server.overworld().gameTime, server.playerList.players) }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) {
                resting.remove(entity)?.let { release(it) }
                nextAt.remove(entity)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            resting.values.toList().forEach { release(it) }
            resting.clear()
            nextAt.clear()
        }
    }

    private fun tick(now: Long, players: List<ServerPlayer>) {
        tickResting(now)
        for (owner in players) {
            if ((now + owner.id) % 10L != 0L) continue
            for (pokemon in Cobblemon.storage.getParty(owner)) {
                val actor = pokemon.entity ?: continue
                val level = actor.level() as? ServerLevel ?: continue
                val biome = level.getBiome(actor.blockPosition()).value()
                val hot = HeatRestPolicy.isHot(level.dimensionType().ultraWarm(), biome.baseTemperature)
                pulse(owner, actor, level.gameTime, hot)
            }
        }
    }

    /** Returns the cue started, or null when the partner is cool, busy or on cooldown. */
    fun pulse(owner: ServerPlayer, actor: PokemonEntity, now: Long, hot: Boolean): HeatCue? {
        if (!hot) {
            nextAt.remove(actor)
            return null
        }
        if (actor in resting) return null

        val due = nextAt.getOrPut(actor) { now + 80L + Math.floorMod(actor.id * 31, 220).toLong() }
        if (now < due) return null
        val cue = activate(owner, actor, now) ?: run {
            nextAt[actor] = now + 40L
            return null
        }
        nextAt[actor] = now + HeatRestPolicy.cooldown(actor.serverLevel().random.nextInt(HeatRestPolicy.COOLDOWN_VARIANCE))
        return cue
    }

    /** Starts one short pose cue; orders can replace it on the very next tick. */
    fun activate(owner: ServerPlayer, actor: PokemonEntity, now: Long): HeatCue? {
        if (actor in resting || !canRest(owner, actor)) return null
        val stretches = HeatRestPolicy.stretches(actor.pokemon.types.map { it.showdownId })
        if (!Turn.take(actor, 60, if (stretches) "stretch" else "pant", now)) return null
        val cue = if (stretches) {
            val presence = PartnerPresence(owner, actor)
            presence.idleReaction(Pastime.NAP)
            val spot = findShade(actor.serverLevel(), actor)
            val look = spot?.let { BlockPosTracker(Vec3.atCenterOf(it)) }
            if (spot != null && look != null) {
                val point = Vec3.atCenterOf(spot)
                actor.brain.setMemoryWithExpiry(MemoryModuleType.LOOK_TARGET, look, 62L)
                actor.lookControl.setLookAt(point.x, point.y, point.z, 10f, 8f)
            }
            resting[actor] = Rest(owner, actor, presence, look,
                now + HeatRestPolicy.duration(actor.serverLevel().random.nextInt(HeatRestPolicy.DURATION_VARIANCE)), null)
            HeatCue.STRETCH
        } else {
            val spot = findShade(actor.serverLevel(), actor)
            val look = spot?.let { BlockPosTracker(Vec3.atCenterOf(it)) }
            if (spot != null && look != null) {
                val point = Vec3.atCenterOf(spot)
                actor.brain.setMemoryWithExpiry(MemoryModuleType.LOOK_TARGET, look, 24L)
                actor.lookControl.setLookAt(point.x, point.y, point.z, 10f, 8f)
            }
            pant(owner, actor)
            resting[actor] = Rest(owner, actor, null, look, now + 24L, now + 12L)
            HeatCue.PANT
        }
        return cue
    }

    fun tickResting(now: Long, hotOverride: Boolean? = null) {
        for (rest in resting.values.toList()) {
            val actor = rest.actor
            val level = actor.level() as? ServerLevel
            val hot = hotOverride ?: (level?.let {
                HeatRestPolicy.isHot(it.dimensionType().ultraWarm(), it.getBiome(actor.blockPosition()).value().baseTemperature)
            } == true)
            if (now >= rest.until || !hot || !canContinue(rest)) {
                resting.remove(actor)
                release(rest, now)
            } else if (rest.repeatPantAt != null && now >= rest.repeatPantAt) {
                pant(rest.owner, actor)
                // The second short breath completes this pulse. No repeating loop can mask an order.
                resting[actor] = rest.copy(repeatPantAt = null)
            }
        }
    }

    private fun canRest(owner: ServerPlayer, actor: PokemonEntity, ownLook: BlockPosTracker? = null): Boolean =
        PartnerOrder.ready(owner, actor) && !Turn.ordered(actor) && actor.distanceToSqr(owner) <= 14.0 * 14.0 &&
            PartnerMind.mood(actor).let { it == null || it == PartnerMood.CALM } && PartnerMind.activity(actor) == null &&
            !actor.brain.hasMemoryValue(MemoryModuleType.WALK_TARGET) &&
            // A glance around does not stop it. Losing its own look target later does.
            (ownLook == null || actor.brain.isMemoryValue(MemoryModuleType.LOOK_TARGET, ownLook))

    private fun canContinue(rest: Rest): Boolean {
        return canRest(rest.owner, rest.actor, rest.look)
    }

    private fun release(rest: Rest, now: Long = rest.actor.level().gameTime) {
        val actor = rest.actor
        if (rest.look != null && actor.brain.isMemoryValue(MemoryModuleType.LOOK_TARGET, rest.look))
            actor.brain.eraseMemory(MemoryModuleType.LOOK_TARGET)
        rest.presence?.release()
        Turn.done(actor, now)
    }

    private fun pant(owner: ServerPlayer, actor: PokemonEntity) {
        dev.companions.Viewers.playGesture(actor, setOf("cry"), owner)
    }

    private fun findShade(level: ServerLevel, actor: PokemonEntity): BlockPos? {
        val origin = actor.blockPosition()
        var best: BlockPos? = null
        var bestDistance = Double.MAX_VALUE
        for (dx in -5..5) for (dy in -1..2) for (dz in -5..5) {
            val pos = origin.offset(dx, dy, dz)
            if (!level.getBlockState(pos).isAir || level.canSeeSky(pos)) continue
            val floor = pos.below()
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) continue
            val distance = actor.distanceToSqr(Vec3.atCenterOf(pos))
            if (distance < 1.0 || distance >= bestDistance) continue
            best = pos.immutable()
            bestDistance = distance
        }
        return best
    }

    fun isResting(actor: PokemonEntity) = actor in resting
}
