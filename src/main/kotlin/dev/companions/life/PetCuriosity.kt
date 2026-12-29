package dev.companions.life

import dev.companions.Gesture
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.AwayPartners
import dev.companions.PartnerMind
import dev.companions.PartnerMood
import dev.companions.PartnerOrder
import dev.companions.Turn
import dev.companions.serverLevel
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.animal.Cat
import net.minecraft.world.entity.animal.Parrot
import net.minecraft.world.entity.animal.Wolf
import java.util.WeakHashMap

internal object PetCuriosityPolicy {
    fun canStart(ready: Boolean, calm: Boolean, free: Boolean, petNearby: Boolean, offCooldown: Boolean) =
        ready && calm && free && petNearby && offCooldown
}

/** A calm partner notices a nearby cat, wolf, or parrot belonging to its trainer. */
internal object PetCuriosity {
    private const val RANGE = 7.0
    private const val COOLDOWN = 600L
    private val nextScan = WeakHashMap<PokemonEntity, Long>()
    private val cooldownUntil = WeakHashMap<PokemonEntity, Long>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerLifecycleEvents.SERVER_STOPPED.register {
            nextScan.clear()
            cooldownUntil.clear()
        }
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for (trainer in server.playerList.players) {
            if ((now + trainer.id) % 10L != 0L) continue
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                if (actor.level() !== trainer.level() || !actor.isAlive || actor.isRemoved) continue
                if (now < (nextScan[actor] ?: 0L)) continue
                nextScan[actor] = now + 10L

                val pet = nearbyPet(trainer, actor) ?: continue
                val calm = PartnerMind.mood(actor).let { it == null || it == PartnerMood.CALM }
                if (!PetCuriosityPolicy.canStart(
                        ready = PartnerOrder.ready(trainer, actor),
                        calm = calm,
                        free = !Turn.ordered(actor) && !AwayPartners.contains(actor.uuid) && PartnerMind.activity(actor) == null,
                        petNearby = true,
                        offCooldown = now >= (cooldownUntil[actor] ?: 0L),
                    ) || !Turn.take(actor, 40, Gesture.CURIOUS)
                ) continue

                PartnerMind.yieldToOrder(actor)
                actor.lookControl.setLookAt(pet, 35f, 25f)
                pet.lookControl.setLookAt(actor, 35f, 25f)
                val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(trainer) }
                PlayPosableAnimationPacket(actor.id, setOf(Gesture.CURIOUS), emptyList()).sendToPlayers(viewers)
                actor.serverLevel().sendParticles(ParticleTypes.SNEEZE, actor.x, actor.eyeY, actor.z,
                    1, 0.04, 0.03, 0.04, 0.0)
                cooldownUntil[actor] = now + COOLDOWN
            }
        }
    }

    private fun nearbyPet(trainer: ServerPlayer, actor: PokemonEntity): TamableAnimal? {
        val box = actor.boundingBox.inflate(RANGE, 3.0, RANGE)
        return actor.level().getEntitiesOfClass(TamableAnimal::class.java, box) { animal ->
            (animal is Cat || animal is Wolf || animal is Parrot) && animal.isTame &&
                animal.ownerUUID == trainer.uuid && animal.isAlive && !animal.isRemoved &&
                !animal.isInvisible && animal.level() === actor.level() &&
                actor.distanceToSqr(animal) <= RANGE * RANGE && actor.hasLineOfSight(animal)
        }.minByOrNull { actor.distanceToSqr(it) }
    }
}
