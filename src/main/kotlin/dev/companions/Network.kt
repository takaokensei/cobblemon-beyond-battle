package dev.companions

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import java.util.UUID

enum class OrderPacketKind {
    TRIGGER_PRIMARY,
    CANCEL,
    CYCLE_PARTNER,
    TEXT_OR_VOICE_ORDER,
    CONFIRM_PENDING,
    /** The key of the last order is still down. The server alone measures for how long. */
    HOLD_PRIMARY,
    RELEASE_PRIMARY,
}

// The client never sends arbitrary target UUIDs, actor IDs, coordinates, damage, or bypass flags.
// Voice transcripts pass through the exact same server-authoritative parsing and SafetyPolicy.
data class DirectOrder(
    val sequence: Long,
    val kind: OrderPacketKind,
    val text: String = "",
    val confidence: Float = 1.0f,
    val fromVoice: Boolean = false,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        private const val MAX_TEXT = 160
        val TYPE = CustomPacketPayload.Type<DirectOrder>(ResourceLocation.fromNamespaceAndPath("companions", "order_v4"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, DirectOrder> {
            override fun encode(buf: RegistryFriendlyByteBuf, value: DirectOrder) {
                buf.writeVarLong(value.sequence)
                buf.writeEnum(value.kind)
                buf.writeUtf(value.text.take(MAX_TEXT), MAX_TEXT)
                buf.writeFloat(value.confidence.coerceIn(0f, 1f))
                buf.writeBoolean(value.fromVoice)
            }

            override fun decode(buf: RegistryFriendlyByteBuf): DirectOrder = DirectOrder(
                sequence = buf.readVarLong(),
                kind = buf.readEnum(OrderPacketKind::class.java),
                text = buf.readUtf(MAX_TEXT),
                confidence = buf.readFloat().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f },
                fromVoice = buf.readBoolean(),
            )
        }
    }
}

/** A short client hint for finding the partner that just received an order. */
data class FindPartnerFrame(
    val actorId: Int,
    val actorUuid: UUID,
    val position: Vec3,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<FindPartnerFrame>(ResourceLocation.fromNamespaceAndPath("companions", "find_partner_v1"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, FindPartnerFrame> {
            override fun encode(buf: RegistryFriendlyByteBuf, value: FindPartnerFrame) {
                buf.writeVarInt(value.actorId)
                buf.writeUUID(value.actorUuid)
                buf.writeDouble(value.position.x).writeDouble(value.position.y).writeDouble(value.position.z)
            }

            override fun decode(buf: RegistryFriendlyByteBuf) = FindPartnerFrame(
                actorId = buf.readVarInt(),
                actorUuid = buf.readUUID(),
                position = Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
            )
        }

        fun send(owner: ServerPlayer, actor: PokemonEntity) {
            if (ServerPlayNetworking.canSend(owner, TYPE)) {
                ServerPlayNetworking.send(owner, FindPartnerFrame(actor.id, actor.uuid, actor.position()))
            }
        }
    }
}

data class CastFrame @JvmOverloads constructor(
    val action: UUID,
    val actorId: Int,
    val actorUuid: UUID,
    val moveId: String,
    val phase: Phase,
    val phaseAge: Int,
    val totalAge: Int,
    val end: Vec3,
    val hitNormal: Vec3,
    val contact: Boolean,
    val canceled: Boolean,
    /** From 0 for a tap to 1 for a move that was held to the limit. It grows while the partner still aims. */
    val power: Float = 0f,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        private const val MAX_MOVE_ID = 48
        val TYPE = CustomPacketPayload.Type<CastFrame>(ResourceLocation.fromNamespaceAndPath("companions", "cast_v4"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, CastFrame> {
            override fun encode(buf: RegistryFriendlyByteBuf, value: CastFrame) = with(value) {
                buf.writeUUID(action)
                buf.writeVarInt(actorId)
                buf.writeUUID(actorUuid)
                buf.writeUtf(moveId.take(MAX_MOVE_ID), MAX_MOVE_ID)
                buf.writeEnum(phase)
                buf.writeVarInt(phaseAge)
                buf.writeVarInt(totalAge)
                buf.writeDouble(end.x).writeDouble(end.y).writeDouble(end.z)
                buf.writeDouble(hitNormal.x).writeDouble(hitNormal.y).writeDouble(hitNormal.z)
                buf.writeBoolean(contact)
                buf.writeBoolean(canceled)
                buf.writeFloat(power)
                Unit
            }

            override fun decode(buf: RegistryFriendlyByteBuf) = CastFrame(
                action = buf.readUUID(),
                actorId = buf.readVarInt(),
                actorUuid = buf.readUUID(),
                moveId = buf.readUtf(MAX_MOVE_ID),
                phase = buf.readEnum(Phase::class.java),
                phaseAge = buf.readVarInt(),
                totalAge = buf.readVarInt(),
                end = Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                hitNormal = Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                contact = buf.readBoolean(),
                canceled = buf.readBoolean(),
                power = buf.readFloat().let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f },
            )
        }
    }
}
