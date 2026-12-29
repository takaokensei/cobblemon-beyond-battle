package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource

/** A quiet species cry makes a work action feel like it came from its partner. */
internal object WorkSounds {
    fun play(partner: PokemonEntity, volume: Float = 0.24f) {
        if (partner.isSilent || !partner.isAlive) return
        val species = partner.pokemon.species.resourceIdentifier
        val cry = SoundEvent.createVariableRangeEvent(species.withPath("pokemon.${species.path}.cry"))
        val pitch = 0.94f + partner.level().random.nextFloat() * 0.12f
        partner.level().playSound(null, partner.x, partner.eyeY, partner.z, cry, SoundSource.NEUTRAL, volume, pitch)
    }
}
