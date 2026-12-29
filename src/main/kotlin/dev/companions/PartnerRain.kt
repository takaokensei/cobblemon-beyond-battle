package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.level.pathfinder.Path
import java.util.UUID

internal enum class RainResponse { NONE, ENJOY, SHAKE_OFF, SEEK_SHELTER }

/** Pure rule kept separate so type and exposure decisions stay easy to verify. */
internal object RainResponsePolicy {
    const val RESPONSE_COOLDOWN = 200L

    @JvmOverloads
    fun choose(types: Collection<String>, raining: Boolean, exposed: Boolean, occupied: Boolean = false): RainResponse {
        if (!raining || occupied) return RainResponse.NONE
        if (!exposed) return RainResponse.NONE
        return when {
            "fire" in types -> RainResponse.SEEK_SHELTER
            "water" in types || "grass" in types -> RainResponse.ENJOY
            else -> RainResponse.SHAKE_OFF
        }
    }

    fun canReact(now: Long, nextReactionAt: Long) = now >= nextReactionAt
}

/** Small server-side reactions. Explicit orders and existing idle behaviors keep priority. */
internal object PartnerRain {
    private const val PLAYER_SCAN_TICKS = 20L
    private const val SHELTER_RETRY = 80L
    private val states = mutableMapOf<UUID, RainState>()

    private class RainState {
        var shelter: BlockPos? = null
        var path: Path? = null
        var retryAt = 0L
        var nextReactionAt = 0L
    }

