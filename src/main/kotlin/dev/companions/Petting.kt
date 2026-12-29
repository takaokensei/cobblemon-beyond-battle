package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.isInBattle
import net.fabricmc.fabric.api.event.player.UseEntityCallback
import net.minecraft.server.level.ServerPlayer
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

/** Empty hands leave gifts, offhand use and Cobblemon's sneak menu alone. */
internal object Petting {
    private val nextGreeting = WeakHashMap<PokemonEntity, Int>()

    enum class Place { HEAD, BACK, CHIN }

    enum class Accent { HAPPY_VILLAGER, CLOUD, END_ROD }

    /** Pure description of how each touch place looks, moves, and sounds so all three read differently at a glance. */
    data class Reaction(
        val place: Place,
        val preferred: Boolean,
        val gesture: String,
        val useCry: Boolean,
        val accent: Accent,
        val heartCount: Int,
        val accentCount: Int,
        val playNote: Boolean,
        val soundPitch: Float,
        val soundVolume: Float,
        val turnTicks: Int,
        val headPitchBias: Float,
        val headYawTilt: Float,
    )

    /** The high point is the head; a low point on the front is the chin; the rest is the back. */
    fun place(normalizedY: Double, facingFront: Boolean): Place = when {
        normalizedY >= 0.68 -> Place.HEAD
        normalizedY <= 0.34 && facingFront -> Place.CHIN
        else -> Place.BACK
    }

    fun favourite(nature: String): Place = when (nature) {
        "lonely", "brave", "adamant", "naughty", "bold", "impish", "lax", "relaxed",
        "hardy", "docile" -> Place.BACK
        "modest", "mild", "quiet", "rash", "calm", "gentle", "careful", "sassy",
        "bashful", "quirky" -> Place.CHIN
        else -> Place.HEAD
    }

    fun reactionFor(place: Place, preferred: Boolean): Reaction = when (place) {
        // Head pat: cheerful hop, green sparkles overhead, bright chime.
        Place.HEAD -> Reaction(
            place = place,
            preferred = preferred,
            gesture = Gesture.HAPPY,
            useCry = false,
            accent = Accent.HAPPY_VILLAGER,
            heartCount = if (preferred) 4 else 2,
            accentCount = if (preferred) 5 else 2,
            playNote = preferred,
            soundPitch = if (preferred) 1.45f else 1.20f,
            soundVolume = if (preferred) 0.45f else 0.30f,
            turnTicks = 20,
            headPitchBias = -8f,
            headYawTilt = 0f,
        )
        // Back scratch: shoulder shake/ruffle, puff clouds along the back, warm lower tone.
        Place.BACK -> Reaction(
            place = place,
            preferred = preferred,
            gesture = Gesture.SHAKE,
            useCry = !preferred,
            accent = Accent.CLOUD,
            heartCount = if (preferred) 3 else 1,
            accentCount = if (preferred) 4 else 5,
            playNote = preferred,
            soundPitch = if (preferred) 1.00f else 0.85f,
            soundVolume = if (preferred) 0.40f else 0.32f,
            turnTicks = 22,
            headPitchBias = 4f,
            headYawTilt = 0f,
        )
        // Chin scratch: curious head tilt into the hand, soft glowing motes beneath the chin, high gentle tone.
        Place.CHIN -> Reaction(
            place = place,
            preferred = preferred,
            gesture = Gesture.CURIOUS,
            useCry = true,
            accent = Accent.END_ROD,
            heartCount = if (preferred) 5 else 2,
            accentCount = if (preferred) 4 else 2,
            playNote = preferred,
            soundPitch = if (preferred) 1.65f else 1.30f,
            soundVolume = if (preferred) 0.42f else 0.28f,
            turnTicks = 24,
            headPitchBias = -14f,
            headYawTilt = 12f,
        )
    }

