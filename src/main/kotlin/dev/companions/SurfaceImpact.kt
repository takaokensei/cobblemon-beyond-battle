package dev.companions

import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.moves.categories.DamageCategories
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket
import dev.companions.action.MoveMechanism
import dev.companions.action.MoveSpec
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f

/** Shared by the server's official moves and the client-side Flamethrower contact. */
enum class ImpactSurface(val burst: String?, internal val pitch: Float, internal val gain: Float) {
    ROCK("impact_rock", 0.82f, 1f),
    METAL("impact_steel", 1.22f, 0.96f),
    GLASS("impact_ice", 1.12f, 0.81f),
    WOOD("impact_ground", 0.95f, 0.88f),
    EARTH("impact_ground", 0.88f, 0.78f),
    LEAVES("impact_grass", 1.06f, 0.75f),
    SNOW(null, 1.31f, 0.72f),
    OTHER(null, 1f, 1f);

    // Preserve the single official target clip. Lose some top end with distance
    // and leave the rest of the attenuation to the positional sound engine.
    fun flamePitch(distanceSquared: Double, variation: Float) =
        pitch + variation.coerceIn(-0.035f, 0.035f) - 0.08f * distanceFactor(distanceSquared)

    fun flameGain(distanceSquared: Double) = gain * (1f - 0.18f * distanceFactor(distanceSquared))

    // A sharp splash close by, a lower thud across the field.
    fun waterPitch(distanceSquared: Double, variation: Float) =
        pitch + 0.10f + variation.coerceIn(-0.04f, 0.04f) - 0.22f * distanceFactor(distanceSquared)

    internal fun distanceFactor(squared: Double) = (squared / 144.0).coerceIn(0.0, 1.0).toFloat()

    companion object {
        fun of(surface: SoundType) = when (surface) {
            SoundType.STONE, SoundType.DEEPSLATE, SoundType.BASALT, SoundType.TUFF,
            SoundType.CALCITE, SoundType.DEEPSLATE_BRICKS, SoundType.DEEPSLATE_TILES -> ROCK
            SoundType.COPPER, SoundType.COPPER_GRATE, SoundType.COPPER_BULB, SoundType.ANVIL,
            SoundType.METAL, SoundType.CHAIN, SoundType.NETHERITE_BLOCK -> METAL
            SoundType.GLASS, SoundType.AMETHYST, SoundType.AMETHYST_CLUSTER -> GLASS
            SoundType.WOOD, SoundType.BAMBOO_WOOD, SoundType.CHERRY_WOOD, SoundType.NETHER_WOOD -> WOOD
            SoundType.SAND, SoundType.GRAVEL, SoundType.ROOTED_DIRT, SoundType.SOUL_SAND -> EARTH
            SoundType.GRASS, SoundType.WET_GRASS, SoundType.MOSS, SoundType.CROP -> LEAVES
            SoundType.SNOW, SoundType.POWDER_SNOW -> SNOW
            else -> OTHER
        }
    }
}

/** Pure element x material impact plan for official moves (tested without Minecraft bootstrap). */
internal data class ImpactPlan(
    val burst: String?,
    val fleckKind: FleckKind,
    val detailKind: DetailSoundKind,
    val pitchShift: Float,
    val dustRgb: Int?,
)

internal enum class FleckKind {
    NONE, STEAM, SNOW, SPLASH, SPARK, FLAME, SLIME, SOUL, PORTAL, SMOKE, END_ROD, LEAF, CLOUD, CRIT
}

internal enum class DetailSoundKind {
    MATERIAL_FALL, EXTINGUISH, SPLASH, SQUISH, CHIME, RESONATE, ANVIL, CHAIN, BASEDRUM, LEAVES, BONE, HEAVY_BODY
}

/** One response at the validated contact. The move timeline still owns the projectile and its sound. */
internal object SurfaceImpact {
    private val ELEMENT_BURSTS = mapOf(
        "bug" to "impact_bug",
        "dark" to "impact_dark",
        "dragon" to "impact_dragon",
        "electric" to "impact_electric",
        "fairy" to "impact_fairy",
        "fighting" to "impact_fighting",
        "fire" to "impact_fire",
        "flying" to "impact_flying",
        "ghost" to "impact_ghost",
        "grass" to "impact_grass",
        "ground" to "impact_ground",
        "ice" to "impact_ice",
        "normal" to "impact_normal",
        "poison" to "impact_poison",
        "psychic" to "impact_psychic",
        "rock" to "impact_rock",
        "steel" to "impact_steel",
        "water" to "impact_water",
    )