    fun register(occupied: (PokemonEntity) -> Boolean) {
        ServerTickEvents.END_SERVER_TICK.register { server -> tick(server, occupied) }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) states.remove(entity.uuid)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register { states.clear() }
    }

    private fun tick(server: MinecraftServer, occupied: (PokemonEntity) -> Boolean) {
        val now = server.overworld().gameTime
        for (owner in server.playerList.players) {
            if ((now + owner.id) % PLAYER_SCAN_TICKS != 0L) continue
            for (pokemon in Cobblemon.storage.getParty(owner)) {
                val actor = pokemon.entity ?: continue
                if (actor.level() !== owner.level() || !actor.isAlive || actor.isRemoved) continue
                val state = states.getOrPut(actor.uuid) { RainState() }
                if (!owner.level().isRaining) {
                    resetRain(owner.level() as ServerLevel, actor, state)
                    continue
                }
                val types = actor.pokemon.types.map { it.showdownId }
                val exposed = owner.level().isRainingAt(actor.blockPosition())
                val busy = occupied(actor) || AwayPartners.contains(actor.uuid) || !PartnerOrder.ready(owner, actor) ||
                    PartnerMind.activity(actor) != null
                if (busy) clearPath(actor, state)
                when (RainResponsePolicy.choose(types, true, exposed, busy)) {
                    RainResponse.NONE -> {
                        if ("fire" in types && state.shelter != null && !owner.level().canSeeSky(actor.blockPosition().above()) &&
                            RainResponsePolicy.canReact(now, state.nextReactionAt) && Turn.take(actor, 60, Gesture.SHAKE)) {
                            showReaction(owner, actor)
                            steam(owner.level() as ServerLevel, actor)
                            state.nextReactionAt = now + RainResponsePolicy.RESPONSE_COOLDOWN
                        }
                    }
                    RainResponse.ENJOY -> if (RainResponsePolicy.canReact(now, state.nextReactionAt) && Turn.take(actor, 60, Gesture.SHAKE)) {
                        enjoy(owner, actor)
                        state.nextReactionAt = now + RainResponsePolicy.RESPONSE_COOLDOWN
                    }
                    RainResponse.SHAKE_OFF -> if (RainResponsePolicy.canReact(now, state.nextReactionAt) && Turn.take(actor, 60, Gesture.SHAKE)) {
                        showReaction(owner, actor)
                        owner.serverLevel().sendParticles(ParticleTypes.DRIPPING_WATER, actor.x, actor.boundingBox.maxY, actor.z,
                            3, 0.2, 0.05, 0.2, 0.0)
                        state.nextReactionAt = now + RainResponsePolicy.RESPONSE_COOLDOWN
                    }
                    RainResponse.SEEK_SHELTER -> seekShelter(owner, actor, state, now)
                }
            }
        }
    }

    private fun seekShelter(owner: ServerPlayer, actor: PokemonEntity, state: RainState, now: Long) {
        val level = owner.level() as ServerLevel
        if (!level.isRainingAt(actor.blockPosition())) return
        val existing = state.shelter
        if (existing != null && !level.canSeeSky(existing)) {
            if (actor.blockPosition().distManhattan(existing) <= 1 && !level.canSeeSky(actor.blockPosition().above())) {
                if (RainResponsePolicy.canReact(now, state.nextReactionAt) && Turn.take(actor, 60, Gesture.SHAKE)) {
                    showReaction(owner, actor)
                    steam(level, actor)
                    state.nextReactionAt = now + RainResponsePolicy.RESPONSE_COOLDOWN
                }
                state.path?.let { if (actor.navigation.path === it) actor.navigation.stop() }
                state.path = null
                return
            }
            if (state.path != null && actor.navigation.path === state.path && !state.path!!.isDone) return
            clearPath(actor, state)
        }
        if (now < state.retryAt) return
        val reacted = RainResponsePolicy.canReact(now, state.nextReactionAt) && Turn.take(actor, 60, Gesture.SHAKE)
        if (reacted) {
            showReaction(owner, actor)
            level.sendParticles(ParticleTypes.DRIPPING_WATER, actor.x, actor.boundingBox.maxY, actor.z,
                3, 0.2, 0.05, 0.2, 0.0)
            state.nextReactionAt = now + RainResponsePolicy.RESPONSE_COOLDOWN
        }
        if (!reacted && !Turn.take(actor, 60, Gesture.SHAKE)) return
        val target = findShelter(level, actor)
        if (target == null) {
            state.retryAt = now + SHELTER_RETRY
            return
        }
        val path = actor.navigation.createPath(target, 0)
        if (path == null || !path.canReach() || !actor.navigation.moveTo(path, 1.05)) {
            state.retryAt = now + SHELTER_RETRY
            return
        }
        state.shelter = target
        state.path = path
        state.retryAt = now + SHELTER_RETRY
    }

    private fun findShelter(level: ServerLevel, actor: PokemonEntity): BlockPos? {
        val origin = actor.blockPosition()
        val candidates = buildList {
            for (dx in -8..8) for (dz in -8..8) {
                if (dx * dx + dz * dz > 64) continue
                for (dy in -1..2) {
                    val stand = origin.offset(dx, dy, dz)
                    val floor = stand.below()
                    val floorShape = level.getBlockState(floor).getCollisionShape(level, floor)
                    if (floorShape.isEmpty || !level.getBlockState(stand).getCollisionShape(level, stand).isEmpty ||
                        !level.getBlockState(stand.above()).getCollisionShape(level, stand.above()).isEmpty ||
                        level.canSeeSky(stand)) continue
                    add(stand.immutable())
                }
            }
        }.sortedBy { origin.distManhattan(it) }
        for (candidate in candidates) {
            val path = actor.navigation.createPath(candidate, 0) ?: continue
            if (path.canReach()) return candidate
        }
        return null
    }

    private fun enjoy(owner: ServerPlayer, actor: PokemonEntity) {
        PlayPosableAnimationPacket(actor.id, linkedSetOf(Gesture.SHAKE, "cry"), emptyList())
            .sendToPlayers(PlayerLookup.tracking(actor).toMutableSet().apply { add(owner) })
        val level = owner.serverLevel()
        level.sendParticles(ParticleTypes.NOTE, actor.x, actor.eyeY + 0.25, actor.z, 2, 0.15, 0.04, 0.15, 0.7)
        level.sendParticles(ParticleTypes.DRIPPING_WATER, actor.x, actor.boundingBox.maxY, actor.z, 4, 0.28, 0.08, 0.28, 0.0)
    }

    private fun showReaction(owner: ServerPlayer, actor: PokemonEntity) {
        PlayPosableAnimationPacket(actor.id, linkedSetOf(Gesture.SHAKE, "cry"), emptyList())
            .sendToPlayers(PlayerLookup.tracking(actor).toMutableSet().apply { add(owner) })
    }

    private fun steam(level: ServerLevel, actor: PokemonEntity) {
        level.sendParticles(ParticleTypes.CLOUD, actor.x, actor.eyeY, actor.z, 5, 0.2, 0.2, 0.2, 0.025)
        if (!actor.isSilent) level.playSound(null, actor.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.WEATHER, 0.35f, 1.0f)
    }

    private fun resetRain(level: ServerLevel, actor: PokemonEntity, state: RainState) {
        clearPath(actor, state)
        state.retryAt = level.gameTime
        state.nextReactionAt = level.gameTime
    }

    private fun clearPath(actor: PokemonEntity, state: RainState) {
        val path = state.path
        if (path != null && actor.navigation.path === path) actor.navigation.stop()
        state.path = null
        state.shelter = null
    }
}
