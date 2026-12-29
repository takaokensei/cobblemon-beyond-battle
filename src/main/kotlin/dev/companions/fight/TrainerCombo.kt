package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.action.EntityCheckResult
import dev.companions.work.Farmhand
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.HitResult
import java.util.UUID
import kotlin.math.sin

/** One opening per trainer, created only by an actual Companions move. No new client input. */
internal object TrainerCombo {
    private const val WINDOW = 32L
    // Let the normal ten ticks of hurt immunity expire. Never reset a monster's damage timer.
    private const val REPLY = 11L
    private class Opening(
        val owner: ServerPlayer, val partner: PokemonEntity, val target: LivingEntity,
        val expires: Long, val damage: Float, var replyAt: Long? = null,
    ) {
        fun valid(): Boolean =
            Defense.guards(owner) && PartnerOrder.ready(owner, partner) && target.isAlive &&
                target.level() === owner.level() && Defense.isMonster(target, owner) &&
                partner.distanceTo(owner) <= RangePolicy.PARTNER_CONTROL_RANGE &&
                partner.distanceTo(target) <= 10f && owner.distanceTo(target) <= 6f &&
                Targeting.checkEntitySafety(owner, partner, target, Defense.policy(owner)) == EntityCheckResult.ALLOW

        fun clearPath() = clipBlock(partner, partner.eyePosition, target.boundingBox.center).type == HitResult.Type.MISS &&
            Farmhand.canTouch(owner.serverLevel(), owner, target.blockPosition().below())

        fun trail(left: Long) {
            val from = partner.eyePosition
            val to = target.boundingBox.center
            for (part in 0..3) {
                val t = (REPLY - left + part * 0.25) / REPLY
                val point = from.lerp(to, t).add(0.0, 0.55 * sin(Math.PI * t), 0.0)
                owner.serverLevel().sendParticles(ParticleTypes.WAX_ON, point.x, point.y, point.z, 2, 0.045, 0.045, 0.045, 0.01)
            }
        }

        fun strike() {
            if (!clearPath()) return
            // The normal damage event plays MonsterImpact. Do not call Defense.hit and open a second chain.
            if (!target.hurt(partner.damageSources().mobAttack(partner), damage)) return
            target.setLastHurtByPlayer(owner)
            val at = target.boundingBox.center
            val world = owner.serverLevel()
            world.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0)
            world.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.75f, 1.45f)
            if (java.lang.Boolean.getBoolean("companions.trace")) LOG.info("FieldLab trainer combo hit after {} ticks", REPLY)
        }
    }

    private val openings = mutableMapOf<UUID, Opening>()

    fun open(owner: ServerPlayer, partner: PokemonEntity, target: LivingEntity, amount: Float) {
        cancel(owner)
        if (!target.isAlive || !Defense.guards(owner)) return
        openings[owner.uuid] = Opening(owner, partner, target, owner.server.overworld().gameTime + WINDOW,
            (amount * 0.5f).coerceAtMost(6f))
    }

    fun register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register hit@ { target, source, _, amount, blocked ->
            val player = source.directEntity as? ServerPlayer ?: return@hit
            if (blocked || amount <= 0f || !source.`is`(DamageTypes.PLAYER_ATTACK)) return@hit
            val shot = openings[player.uuid] ?: return@hit
            val now = player.server.overworld().gameTime
            if (shot.owner !== player || shot.target !== target || shot.replyAt != null || now > shot.expires ||
                !shot.valid() || !shot.clearPath() || !player.hasLineOfSight(target)) return@hit
            shot.replyAt = now + REPLY
            val at = shot.partner.eyePosition
            player.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 1.65f)
        }
    }

    fun tick(now: Long) {
        for ((id, shot) in openings.toMap()) {
            val due = shot.replyAt
            if (!shot.valid() || now > (due ?: shot.expires)) openings.remove(id)
            else if (due != null) {
                if (now < due) shot.trail(due - now)
                else {
                    openings.remove(id)
                    shot.strike()
                }
            }
        }
    }

    fun cancel(player: ServerPlayer) { openings.remove(player.uuid) }
    fun clear() = openings.clear()
}
