package dev.companions.fight

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.Defense
import dev.companions.Gesture
import dev.companions.PartnerMind
import dev.companions.PartnerOrder
import dev.companions.Turn
import dev.companions.clipBlock
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.boss.wither.WitherBoss
import net.minecraft.world.entity.monster.warden.Warden
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import java.util.WeakHashMap

enum class BossMood { FEAR, ANGER }

object BossReactionPolicy {
    const val DETECT_RANGE = 20.0
    const val CLOSE_DETECT_RANGE = 8.0
    const val PARTNER_RANGE = 16.0
    const val RETREAT_DISTANCE = 2.2
    const val STANDOFF_DISTANCE = 2.0
    const val MIN_BOSS_CLEARANCE = 4.0
    const val REACTION_TICKS = 45
    const val COOLDOWN_TICKS = 200L

    val ANGER_NATURES = setOf(
        "brave", "adamant", "naughty", "bold", "impish",
        "rash", "hasty", "sassy", "lonely", "hardy", "serious",
    )

    val FEAR_NATURES = setOf(
        "timid", "modest", "calm", "gentle", "careful",
        "mild", "quiet", "bashful", "docile", "relaxed",
        "naive", "lax", "quirky", "jolly",
    )

    fun moodForNature(nature: String): BossMood =
        if (nature.lowercase() in ANGER_NATURES) BossMood.ANGER else BossMood.FEAR

    fun isBigMonsterId(entityTypeId: String): Boolean =
        entityTypeId == "minecraft:warden" || entityTypeId == "minecraft:wither"

    fun targetPoint(trainer: Vec3, boss: Vec3, mood: BossMood): Vec3 {
        val toBoss = Vec3(boss.x - trainer.x, 0.0, boss.z - trainer.z)
        val dist = toBoss.length()
        val dir = if (dist < 1e-6) Vec3(0.0, 0.0, 1.0) else toBoss.scale(1.0 / dist)
        return when (mood) {
            BossMood.FEAR -> trainer.subtract(dir.scale(RETREAT_DISTANCE))
            BossMood.ANGER -> {
                val advance = minOf(STANDOFF_DISTANCE, maxOf(0.5, dist - MIN_BOSS_CLEARANCE))
                trainer.add(dir.scale(advance))
            }
        }
    }
}

/**
 * Special partner reaction to a Warden or a Wither: fear (tremble and back behind the trainer)
 * or anger (bristle, hop and step in front of the trainer), chosen by the partner's nature.
 */
object BossReaction {
    private data class Active(
        val owner: ServerPlayer,
        val actor: PokemonEntity,
        val boss: Mob,
        val mood: BossMood,
        val expiresAt: Long,
        var nextPulseAt: Long,
        val walkTarget: WalkTarget,
    )

    private val active = mutableMapOf<UUID, Active>()
    private val cooldownUntil = WeakHashMap<PokemonEntity, Long>()
    private val orderQuietUntil = WeakHashMap<PokemonEntity, Int>()

    fun register() {
        ServerTickEvents.START_SERVER_TICK.register(::tick)
    }

    fun clear() {
        active.values.toList().forEach(::stop)
        active.clear()
        cooldownUntil.clear()
        orderQuietUntil.clear()
    }

    fun forget(owner: ServerPlayer) {
        active.values.filter { it.owner === owner }.forEach(::stop)
    }

    fun yieldToOrder(actor: PokemonEntity) {
        active[actor.uuid]?.let(::stop)
        orderQuietUntil[actor] = actor.tickCount + 20
    }

    fun isReacting(actor: PokemonEntity): Boolean = active[actor.uuid]?.actor === actor

    fun currentMood(actor: PokemonEntity): BossMood? =
        active[actor.uuid]?.takeIf { it.actor === actor }?.mood

    fun isBigMonster(entity: LivingEntity): Boolean =
        entity is Warden || entity is WitherBoss

    /** Starts a reaction to a Warden or Wither if eligible; returns the mood shown or null. */
    fun react(owner: ServerPlayer, actor: PokemonEntity, boss: Mob, now: Long): BossMood? {
        if (!owner.isAlive || owner.isRemoved || owner.isSpectator) return null
        if (!actor.isAlive || actor.isRemoved || actor.level() !== owner.level()) return null
        if (!boss.isAlive || boss.isRemoved || boss.level() !== owner.level()) return null
        if (!isBigMonster(boss) || !Defense.isMonster(boss, owner)) return null
        if (!PartnerOrder.ready(owner, actor) || Turn.ordered(actor)) return null
        if (actor.distanceTo(owner) > BossReactionPolicy.PARTNER_RANGE) return null
        if (active[actor.uuid]?.actor === actor) return null
        val quietUntil = orderQuietUntil[actor]
        if (quietUntil != null) {
            if (actor.tickCount < quietUntil) return null
            orderQuietUntil.remove(actor)
        }
        val nextAllowed = cooldownUntil[actor] ?: 0L
        if (now < nextAllowed) return null
        Turn.hold(actor, BossReactionPolicy.REACTION_TICKS)

        val mood = BossReactionPolicy.moodForNature(actor.pokemon.nature.name.path)
        PartnerMind.yieldToOrder(actor)

        val dest = BossReactionPolicy.targetPoint(owner.position(), boss.position(), mood)
        val walk = WalkTarget(dest, 1.05f, 0)
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, walk, 24L)
        actor.navigation.moveTo(dest.x, dest.y, dest.z, 1.05)
        actor.lookControl.setLookAt(boss, 50f, 35f)

