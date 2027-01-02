package dev.companions

import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The installed timeline drives the opening wind-up aura, distinct charge cue, and Water Gun pulses.
 * Resolves all 18 Cobblemon elemental types dynamically when [opening] receives a type name.
 */
internal class ElementCharge private constructor(
    val element: Element,
    private val ticks: Int,
    private val waterGun: Boolean,
    private val pitchVariation: Float,
    /** The client draws this charge. A cloud on top of it would hide the body or custom effect. */
    val soundOnly: Boolean,
) {
    enum class Element(val rgb: Int, val basePitch: Float) {
        WATER(0x26CCFF, 1.48f),
        FIRE(0xFF7728, 1.42f),
        ICE(0xABF7FF, 1.62f),
        GRASS(0x95EE38, 1.50f),
        ELECTRIC(0xFFDF24, 1.66f),
        POISON(0x9A42C8, 1.18f),
        GHOST(0x6E56B0, 1.02f),
        PSYCHIC(0xF858A8, 1.56f),
        DARK(0x4E3F38, 0.88f),
        DRAGON(0x6E48F2, 0.94f),
        FAIRY(0xFFA6D8, 1.72f),
        ROCK(0xB89F58, 0.92f),
        GROUND(0xCFA868, 0.96f),
        STEEL(0xB6C2CE, 1.32f),
        FIGHTING(0xC84634, 1.12f),
        BUG(0xA6C028, 1.46f),
        FLYING(0xA8C8FF, 1.58f),
        NORMAL(0xD8D4C4, 1.38f);

        companion object {
            fun byName(raw: String?): Element? {
                val key = raw?.trim()?.uppercase() ?: return null
                return entries.firstOrNull { it.name == key }
            }
        }
    }

    fun chargePitch(tickCount: Int, bodyWidth: Float = 1f): Float {
        val jitter = if (element in PER_CAST_PITCH_ELEMENTS) pitchVariation else (tickCount % 7) * 0.024f
        val sizeDrop = if (element in WEIGHTED_ELEMENTS && bodyWidth.isFinite()) {
            ((bodyWidth.coerceIn(1f, 3f) - 1f) * 0.10f).coerceAtMost(0.20f)
        } else 0f
        return (element.basePitch - ticks * 0.014f + jitter - sizeDrop).coerceIn(0.6f, 2.0f)
    }

    companion object {
        // Signature moves that draw their own custom charge keep soundOnly (or null for Shadow Ball).
        private val CUSTOM_CHARGE_EXCLUDED = setOf("shadowball", "aurasphere")
        private val CUSTOM_CHARGE_SOUND_ONLY = setOf("thunderbolt", "thunder", "sludgebomb", "psychic", "dragonbreath")
        private val PER_CAST_PITCH_ELEMENTS = setOf(Element.FIRE, Element.WATER, Element.GRASS, Element.BUG, Element.POISON)
        private val WEIGHTED_ELEMENTS = setOf(Element.ROCK, Element.GROUND, Element.STEEL)
        private const val TYPE_PITCH_VARIATION = 0.0275f

        private val LEGACY_MOVE_TYPES = mapOf(
            "watergun" to Element.WATER, "hydropump" to Element.WATER, "bubble" to Element.WATER,
            "bubblebeam" to Element.WATER, "waterpulse" to Element.WATER,
            "ember" to Element.FIRE, "fireblast" to Element.FIRE, "flameburst" to Element.FIRE,
            "firespin" to Element.FIRE, "eruption" to Element.FIRE, "lavaplume" to Element.FIRE,
            "blizzard" to Element.ICE, "icebeam" to Element.ICE, "icywind" to Element.ICE,
            "powdersnow" to Element.ICE, "frostbreath" to Element.ICE,
            "razorleaf" to Element.GRASS, "leafage" to Element.GRASS, "leafstorm" to Element.GRASS,
            "seedbomb" to Element.GRASS, "leechseed" to Element.GRASS,
            "thunderbolt" to Element.ELECTRIC, "thunder" to Element.ELECTRIC,
            "thundershock" to Element.ELECTRIC, "thunderwave" to Element.ELECTRIC,
        )

        fun opening(move: String, ticks: Int, typeName: String? = null, pitchVariation: Float? = null, scene: Boolean = false): ElementCharge? {
            // Skip instant starts, multi-hit flurries, unusually long delays, and Shadow Ball's bespoke orb.
            if (ticks !in 8..30 || move in CUSTOM_CHARGE_EXCLUDED) return null
            val element = LEGACY_MOVE_TYPES[move] ?: Element.byName(typeName) ?: return null
            val variation = if (element in PER_CAST_PITCH_ELEMENTS) {
                (pitchVariation ?: (RandomSource.create().nextFloat() - 0.5f) * (TYPE_PITCH_VARIATION * 2))
                    .coerceIn(-TYPE_PITCH_VARIATION, TYPE_PITCH_VARIATION)
            } else 0f
            return ElementCharge(
                element = element,
                ticks = ticks,
                waterGun = move == "watergun",
                pitchVariation = variation,
                soundOnly = scene || move in CUSTOM_CHARGE_SOUND_ONLY,
            )
        }
    }

    // Sample at most twelve pairs. End the gathering effect before release.
    private val stride = (ticks - 1 + 11) / 12
    fun progress(age: Int): Double? {
        if (age !in 1 until ticks || (age - 1) % stride != 0) return null
        return (age - 1).toDouble() / ((ticks - 2) / stride * stride)
    }

    // The official opening ends seven ticks before contact. Renew only while its live anchor ticks.
    fun jetAge(age: Int): Int? = (age - ticks).takeIf { waterGun && it in 0..18 && it % 2 == 0 }

    fun emit(world: ServerLevel, actor: LivingEntity, target: Vec3, age: Int) {
        jetAge(age)?.let { elapsed ->
            val pulse = WaterPulse(actor.id, actor.uuid, target, elapsed)
            for (viewer in PlayerLookup.tracking(actor)) {
                if (viewer.distanceToSqr(actor) <= 32 * 32 && ServerPlayNetworking.canSend(viewer, WaterPulse.TYPE)) {
                    ServerPlayNetworking.send(viewer, pulse)
                }
            }
        }
        val u = progress(age) ?: return
        if (age == 1 && !actor.isSilent) {
            val sound = when (element) {
                Element.WATER -> SoundEvents.BUCKET_FILL
                Element.FIRE -> SoundEvents.FIRECHARGE_USE
                Element.ICE -> SoundEvents.AMETHYST_BLOCK_CHIME
                Element.GRASS -> SoundEvents.AZALEA_LEAVES_HIT
                Element.ELECTRIC -> SoundEvents.TRIDENT_RETURN
                Element.POISON -> SoundEvents.SLIME_SQUISH_SMALL
                Element.GHOST -> SoundEvents.AMETHYST_BLOCK_RESONATE
                Element.PSYCHIC -> SoundEvents.BEACON_POWER_SELECT
                Element.DARK -> SoundEvents.NOTE_BLOCK_BASEDRUM.value()
                Element.DRAGON -> SoundEvents.AMETHYST_BLOCK_RESONATE
                Element.FAIRY -> SoundEvents.AMETHYST_BLOCK_CHIME
                Element.ROCK -> SoundEvents.BONE_BLOCK_HIT
                Element.GROUND -> SoundEvents.NOTE_BLOCK_BASEDRUM.value()
                Element.STEEL -> SoundEvents.CHAIN_HIT
                Element.FIGHTING -> SoundEvents.PLAYER_ATTACK_KNOCKBACK
                Element.BUG -> SoundEvents.AZALEA_LEAVES_HIT
                Element.FLYING -> SoundEvents.PLAYER_ATTACK_KNOCKBACK
                Element.NORMAL -> SoundEvents.ARMOR_EQUIP_LEATHER.value()
            }
            // Faster wind-ups get a higher pitch; element weight sets base tone without consuming gameplay RNG.
            val pitch = chargePitch(actor.tickCount, actor.bbWidth)
            world.playSound(null, actor.x, actor.y, actor.z, sound, SoundSource.NEUTRAL, 0.55f, pitch)
        }

        if (soundOnly) return
        val accent = when (element) {
            Element.WATER -> ParticleTypes.BUBBLE_POP
            Element.FIRE -> ParticleTypes.SMALL_FLAME
            Element.ICE -> ParticleTypes.SNOWFLAKE
            Element.GRASS -> ParticleTypes.HAPPY_VILLAGER
            Element.ELECTRIC -> ParticleTypes.ELECTRIC_SPARK
            Element.POISON -> ParticleTypes.ITEM_SLIME
            Element.GHOST -> ParticleTypes.SOUL_FIRE_FLAME
            Element.PSYCHIC -> ParticleTypes.PORTAL
            Element.DARK -> ParticleTypes.SMOKE
            Element.DRAGON -> ParticleTypes.SOUL_FIRE_FLAME
            Element.FAIRY -> ParticleTypes.END_ROD
            Element.ROCK -> ParticleTypes.CRIT
            Element.GROUND -> ParticleTypes.CLOUD
            Element.STEEL -> ParticleTypes.ELECTRIC_SPARK
            Element.FIGHTING -> ParticleTypes.CRIT
            Element.BUG -> ParticleTypes.HAPPY_VILLAGER
            Element.FLYING -> ParticleTypes.CLOUD
            Element.NORMAL -> ParticleTypes.POOF
        }
        val rgb = element.rgb
        val color = Vector3f((rgb shr 16) / 255f, (rgb shr 8 and 255) / 255f, (rgb and 255) / 255f)
        val dust = DustParticleOptions(color, 0.95f)
        // Orbit the flanks, then gather below the face on the side facing the target.
        val heading = atan2(target.z - actor.z, target.x - actor.x)
        val size = actor.bbWidth.toDouble().coerceIn(0.65, 1.6)
        val angle = 1.6 * PI * u
        val radius = (size * 0.65 + 0.33) * (1 - 0.62 * u * u)
        val y = actor.y + actor.bbHeight * (0.1 + 0.47 * u)
        val dx = cos(heading)
        val dz = sin(heading)
        for (side in -1..1 step 2) {
            val forward = size * 0.8 * u * u + side * radius * sin(angle)
            val lateral = side * radius * cos(angle)
            val x = actor.x + dx * forward - dz * lateral
            val z = actor.z + dz * forward + dx * lateral
            world.sendParticles(dust, x, y, z, 3, 0.055, 0.045, 0.055, 0.015)
            if ((age - 1) / stride % 2 == 0) {
                world.sendParticles(accent, x, y, z, 2, 0.075, 0.06, 0.075, 0.035)
            }
        }
    }
}
