package dev.companions

import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormEntityParticlePacket
import java.util.UUID
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.network.protocol.Packet
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity

/**
 * Resolves every nearby player who should see a partner's moves, gestures, and effects.
 * Combines entity trackers with nearby players in the same level plus the owner,
 * deduplicated by UUID and skipping removed players.
 */
object Viewers {
    const val RANGE = 48.0
    private const val RANGE_SQ = RANGE * RANGE

    /** Optional test hooks to verify multiplayer delivery in GameTests. */
    @Volatile
    @JvmField
    var onGestureBroadcast: ((actorId: Int, clips: Set<String>, recipients: List<ServerPlayer>) -> Unit)? = null

    @Volatile
    @JvmField
    var onEffectBroadcast: ((actorId: Int, effect: String, recipients: List<ServerPlayer>) -> Unit)? = null

    @Volatile
    @JvmField
    var onCastFrameSent: ((recipient: ServerPlayer, frame: CastFrame) -> Unit)? = null

    @JvmStatic
    fun around(actor: Entity, owner: ServerPlayer? = null): List<ServerPlayer> {
        val level = actor.level() as? ServerLevel ?: return emptyList()
        val out = linkedMapOf<UUID, ServerPlayer>()
        if (!actor.isRemoved) {
            for (p in PlayerLookup.tracking(actor)) {
                if (!p.isRemoved && p.level() === level) out[p.uuid] = p
            }
            for (p in level.players()) {
                if (!p.isRemoved && p.distanceToSqr(actor) <= RANGE_SQ) {
                    out.putIfAbsent(p.uuid, p)
                }
            }
        }
        if (owner != null && !owner.isRemoved && owner.level() === level) {
            out.putIfAbsent(owner.uuid, owner)
        }
        return out.values.toList()
    }

    @JvmStatic
    fun playGesture(actor: Entity, clips: Set<String>, owner: ServerPlayer? = null) {
        val recipients = around(actor, owner)
        if (recipients.isEmpty()) return
        onGestureBroadcast?.invoke(actor.id, clips, recipients)
        PlayPosableAnimationPacket(actor.id, clips, emptyList()).sendToPlayers(recipients)
    }

    @JvmStatic
    fun playSnowstorm(actor: Entity, effect: ResourceLocation, locators: List<String>, owner: ServerPlayer? = null) {
        val recipients = around(actor, owner)
        if (recipients.isEmpty()) return
        onEffectBroadcast?.invoke(actor.id, effect.toString(), recipients)
        SpawnSnowstormEntityParticlePacket(effect, actor.id, locators, null, emptyList()).sendToPlayers(recipients)
    }

    @JvmStatic
    fun sendPacket(actor: Entity, packet: Packet<*>, owner: ServerPlayer? = null) {
        for (p in around(actor, owner)) {
            p.connection.send(packet)
        }
    }

    @JvmStatic
    fun <T : ParticleOptions> sendParticles(
        level: ServerLevel,
        particle: T,
        x: Double,
        y: Double,
        z: Double,
        count: Int,
        dx: Double,
        dy: Double,
        dz: Double,
        speed: Double,
    ) {
        level.sendParticles(particle, x, y, z, count, dx, dy, dz, speed)
    }

    @JvmStatic
    fun clearTestHooks() {
        onGestureBroadcast = null
        onEffectBroadcast = null
        onCastFrameSent = null
    }
}