    internal fun plan(elementName: String?, surface: ImpactSurface): ImpactPlan {
        val el = elementName?.trim()?.lowercase()
        val snow = surface == ImpactSurface.SNOW
        val steam = snow && el == "fire"
        val wet = el == "water"
        val burst = when {
            steam -> null
            wet -> "impact_water"
            el != null && el in ELEMENT_BURSTS -> ELEMENT_BURSTS.getValue(el)
            snow -> null
            else -> surface.burst
        }
        val fleck = when {
            steam -> FleckKind.STEAM
            snow -> FleckKind.SNOW
            wet -> FleckKind.SPLASH
            el == "electric" -> FleckKind.SPARK
            el == "steel" && surface in setOf(ImpactSurface.ROCK, ImpactSurface.METAL, ImpactSurface.GLASS) -> FleckKind.SPARK
            el == "fire" -> if (surface == ImpactSurface.WOOD || surface == ImpactSurface.LEAVES) FleckKind.FLAME else FleckKind.SMOKE
            el == "ice" -> FleckKind.SNOW
            el == "poison" -> FleckKind.SLIME
            el == "ghost" -> FleckKind.SOUL
            el == "psychic" -> FleckKind.PORTAL
            el == "dark" -> FleckKind.SMOKE
            el == "dragon" -> FleckKind.SOUL
            el == "fairy" -> FleckKind.END_ROD
            el == "grass" || el == "bug" -> FleckKind.LEAF
            el == "flying" -> FleckKind.CLOUD
            el == "fighting" || el == "rock" -> FleckKind.CRIT
            surface.burst == "impact_steel" -> FleckKind.SPARK
            else -> FleckKind.NONE
        }
        val detail = when {
            steam -> DetailSoundKind.EXTINGUISH
            wet -> DetailSoundKind.SPLASH
            el == "poison" -> DetailSoundKind.SQUISH
            el == "ice" || el == "fairy" || el == "psychic" -> DetailSoundKind.CHIME
            el == "electric" -> if (surface == ImpactSurface.METAL || surface == ImpactSurface.GLASS) DetailSoundKind.RESONATE else DetailSoundKind.CHAIN
            el == "ghost" -> DetailSoundKind.RESONATE
            el == "dragon" -> DetailSoundKind.BASEDRUM
            el == "dark" -> DetailSoundKind.BASEDRUM
            el == "steel" -> DetailSoundKind.ANVIL
            el == "rock" || el == "ground" -> DetailSoundKind.BONE
            el == "grass" || el == "bug" -> DetailSoundKind.LEAVES
            el == "fighting" -> DetailSoundKind.HEAVY_BODY
            surface == ImpactSurface.GLASS -> DetailSoundKind.CHIME
            surface == ImpactSurface.METAL -> DetailSoundKind.ANVIL
            else -> DetailSoundKind.MATERIAL_FALL
        }
        val pitchShift = when (el) {
            "fairy", "ice", "electric" -> 0.14f
            "psychic", "bug", "flying" -> 0.08f
            "dragon", "dark", "rock", "ground" -> -0.14f
            "poison", "ghost" -> -0.06f
            "steel" -> 0.10f
            else -> 0f
        }
        val rgb = ElementCharge.Element.byName(el)?.rgb
        return ImpactPlan(burst, fleck, detail, pitchShift, rgb)
    }

    internal fun impactPitch(
        surface: ImpactSurface,
        materialPitch: Float,
        pitchShift: Float,
        melee: Boolean,
        strength: Double,
        distanceSquared: Double,
        variation: Float,
    ): Float {
        val base = materialPitch * ((if (melee) 0.98f else 1.16f) - (0.20 * strength).toFloat())
        val distDrop = 0.14f * surface.distanceFactor(distanceSquared)
        val jitter = variation.coerceIn(-0.045f, 0.045f)
        return (base + pitchShift + jitter - distDrop).coerceIn(0.55f, 1.75f)
    }

    internal fun impactGain(
        surface: ImpactSurface,
        melee: Boolean,
        strength: Double,
        distanceSquared: Double,
    ): Float {
        val base = (if (melee) 0.78f else 0.58f) + (0.12 * strength).toFloat()
        val taper = 1f - 0.28f * surface.distanceFactor(distanceSquared)
        return (base * surface.gain * taper).coerceIn(0.15f, 1.0f)
    }

