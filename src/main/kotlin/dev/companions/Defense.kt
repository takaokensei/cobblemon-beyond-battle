package dev.companions

import com.cobblemon.mod.common.api.moves.Move
import com.cobblemon.mod.common.api.moves.categories.DamageCategories
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.action.MonsterDamage
import dev.companions.action.MoveCatalog
import dev.companions.action.MoveSpec
import dev.companions.action.SafetyPolicy
import dev.companions.action.TargetKind
import dev.companions.fight.BossReaction
import dev.companions.work.FieldSwitch
import dev.companions.work.say
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.NeutralMob
import net.minecraft.world.entity.OwnableEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.level.GameRules
import net.minecraft.world.phys.HitResult
import java.util.UUID

/**
 * Partners against monsters. A move only hurts what [isMonster] accepts: never players, animals, villagers or
 * Pokémon. When a monster hurts the trainer, the partner answers until it is gone.
 */
object Defense {
    /** Off means that moves are only effects in this world, as before. */
    val RULE: GameRules.Key<GameRules.BooleanValue> =
        GameRuleRegistry.register("companionsFightMonsters", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true))

    /** On a player who does not want the automatic answer. Saved with the player by the game. */
    private const val QUIET = "companions.no_defense"
    private const val MEMORY = 200L

    private class Threat(val mob: Mob, var until: Long, var tryAt: Long = 0)
    private val threats = mutableMapOf<UUID, Threat>()

    fun register() {
        TrainerCombo.register()
        HideBehind.register()
        BossReaction.register()
        ServerLivingEntityEvents.AFTER_DAMAGE.register { hurt, source, _, _, _ ->
            val mob = source.entity as? Mob
            if (hurt is ServerPlayer && mob != null && isMonster(mob, hurt) && guards(hurt)) {
                val now = time(hurt)
                val old = threats[hurt.uuid]
                if (old == null || old.mob === mob || !old.mob.isAlive) threats[hurt.uuid] = Threat(mob, now + MEMORY)
            }
        }
    }

    private fun time(p: ServerPlayer) = p.server.overworld().gameTime

    fun clear() {
        TrainerCombo.clear()
        threats.clear()
        HideBehind.clear()
        BossReaction.clear()
    }
    // The common stop path also releases voluntary activity, even with no explicit order.
    fun forget(p: ServerPlayer) {
        TrainerCombo.cancel(p)
        threats.remove(p.uuid)
        HideBehind.forget(p)
        BossReaction.forget(p)
        PartnerMind.cancel(p)
    }

    fun fights(p: ServerPlayer) = p.serverLevel().gameRules.getBoolean(RULE)
    fun guards(p: ServerPlayer) = fights(p) && QUIET !in p.tags

    fun policy(p: ServerPlayer) = if (fights(p)) SafetyPolicy(allowDamage = true) else SafetyPolicy.SAFE_DEFAULT

    fun choose(p: ServerPlayer, value: Boolean): Int {
        if (value && !fights(p)) {
            p.say("fight_not_allowed")
            return 0
        }
        if (value) p.removeTag(QUIET) else { p.addTag(QUIET); threats.remove(p.uuid); TrainerCombo.cancel(p) }
        p.say(if (value) "guard_on" else "guard_off")
        return 1
    }

    fun allow(p: ServerPlayer, value: Boolean): Int {
        if (!FieldSwitch.mayAllow(p)) {
            p.say("fight_not_allowed")
            return 0
        }
        p.serverLevel().gameRules.getRule(RULE).set(value, p.server)
        p.say(if (value) "fight_allowed" else "fight_forbidden")
        return 1
    }

    fun isMonster(mob: LivingEntity, trainer: ServerPlayer): Boolean {
        if (mob !is Mob || mob !is Enemy || mob is PokemonEntity || mob is OwnableEntity && mob.ownerUUID != null) return false
        // Endermen, zombified piglins and pets with a name are left alone until they turn on the trainer.
        return mob.target === trainer || mob !is NeutralMob && !mob.hasCustomName()
    }

    /** The monster closest to the crosshair, so "ataca" does not need a perfect aim. */
    fun aimed(p: ServerPlayer): Mob? {
        val eye = SaddleWork.eyePosition(p)
        return p.serverLevel().getEntitiesOfClass(Mob::class.java, p.boundingBox.inflate(RangePolicy.TRAINER_AIM_RANGE)) {
            it.isAlive && isMonster(it, p) && it.distanceTo(p) <= RangePolicy.TRAINER_AIM_RANGE &&
                clipBlock(p, eye, it.boundingBox.center).type == HitResult.Type.MISS
        }.map { it to it.boundingBox.center.subtract(eye).normalize().dot(p.lookAngle) }
            .filter { it.second > 0.8 }.maxByOrNull { it.second }?.first
    }

    /** Pauses Cobblemon's own melee, which would walk the partner away in the middle of its move. */
    fun holdBack(partner: PokemonEntity) {
        partner.brain.eraseMemory(MemoryModuleType.ATTACK_TARGET)
        partner.target = null
    }

    /** A monster hurt the trainer a moment ago and is still there. */
    fun inDanger(p: ServerPlayer) = threats[p.uuid]?.let { it.mob.isAlive && it.until >= time(p) } == true && guards(p)

    /** The monster to answer now, if any. */
    fun threat(p: ServerPlayer, now: Long): Mob? {
        val it = threats[p.uuid] ?: return null
        if (now > it.until || !it.mob.isAlive || it.mob.isRemoved || it.mob.level() !== p.level() || !guards(p)) {
            threats.remove(p.uuid)
            return null
        }
        if (now < it.tryAt) return null
        it.tryAt = now + 10
        return it.mob
    }

    /** The strongest known move with an effect, or null when the partner has none that hurts [mob]. */
    fun move(partner: PokemonEntity, mob: LivingEntity): Pair<MoveSpec, Int>? = (0..3).mapNotNull { slot ->
        val move = partner.pokemon.moveSet[slot] ?: return@mapNotNull null
        val spec = MoveCatalog.get(move.name)?.takeIf { TargetKind.ENTITY in it.supportedTargets } ?: return@mapNotNull null
        Triple(spec, slot, damage(partner, move, mob)).takeIf { it.third > 0f }
    }.maxByOrNull { it.third }?.let { it.first to it.second }

    private fun damage(partner: PokemonEntity, move: Move, mob: LivingEntity): Float {
        if (move.damageCategory == DamageCategories.STATUS) return 0f
        if (mob.fireImmune() && move.type.name.equals("fire", true)) return 0f
        val mon = partner.pokemon
        val stat = if (move.damageCategory == DamageCategories.PHYSICAL) mon.attack else mon.specialAttack
        return MonsterDamage.of(move.power, stat)
    }

    /** Lands an ordered move on a monster. Returns null when this target only gets the effect. */
    fun hit(owner: ServerPlayer, partner: PokemonEntity, slot: Int, target: LivingEntity, power: Float = 0f): Float? {
        if (!fights(owner) || !isMonster(target, owner)) return null
        val amount = partner.pokemon.moveSet[slot]?.let { MonsterDamage.held(damage(partner, it, target), power) } ?: return null
        if (amount <= 0f) return 0f
        if (!target.hurt(partner.damageSources().mobAttack(partner), amount)) return 0f
        TrainerCombo.open(owner, partner, target, amount)
        target.setLastHurtByPlayer(owner) // The trainer gets the experience and the drops.
        threats[owner.uuid]?.takeIf { it.mob === target }?.let { it.until = time(owner) + MEMORY }
        return amount
    }
}
