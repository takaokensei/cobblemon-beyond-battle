package dev.companions

import dev.companions.life.TwoFriends
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.phys.Vec3
import java.util.UUID

/** Shared surface response for Water Gun and Hydro Pump. */
class HydroImpact : ModInitializer {
    override fun onInitialize() {
        PayloadTypeRegistry.playS2C().register(WaterPulse.TYPE, WaterPulse.CODEC)
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, ResourceLocation.fromNamespaceAndPath("companions", "hydro_spray"), SPRAY)
        TwoFriends.register()
    }

    companion object {
        val SPRAY = FabricParticleTypes.simple()

        internal fun play(world: ServerLevel, point: Vec3, normal: Vec3, material: SoundType?) {
            // Count zero sends a single particle with exact velocity. Zero velocity means a free burst on a mob.
            world.sendParticles(SPRAY, point.x, point.y, point.z, 0, normal.x, normal.y, normal.z, 1.0)
            val at = point.add(normal.scale(0.12))
            val surface = material?.let { ImpactSurface.of(it) } ?: ImpactSurface.OTHER
            val hit = material?.hitSound ?: SoundEvents.PLAYER_SPLASH_HIGH_SPEED
            val seed = world.random.nextLong()
            val variation = world.random.nextFloat() * 0.08f - 0.04f
            for (player in world.players()) {
                val distance = player.distanceToSqr(at)
                if (distance > 256.0) continue
                val pitch = surface.waterPitch(distance, variation)
                player.connection.send(ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(hit), SoundSource.BLOCKS,
                    at.x, at.y, at.z, 0.72f, pitch, seed
                ))
                val detail = SurfaceImpact.closeGain(distance)
                if (detail > 0) player.connection.send(ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.FISHING_BOBBER_SPLASH), SoundSource.BLOCKS,
                    at.x, at.y, at.z, detail, pitch * 1.18f, seed
                ))
                if (java.lang.Boolean.getBoolean("companions.trace")) {
                    LOG.info("FieldLab hydro hit={} pitch={} detail={} normal={}", hit.location, pitch, detail, normal)
                }
            }
        }
    }
}

/** Two ticks of server-directed water. The client only resolves the moving mouth. */
data class WaterPulse(val actor: Int, val uuid: UUID, val target: Vec3, val age: Int) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<WaterPulse>(ResourceLocation.fromNamespaceAndPath("companions", "water_pulse"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, WaterPulse> {
            override fun encode(buf: RegistryFriendlyByteBuf, value: WaterPulse) {
                buf.writeVarInt(value.actor)
                buf.writeUUID(value.uuid)
                buf.writeVec3(value.target)
                buf.writeByte(value.age)
            }

            override fun decode(buf: RegistryFriendlyByteBuf) =
                WaterPulse(buf.readVarInt(), buf.readUUID(), buf.readVec3(), buf.readByte().toInt())
        }
    }
}