    fun play(world: ServerLevel, block: BlockState, point: Vec3, normal: Vec3, spec: MoveSpec) {
        if (block.isAir || block.renderShape == RenderShape.INVISIBLE) return
        if (spec.id == "hydropump" || spec.id == "watergun") return HydroImpact.play(world, point, normal, block.soundType)
        val move = Moves.getByName(spec.id) ?: return
        if (move.damageCategory == DamageCategories.STATUS) return
        val material = block.soundType
        val elementName = move.elementalType.name
        val melee = spec.mechanism == MoveMechanism.CONTACT
        val strength = (move.power / 120.0).coerceIn(0.0, 1.0)
        val surface = ImpactSurface.of(material)
        val plan = plan(elementName, surface)
        ImpactMark.emit(world, elementName, point, normal)
        val wet = elementName.equals("water", ignoreCase = true)
        // Offset along the actual incoming face. Keep the sheet of fragments out of the collision box.
        val at = point.add(normal.scale(0.19))
        val spread = if (melee) 0.26 else 0.18
        val count = (if (melee) 22 else if (wet) 5 else 11) + (8 * strength).toInt()
        world.sendParticles(BlockParticleOption(ParticleTypes.BLOCK, block), at.x, at.y, at.z, count,
            if (normal.x == 0.0) spread else 0.02, if (normal.y == 0.0) spread else 0.02,
            if (normal.z == 0.0) spread else 0.02, if (melee) 0.33 else 0.18)

        if (plan.burst != null) {
            SpawnSnowstormParticlePacket(ResourceLocation.fromNamespaceAndPath("cobblemon", plan.burst), at)
                .sendToPlayers(world.players().filter { it.distanceToSqr(at) <= 32 * 32 })
        }
        val flecks: ParticleOptions? = when (plan.fleckKind) {
            FleckKind.NONE -> null
            FleckKind.STEAM -> ParticleTypes.WHITE_SMOKE
            FleckKind.SNOW -> ParticleTypes.SNOWFLAKE
            FleckKind.SPLASH -> ParticleTypes.SPLASH
            FleckKind.SPARK -> ParticleTypes.ELECTRIC_SPARK
            FleckKind.FLAME -> ParticleTypes.SMALL_FLAME
            FleckKind.SLIME -> ParticleTypes.ITEM_SLIME
            FleckKind.SOUL -> ParticleTypes.SOUL_FIRE_FLAME
            FleckKind.PORTAL -> ParticleTypes.PORTAL
            FleckKind.SMOKE -> ParticleTypes.SMOKE
            FleckKind.END_ROD -> ParticleTypes.END_ROD
            FleckKind.LEAF -> ParticleTypes.HAPPY_VILLAGER
            FleckKind.CLOUD -> ParticleTypes.CLOUD
            FleckKind.CRIT -> ParticleTypes.CRIT
        }
        if (flecks != null) {
            val fleckSpeed = if (plan.fleckKind == FleckKind.SNOW || plan.fleckKind == FleckKind.CLOUD) 0.08 else 0.34
            world.sendParticles(flecks, at.x, at.y, at.z, 18, 0.15, 0.16, 0.15, fleckSpeed)
        }
        // Subtle elemental dust accent ties non-signature impacts to the move's color palette.
        plan.dustRgb?.let { rgb ->
            val color = Vector3f((rgb shr 16) / 255f, (rgb shr 8 and 255) / 255f, (rgb and 255) / 255f)
            world.sendParticles(DustParticleOptions(color, 1.15f), at.x, at.y, at.z, 10, 0.18, 0.18, 0.18, 0.04)
        }

        // Spatialize both layers per listener so distant impacts sound lower and softer than close hits.
        val detail: SoundEvent = when (plan.detailKind) {
            DetailSoundKind.EXTINGUISH -> SoundEvents.FIRE_EXTINGUISH
            DetailSoundKind.SPLASH -> SoundEvents.GENERIC_SPLASH
            DetailSoundKind.SQUISH -> SoundEvents.SLIME_SQUISH_SMALL
            DetailSoundKind.CHIME -> SoundEvents.AMETHYST_BLOCK_CHIME
            DetailSoundKind.RESONATE -> SoundEvents.AMETHYST_BLOCK_RESONATE
            DetailSoundKind.ANVIL -> SoundEvents.ANVIL_HIT
            DetailSoundKind.CHAIN -> SoundEvents.CHAIN_HIT
            DetailSoundKind.BASEDRUM -> SoundEvents.NOTE_BLOCK_BASEDRUM.value()
            DetailSoundKind.LEAVES -> SoundEvents.AZALEA_LEAVES_HIT
            DetailSoundKind.BONE -> SoundEvents.BONE_BLOCK_HIT
            DetailSoundKind.HEAVY_BODY -> SoundEvents.PLAYER_ATTACK_STRONG
            DetailSoundKind.MATERIAL_FALL -> material.fallSound
        }
        val seed = world.random.nextLong()
        val variation = (world.random.nextFloat() - 0.5f) * 0.09f
        var samplePitch = 1f
        for (player in world.players()) {
            val d2 = player.distanceToSqr(at)
            if (d2 > 48.0 * 48.0) continue
            val pitch = impactPitch(surface, material.pitch, plan.pitchShift, melee, strength, d2, variation)
            val volume = impactGain(surface, melee, strength, d2)
            samplePitch = pitch
            player.connection.send(ClientboundSoundPacket(
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(material.hitSound), SoundSource.BLOCKS,
                at.x, at.y, at.z, volume, pitch, seed,
            ))
            val gain = closeGain(d2)
            if (gain > 0f) player.connection.send(ClientboundSoundPacket(
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(detail), SoundSource.BLOCKS,
                at.x, at.y, at.z, gain, (pitch * 1.12f).coerceIn(0.55f, 2.0f), seed,
            ))
        }
        if (java.lang.Boolean.getBoolean("companions.trace")) {
            LOG.info("FieldLab surface move={} el={} hit={} detail={} burst={} fleck={} pitch={} chips={}",
                spec.id, elementName.lowercase(), material.hitSound.location, detail.location, plan.burst, plan.fleckKind, samplePitch, count)
        }
    }

    internal fun closeGain(distanceSquared: Double) = (1.0 - distanceSquared / 64.0).coerceIn(0.0, 1.0).toFloat() * 0.32f
}