        val level = owner.serverLevel()
        when (mood) {
            BossMood.FEAR -> {
                if (!actor.isSilent) {
                    dev.companions.Viewers.playGesture(actor, linkedSetOf(Gesture.SHAKE, "cry"), owner)
                }
                emitParticles(level, owner, actor, BossMood.FEAR)
                owner.displayClientMessage(
                    Component.translatable("boss.companions.fear", actor.pokemon.getDisplayName(), boss.displayName),
                    true,
                )
            }
            BossMood.ANGER -> {
                if (actor.onGround()) actor.jumpControl.jump()
                if (!actor.isSilent) {
                    dev.companions.Viewers.playGesture(actor, linkedSetOf(Gesture.CURIOUS, "cry"), owner)
                }
                emitParticles(level, owner, actor, BossMood.ANGER)
                owner.displayClientMessage(
                    Component.translatable("boss.companions.anger", actor.pokemon.getDisplayName(), boss.displayName),
                    true,
                )
            }
        }

        val expiresAt = now + BossReactionPolicy.REACTION_TICKS
        active[actor.uuid] = Active(owner, actor, boss, mood, expiresAt, now + 10L, walk)
        cooldownUntil[actor] = expiresAt + BossReactionPolicy.COOLDOWN_TICKS
        return mood
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for (entry in active.values.toList()) {
            if (now >= entry.expiresAt ||
                !entry.actor.isAlive || entry.actor.isRemoved ||
                !entry.owner.isAlive || entry.owner.isRemoved ||
                !entry.boss.isAlive || entry.boss.isRemoved ||
                Turn.ordered(entry.actor) || !PartnerOrder.ready(entry.owner, entry.actor)
            ) {
                stop(entry)
                continue
            }
            entry.actor.lookControl.setLookAt(entry.boss, 45f, 30f)
            if (now >= entry.nextPulseAt) {
                emitParticles(entry.owner.serverLevel(), entry.owner, entry.actor, entry.mood)
                entry.nextPulseAt = now + 12L
            }
        }

        if (now % 10L != 0L) return
        for (owner in server.playerList.players) {
            if (!owner.isAlive || owner.isRemoved || owner.isSpectator) continue
            val boss = nearestBigMonster(owner) ?: continue
            val partners = Cobblemon.storage.getParty(owner)
                .mapNotNull { it.entity }
                .filter { it.distanceTo(owner) <= BossReactionPolicy.PARTNER_RANGE }
                .sortedBy { it.distanceToSqr(owner) }
            for (partner in partners) {
                react(owner, partner, boss, now)
            }
        }
    }

    private fun nearestBigMonster(owner: ServerPlayer): Mob? = owner.serverLevel()
        .getEntitiesOfClass(Mob::class.java, owner.boundingBox.inflate(BossReactionPolicy.DETECT_RANGE)) {
            it.isAlive && !it.isRemoved && isBigMonster(it) && Defense.isMonster(it, owner) &&
                (it.distanceTo(owner) <= BossReactionPolicy.CLOSE_DETECT_RANGE ||
                    clipBlock(owner, owner.eyePosition, it.eyePosition).type == HitResult.Type.MISS)
        }.minByOrNull { it.distanceToSqr(owner) }

    private fun emitParticles(level: ServerLevel, owner: ServerPlayer, actor: PokemonEntity, mood: BossMood) {
        val top = actor.boundingBox.maxY + 0.12
        when (mood) {
            BossMood.FEAR -> {
                level.sendParticles(owner, ParticleTypes.CLOUD, false,
                    actor.x, actor.boundingBox.minY + 0.15, actor.z, 4, 0.18, 0.08, 0.18, 0.02)
                level.sendParticles(owner, ParticleTypes.SPLASH, false,
                    actor.x, top, actor.z, 5, 0.20, 0.10, 0.20, 0.04)
            }
            BossMood.ANGER -> {
                level.sendParticles(owner, ParticleTypes.ANGRY_VILLAGER, false,
                    actor.x, top, actor.z, 5, 0.25, 0.15, 0.25, 0.02)
                level.sendParticles(owner, ParticleTypes.SMOKE, false,
                    actor.x, actor.eyeY, actor.z, 4, 0.18, 0.10, 0.18, 0.02)
            }
        }
    }

    private fun stop(entry: Active) {
        active.remove(entry.actor.uuid, entry)
        Turn.done(entry.actor)
        if (!entry.actor.isRemoved && entry.actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, entry.walkTarget)) {
            entry.actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
            entry.actor.navigation.stop()
        }
    }
}
