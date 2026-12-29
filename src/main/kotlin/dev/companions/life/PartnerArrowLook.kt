package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.Gesture
import dev.companions.PartnerOrder
import dev.companions.Turn
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.projectile.AbstractArrow
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.Snowball
import java.util.UUID

/** An idle partner tracks its trainer's nearby thrown projectile, then looks back after it lands. */
internal object PartnerArrowLook {
    private const val RANGE = 20.0
    private const val MAX_FOLLOW_TICKS = 60
    private const val LOOK_BACK_TICKS = 18

    private data class Watch(
        val trainer: ServerPlayer,
        val actor: PokemonEntity,
        val projectile: Projectile,
        var age: Int = 0,
        var stillTicks: Int = 0,
        var lookingBack: Int = 0,
    )

    private val watches = mutableMapOf<UUID, Watch>()
    private val cooldownUntil = mutableMapOf<UUID, Long>()

    fun clear() {
        watches.clear()
        cooldownUntil.clear()
    }

    fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        cooldownUntil.entries.removeIf { it.value <= now }
        for ((id, watch) in watches.toMap()) {
            val actor = watch.actor
            if (!PartnerOrder.ready(watch.trainer, actor)) {
                finish(id, watch)
                continue
            }

            if (watch.lookingBack > 0) {
                Turn.hold(actor, 2)
                actor.lookControl.setLookAt(watch.trainer, 35f, 25f)
                if (--watch.lookingBack == 0) finish(id, watch)
                continue
            }

            watch.age++
            if (watch.projectile.isRemoved || watch.projectile.deltaMovement.lengthSqr() < 0.0025) {
                watch.stillTicks++
            } else {
                watch.stillTicks = 0
            }
            if (watch.stillTicks >= 3) {
                watch.lookingBack = LOOK_BACK_TICKS
                cooldownUntil[id] = now + 80
                if (!actor.isSilent) {
                    val viewers = PlayerLookup.tracking(actor).toMutableSet().apply { add(watch.trainer) }
                    PlayPosableAnimationPacket(actor.id, setOf(Gesture.CURIOUS), emptyList()).sendToPlayers(viewers)
                }
                Turn.hold(actor, 2)
                actor.lookControl.setLookAt(watch.trainer, 35f, 25f)
                continue
            }
            if (watch.age >= MAX_FOLLOW_TICKS) {
                finish(id, watch)
                continue
            }
            Turn.hold(actor, 2)
            actor.lookControl.setLookAt(watch.projectile, 35f, 25f)
        }

        for (trainer in server.playerList.players) {
            val projectiles = trainer.level().getEntitiesOfClass(
                Projectile::class.java,
                trainer.boundingBox.inflate(RANGE),
            ) { projectile ->
                (projectile is AbstractArrow || projectile is Snowball) && projectile.owner === trainer && !projectile.isRemoved
            }
            if (projectiles.isEmpty()) continue
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                if (actor.uuid in watches || now < (cooldownUntil[actor.uuid] ?: 0L) ||
                    !PartnerOrder.ready(trainer, actor) || actor.distanceToSqr(trainer) > RANGE * RANGE
                ) continue
                val projectile = projectiles.minByOrNull { it.distanceToSqr(actor) } ?: continue
                if (projectile.distanceToSqr(actor) > RANGE * RANGE || !Turn.take(actor, 2, "watch_arrow")) continue
                watches[actor.uuid] = Watch(trainer, actor, projectile)
            }
        }

    }

    private fun finish(id: UUID, watch: Watch) {
        watches.remove(id, watch)
        if (!Turn.ordered(watch.actor)) Turn.done(watch.actor)
    }
}
