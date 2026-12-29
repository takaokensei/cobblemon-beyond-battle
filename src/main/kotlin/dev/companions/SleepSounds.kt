package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import java.util.WeakHashMap

internal object SleepSoundPolicy {
    const val CLOSE_DISTANCE_SQR = 49.0

    fun shouldBreathe(isNapping: Boolean, silent: Boolean, sameLevel: Boolean, distanceSquared: Double) =
        isNapping && !silent && sameLevel && distanceSquared <= CLOSE_DISTANCE_SQR

    fun pitch(bodyHeight: Double, variation: Float): Float =
        (1.08f - ((bodyHeight - 1.0).toFloat() * 0.08f) + variation.coerceIn(-0.03f, 0.03f)).coerceIn(0.72f, 1.16f)
}

/** A quiet, occasional breath while an owned partner is taking its nap. */
internal object SleepSounds {
    private val nextAt = WeakHashMap<PokemonEntity, Long>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            val eligible = mutableSetOf<PokemonEntity>()
            for (owner in server.playerList.players) {
                for (pokemon in Cobblemon.storage.getParty(owner)) {
                    val actor = pokemon.entity ?: continue
                    if (!eligible(owner, actor)) continue
                    eligible += actor
                    val due = nextAt.getOrPut(actor) {
                        now + 40L + Math.floorMod(actor.id * 17, 40).toLong()
                    }
                    if (now >= due) {
                        breathe(actor)
                        nextAt[actor] = now + 60L + actor.serverLevel().random.nextInt(41)
                    }
                }
            }
            nextAt.keys.retainAll(eligible)
        }
    }

    private fun eligible(owner: ServerPlayer, actor: PokemonEntity): Boolean =
        SleepSoundPolicy.shouldBreathe(
            PartnerMind.activity(actor) == Pastime.NAP,
            actor.isSilent,
            actor.level() === owner.level(),
            actor.distanceToSqr(owner),
        )

    private fun breathe(actor: PokemonEntity) {
        val variation = (actor.serverLevel().random.nextFloat() - 0.5f) * 0.06f
        val pitch = SleepSoundPolicy.pitch(actor.bbHeight.toDouble(), variation)
        actor.serverLevel().playSound(
            null, actor.x, actor.eyeY, actor.z,
            SoundEvents.HORSE_BREATHE, SoundSource.NEUTRAL, 0.28f, pitch,
        )
    }
}
