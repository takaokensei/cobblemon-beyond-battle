package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.minecraft.core.particles.ItemParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.EntityTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterials
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3

/** A short material response at the monster, independent of the move's own voice. */
internal object MonsterImpact {
    private val trace = java.lang.Boolean.getBoolean("companions.trace")

    fun register() {
        // Fabric omits lethal blows from AFTER_DAMAGE. Neither callback needs a pending cast or a timer.
        ServerLivingEntityEvents.AFTER_DAMAGE.register { target, source, _, amount, blocked ->
            if (!blocked && amount > 0f) play(target, source, amount)
        }
        ServerLivingEntityEvents.AFTER_DEATH.register { target, source -> play(target, source, null) }
    }

    private fun play(target: LivingEntity, source: DamageSource, damage: Float?) {
        val partner = source.directEntity as? PokemonEntity ?: return
        if (!source.`is`(DamageTypes.MOB_ATTACK) || partner.isBattling) return
        val owner = partner.owner as? ServerPlayer ?: return
        if (!Defense.fights(owner) || !Defense.isMonster(target, owner)) return
        val world = target.level() as? ServerLevel ?: return

        val armor = target.armorSlots.any { slot ->
            val item = slot.item as? ArmorItem ?: return@any false
            when (item.material) {
                ArmorMaterials.CHAIN, ArmorMaterials.IRON, ArmorMaterials.GOLD,
                ArmorMaterials.DIAMOND, ArmorMaterials.NETHERITE -> true
                else -> false
            }
        }
        val kind = HitMaterial.of(armor, target.type.`is`(EntityTypeTags.SKELETONS), target.type == EntityType.SLIME)
        val at = Vec3(target.x, target.getY(0.58), target.z)
        val strength = damage?.let { (it / 16f).coerceIn(0f, 1f) } ?: 1f
        val pitch = kind.pitch + (world.random.nextFloat() - 0.5f) * 0.14f - strength * 0.18f
        val (strike, texture) = when (kind) {
            HitMaterial.ARMOR -> SoundEvents.ANVIL_HIT to SoundEvents.CHAIN_HIT
            HitMaterial.BONE -> SoundEvents.BONE_BLOCK_HIT to SoundEvents.SKELETON_STEP
            HitMaterial.SLIME -> SoundEvents.SLIME_BLOCK_HIT to SoundEvents.SLIME_SQUISH_SMALL
            HitMaterial.BODY -> SoundEvents.PLAYER_ATTACK_STRONG to SoundEvents.PLAYER_ATTACK_KNOCKBACK
        }
        world.playSound(null, at.x, at.y, at.z, strike, SoundSource.HOSTILE, 0.46f + strength * 0.25f, pitch)
        val seed = world.random.nextLong()
        for (listener in world.players()) {
            val gain = detailGain(listener.distanceToSqr(at))
            if (gain > 0f) listener.connection.send(ClientboundSoundPacket(
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(texture), SoundSource.HOSTILE,
                at.x, at.y, at.z, gain, pitch * 1.12f, seed
            ))
        }

        // Throw the chips from the facing edge so they are visible even on a large slime.
        val outward = partner.position().subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize()
        val center = at.add(outward.scale(target.bbWidth * 0.5 + 0.12))
        val flecks = when (kind) {
            HitMaterial.ARMOR -> ParticleTypes.ELECTRIC_SPARK
            HitMaterial.BONE -> ItemParticleOption(ParticleTypes.ITEM, ItemStack(Items.BONE))
            HitMaterial.SLIME -> ParticleTypes.ITEM_SLIME
            HitMaterial.BODY -> ParticleTypes.CRIT
        }
        val splat = kind == HitMaterial.SLIME
        val count = (if (splat) 26 else 12) + (strength * 9).toInt()
        val speed = when (kind) {
            HitMaterial.ARMOR -> 0.42
            HitMaterial.SLIME -> 0.32
            else -> 0.18
        }
        world.sendParticles(flecks, center.x, center.y, center.z, count,
            0.14, if (splat) 0.32 else 0.16, 0.14, speed)
        SpawnSnowstormParticlePacket(ResourceLocation.fromNamespaceAndPath("cobblemon", kind.burst), center)
            .sendToPlayers(world.players().filter { it.distanceToSqr(center) <= 32 * 32 })
        if (trace) LOG.info("FieldLab monster material={} fatal={} sound={} detail={} pitch={} burst={}",
            kind, damage == null, strike.location, texture.location, pitch, kind.burst)
    }

    fun detailGain(squared: Double) = (1.0 - squared / 64.0).coerceIn(0.0, 1.0).toFloat() * 0.36f
}

internal enum class HitMaterial(val pitch: Float, val burst: String) {
    ARMOR(1.38f, "impact_steel"),
    BONE(1.23f, "impact_normal"),
    SLIME(1.08f, "impact_grass"),
    BODY(0.98f, "impact_fighting");

    companion object {
        fun of(armored: Boolean, skeletal: Boolean, slime: Boolean) = when {
            armored -> ARMOR
            skeletal -> BONE
            slime -> SLIME
            else -> BODY
        }
    }
}