    fun perform(trainer: ServerPlayer, actor: PokemonEntity, touch: Place, point: Vec3): Reaction {
        val preferred = touch == favourite(actor.pokemon.nature.name.path)
        val reaction = reactionFor(touch, preferred)
        PartnerMind.pet(trainer, actor)

        if (actor.navigation.isDone) {
            actor.lookControl.setLookAt(trainer, 35f, 25f)
            actor.xRot = (actor.xRot + reaction.headPitchBias).coerceIn(-35f, 35f)
            actor.yHeadRot = actor.yHeadRot + reaction.headYawTilt
        }

        if (Turn.answer(actor, reaction.turnTicks)) {
            val clips = linkedSetOf(reaction.gesture)
            if (reaction.useCry && !actor.isSilent) clips += "cry"
            Viewers.playGesture(actor, clips, trainer)
        }

        val level = trainer.serverLevel()
        level.sendParticles(
            trainer, ParticleTypes.HEART, false,
            point.x, point.y + 0.08, point.z,
            reaction.heartCount, 0.14, 0.08, 0.14, 0.0,
        )
        val accentType = when (reaction.accent) {
            Accent.HAPPY_VILLAGER -> ParticleTypes.HAPPY_VILLAGER
            Accent.CLOUD -> ParticleTypes.CLOUD
            Accent.END_ROD -> ParticleTypes.END_ROD
        }
        val accentY = when (touch) {
            Place.HEAD -> actor.boundingBox.maxY + 0.12
            Place.BACK -> actor.y + actor.bbHeight * 0.55
            Place.CHIN -> point.y - 0.04
        }
        level.sendParticles(
            trainer, accentType, false,
            point.x, accentY, point.z,
            reaction.accentCount, 0.18, 0.08, 0.18, 0.02,
        )
        if (reaction.playNote) {
            level.sendParticles(
                trainer, ParticleTypes.NOTE, false,
                point.x, actor.boundingBox.maxY + 0.22, point.z,
                0, 0.35, 0.0, 0.0, 1.0,
            )
        }
        if (!actor.isSilent) {
            val sound = when (touch) {
                Place.HEAD -> net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME
                Place.BACK -> net.minecraft.sounds.SoundEvents.WOLF_SHAKE
                Place.CHIN -> net.minecraft.sounds.SoundEvents.CAT_PURREOW
            }
            trainer.playNotifySound(sound, net.minecraft.sounds.SoundSource.NEUTRAL, reaction.soundVolume, reaction.soundPitch)
        }
        return reaction
    }

    fun register() {
        UseEntityCallback.EVENT.register { trainer, _, hand, actor, hit ->
            if (hand != InteractionHand.MAIN_HAND || actor !is PokemonEntity ||
                trainer.isShiftKeyDown || trainer.isSpectator || !trainer.isAlive ||
                !trainer.mainHandItem.isEmpty || !trainer.offhandItem.isEmpty ||
                actor.ownerUUID != trainer.uuid || !actor.isAlive || actor.isPassenger || actor.isVehicle ||
                actor.isSleeping || actor.isBattling || actor.isEvolving || actor.beamMode != 0
            ) return@register InteractionResult.PASS

            if (trainer !is ServerPlayer) return@register InteractionResult.SUCCESS
            if (actor.pokemon.getOwnerPlayer() !== trainer || actor.pokemon.entity !== actor ||
                actor.isBusy || actor.target != null || trainer.isInBattle() ||
                !trainer.canInteractWithEntity(actor, 0.0) || !trainer.hasLineOfSight(actor)
            ) return@register InteractionResult.PASS

            // Fabric can receive both interact-at and interact for one press; 30 ticks deduplicates while keeping tests snappy.
            if (actor.tickCount >= (nextGreeting[actor] ?: 0)) {
                nextGreeting[actor] = actor.tickCount + 30
                val touch = touchPlace(actor, hit)
                val point = hit?.location ?: actor.position().add(0.0, actor.bbHeight * 0.5, 0.0)
                perform(trainer, actor, touch, point)
            }
            InteractionResult.CONSUME
        }
    }

    private fun touchPlace(actor: PokemonEntity, hit: EntityHitResult?): Place {
        val box = actor.boundingBox
        val point = hit?.location ?: actor.position().add(0.0, actor.bbHeight * 0.5, 0.0)
        val normalizedY = ((point.y - box.minY) / box.ysize).coerceIn(0.0, 1.0)
        val towardTouch = Vec3(point.x - actor.x, 0.0, point.z - actor.z)
        val facing = Vec3.directionFromRotation(0f, actor.yRot)
        val facingFront = towardTouch.lengthSqr() > 1.0e-4 &&
            towardTouch.normalize().dot(Vec3(facing.x, 0.0, facing.z).normalize()) > 0.25
        return place(normalizedY, facingFront)
    }
}
