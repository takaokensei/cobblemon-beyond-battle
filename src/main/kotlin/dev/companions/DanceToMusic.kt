package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.block.entity.JukeboxBlockEntity
import java.util.WeakHashMap

/** Server-to-client state telling viewers to run or stop a partner's looping beat-synced dance clip. */
data class DanceState(
    val actorId: Int,
    val style: String,
    val active: Boolean,
    val phaseSeconds: Float,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        private const val MAX_STYLE = 24
        val TYPE = CustomPacketPayload.Type<DanceState>(ResourceLocation.fromNamespaceAndPath("companions", "dance_v1"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, DanceState> {
            override fun encode(buf: RegistryFriendlyByteBuf, value: DanceState) {
                buf.writeVarInt(value.actorId)
                buf.writeUtf(value.style.take(MAX_STYLE), MAX_STYLE)
                buf.writeBoolean(value.active)
                buf.writeFloat(value.phaseSeconds)
            }

            override fun decode(buf: RegistryFriendlyByteBuf) = DanceState(
                actorId = buf.readVarInt(),
                style = buf.readUtf(MAX_STYLE),
                active = buf.readBoolean(),
                phaseSeconds = buf.readFloat().let { if (it.isFinite()) it.coerceIn(0f, 4f) else 0f },
            )
        }
    }
}

/**
 * Keeps nearby partners dancing on the beat for as long as a jukebox plays.
 * Uses dedicated Blender-authored clips (`companions_dance.animation.json`) selected by body shape
 * rather than Cobblemon's missing `happy` poser name, and stops cleanly on orders, recall, mood shifts or silence.
 */
object DanceToMusic {
    private data class ActiveDance(
        val jukeboxPos: BlockPos,
        val style: String,
        val startedAt: Long,
        var lastPulseTick: Long = -1L,
    )

    private val active = WeakHashMap<PokemonEntity, ActiveDance>()
    private var payloadRegistered = false

    fun register() {
        if (!payloadRegistered) {
            payloadRegistered = true
            PayloadTypeRegistry.playS2C().register(DanceState.TYPE, DanceState.CODEC)
        }
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            val live = mutableSetOf<PokemonEntity>()
            for (player in server.playerList.players) {
                for (pokemon in Cobblemon.storage.getParty(player)) {
                    val actor = pokemon.entity ?: continue
                    live.add(actor)
                    updateActor(player, actor, now)
                }
            }
            active.keys.removeIf { actor -> actor !in live || !actor.isAlive || actor.isRemoved }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register { active.clear() }
    }

    @JvmStatic
    fun isDancing(actor: PokemonEntity): Boolean = actor in active

    @JvmStatic
    fun styleOf(actor: PokemonEntity): String? = active[actor]?.style

    @JvmStatic
    fun stop(actor: PokemonEntity) {
        val current = active.remove(actor) ?: return
        Turn.done(actor)
        broadcast(actor, DanceState(actor.id, current.style, active = false, phaseSeconds = 0f))
    }

    private fun updateActor(player: ServerPlayer, actor: PokemonEntity, now: Long) {
        val current = active[actor]
        if (current != null) {
            val moodCalm = PartnerMind.mood(actor)?.let { it == PartnerMood.CALM } ?: true
            val canContinue = PartnerOrder.ready(player, actor) &&
                !Turn.ordered(actor) &&
                moodCalm &&
                isPlayingAt(actor, current.jukeboxPos)
            if (!canContinue) {
                stop(actor)
                return
            }
            Turn.hold(actor, DancePolicy.HOLD_TICKS)
            actor.navigation.stop()
            if (DancePolicy.shouldPulseNote(now) && current.lastPulseTick != now) {
                current.lastPulseTick = now
                // Keep the beat visible from 10+ blocks away without crowding the screen.
                val world = actor.serverLevel()
                val noteY = actor.y + actor.bbHeight + 0.45
                val noteHue = ((now / DancePolicy.BEAT_TICKS + actor.id) % 24).toDouble() / 24.0
                for (viewer in world.players()) {
                    if (viewer.distanceToSqr(actor) <= DancePolicy.VIEWER_RANGE * DancePolicy.VIEWER_RANGE) {
                        world.sendParticles(viewer, ParticleTypes.NOTE, false, actor.x, noteY, actor.z, 0, noteHue, 0.0, 0.0, 1.0)
                    }
                }
            }
            return
        }

        if (actor.tickCount % DancePolicy.CHECK_EVERY_TICKS != Math.floorMod(actor.id, DancePolicy.CHECK_EVERY_TICKS)) return
        if (!PartnerOrder.ready(player, actor) || Turn.ordered(actor)) return
        if (PartnerMind.mood(actor)?.let { it != PartnerMood.CALM } == true) return
        val (box, songTicks) = findPlayingJukebox(actor) ?: return
        if (!Turn.answer(actor, DancePolicy.HOLD_TICKS)) return

        PartnerMind.yieldToOrder(actor) // Music gently wakes a napping partner.
        val species = actor.pokemon.species.showdownId()
        val style = DancePolicy.styleForBody(AttackMotion.body(species))
        val phase = DancePolicy.beatOffsetSeconds(songTicks)
        active[actor] = ActiveDance(box, style, now, lastPulseTick = now)
        broadcast(actor, DanceState(actor.id, style, active = true, phaseSeconds = phase))
    }

    private fun broadcast(actor: PokemonEntity, state: DanceState) {
        val sent = mutableSetOf<java.util.UUID>()
        for (viewer in PlayerLookup.tracking(actor)) {
            if (ServerPlayNetworking.canSend(viewer, DanceState.TYPE)) {
                ServerPlayNetworking.send(viewer, state)
                sent.add(viewer.uuid)
            }
        }
        val owner = actor.owner as? ServerPlayer ?: return
        if (owner.uuid !in sent &&
            owner.level() === actor.level() &&
            owner.distanceToSqr(actor) <= DancePolicy.VIEWER_RANGE * DancePolicy.VIEWER_RANGE &&
            ServerPlayNetworking.canSend(owner, DanceState.TYPE)
        ) {
            ServerPlayNetworking.send(owner, state)
        }
    }

    private fun isPlayingAt(actor: PokemonEntity, pos: BlockPos): Boolean {
        if (pos.distToCenterSqr(actor.position()) > DancePolicy.JUKEBOX_RANGE_SQUARED) return false
        val level = actor.level()
        if (!level.hasChunkAt(pos)) return false
        val jukebox = level.getBlockEntity(pos) as? JukeboxBlockEntity ?: return false
        return jukebox.songPlayer.isPlaying
    }

    private fun findPlayingJukebox(actor: PokemonEntity): Pair<BlockPos, Long>? {
        val level = actor.level()
        val origin = actor.blockPosition()
        val range = DancePolicy.JUKEBOX_RANGE
        var best: Pair<BlockPos, Long>? = null
        var bestDist = DancePolicy.JUKEBOX_RANGE_SQUARED
        for (pos in BlockPos.betweenClosed(
            origin.x - range, origin.y - range, origin.z - range,
            origin.x + range, origin.y + range, origin.z + range,
        )) {
            val d = pos.distToCenterSqr(actor.position())
            if (d > bestDist || !level.hasChunkAt(pos)) continue
            val jukebox = level.getBlockEntity(pos) as? JukeboxBlockEntity ?: continue
            if (jukebox.songPlayer.isPlaying) {
                bestDist = d
                best = pos.immutable() to jukebox.songPlayer.ticksSinceSongStarted
            }
        }
        return best
    }
}
