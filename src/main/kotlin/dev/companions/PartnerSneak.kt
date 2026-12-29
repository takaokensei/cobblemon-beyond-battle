package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Pose

/** Mirrors a trainer's crouch with one calm nearby partner, without taking over an order. */
internal object PartnerSneak {
    private val crouching = mutableSetOf<PokemonEntity>()
    private val following = mutableSetOf<PokemonEntity>()

    fun tick(server: MinecraftServer, isOrdered: (PokemonEntity) -> Boolean) {
        val wanted = mutableMapOf<PokemonEntity, ServerPlayer>()
        for (trainer in server.playerList.players) {
            if (!trainer.isShiftKeyDown) continue
            val partner = com.cobblemon.mod.common.Cobblemon.storage.getParty(trainer).asSequence()
                .mapNotNull { it.entity }
                .filter { it.distanceToSqr(trainer) <= 144.0 && PartnerOrder.ready(trainer, it) }
                .filter { !isOrdered(it) }
                .filter { PartnerMind.mood(it).let { mood -> mood == null || mood == PartnerMood.CALM } }
                .minByOrNull { it.distanceToSqr(trainer) } ?: continue
            wanted[partner] = trainer
        }

        for (partner in crouching - wanted.keys) {
            partner.setShiftKeyDown(false)
            partner.setPose(Pose.STANDING)
            if (following.remove(partner) && !isOrdered(partner)) partner.navigation.stop()
        }
        crouching.retainAll(wanted.keys)

        for ((partner, trainer) in wanted) {
            partner.setShiftKeyDown(true)
            partner.setPose(Pose.CROUCHING)
            crouching += partner
            if (partner.distanceToSqr(trainer) > 6.25 && partner.navigation.isDone) {
                if (partner.navigation.moveTo(trainer, 0.55)) following += partner
            } else if (partner.distanceToSqr(trainer) <= 6.25 && following.remove(partner)) {
                partner.navigation.stop()
            }
        }
    }
}
