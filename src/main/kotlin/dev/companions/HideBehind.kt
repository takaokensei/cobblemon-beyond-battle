package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.fight.BossReaction
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.phys.Vec3
import java.util.UUID
import java.util.WeakHashMap

internal object HideBehindPolicy {
    const val THREAT_RANGE = 8.0
    const val STRONG_MONSTER_HEALTH = 30f
    const val RETREAT_DISTANCE = 1.8

    fun shouldHide(nature: String, currentHp: Int, maxHp: Int) =
        nature.equals("timid", ignoreCase = true) || MoodPolicy.isLowHealth(currentHp, maxHp)

    fun isThreat(creeper: Boolean, maxHealth: Float, targetsTrainer: Boolean) =
        targetsTrainer || creeper || maxHealth >= STRONG_MONSTER_HEALTH

    fun hidePoint(trainer: Vec3, threat: Vec3): Vec3 {
        val away = Vec3(trainer.x - threat.x, 0.0, trainer.z - threat.z)
        val direction = if (away.lengthSqr() < 1e-6) Vec3(0.0, 0.0, 1.0) else away.normalize()
        return trainer.add(direction.scale(RETREAT_DISTANCE))
    }
}

/** A short, interruptible retreat. It never changes the trainer's order or the world. */
internal object HideBehind {
    private data class Retreat(
        val owner: ServerPlayer,
        val actor: PokemonEntity,
        var expiresAt: Long,
        var nextPathAt: Long,
        var walkTarget: WalkTarget,
    )

    private val retreats = mutableMapOf<UUID, Retreat>()
    private val orderQuietUntil = WeakHashMap<PokemonEntity, Int>()

    fun register() {
        ServerTickEvents.START_SERVER_TICK.register(::tick)
    }

    fun clear() {
        retreats.values.toList().forEach(::stop)
        retreats.clear()
        orderQuietUntil.clear()
    }

    fun forget(owner: ServerPlayer) {
        retreats.values.filter { it.owner === owner }.forEach(::stop)
    }

    /** Called by order runners before they set their own movement target. */
    fun yieldToOrder(actor: PokemonEntity) {
        BossReaction.yieldToOrder(actor)
        PartnerGroup.yieldToOrder(actor)
        val id = actor.uuid
        retreats[id]?.let(::stop)
        orderQuietUntil[actor] = actor.tickCount + 20
    }

    fun isHiding(actor: PokemonEntity) = retreats[actor.uuid]?.actor === actor

    /** Starts or refreshes the retreat; exposed internally so a GameTest can verify the real route. */
    fun retreat(owner: ServerPlayer, actor: PokemonEntity, threat: Vec3, now: Long): Boolean {
        if (!owner.isAlive || owner.isRemoved || actor.level() !== owner.level() ||
            !HideBehindPolicy.shouldHide(actor.pokemon.nature.name.path, actor.pokemon.currentHealth, actor.pokemon.maxHealth) ||
            !PartnerOrder.ready(owner, actor) || Turn.ordered(actor) || actor.distanceTo(owner) > 14.0
        ) return false
        val quietUntil = orderQuietUntil[actor]
        if (quietUntil != null) {
            if (actor.tickCount < quietUntil) return false
            orderQuietUntil.remove(actor)
        }

        val target = retreats[actor.uuid]
        if (target != null && target.actor === actor && target.owner === owner) {
            target.expiresAt = now + lingerTicks(actor)
            if (now >= target.nextPathAt) move(target, threat, now)
            return true
        }

        PartnerMind.yieldToOrder(actor)
        val walk = WalkTarget(HideBehindPolicy.hidePoint(owner.position(), threat), 0.9f, 0)
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, walk, 14L)
        walk.target.currentPosition().let { actor.navigation.moveTo(it.x, it.y, it.z, 0.9) }
        Turn.hold(actor, 20)
        retreats[actor.uuid] = Retreat(owner, actor, now + lingerTicks(actor), now + 8 + Math.floorMod(actor.id, 5), walk)
        return true
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        retreats.values.toList()
            .filter { it.expiresAt < now || !it.actor.isAlive || it.actor.isRemoved || !it.owner.isAlive || it.owner.isRemoved }
            .forEach(::stop)
        if (now % 10L != 0L) return

        for (owner in server.playerList.players) {
            if ((now + owner.id) % 10L != 0L) continue
            if (!owner.isAlive || owner.isRemoved || owner.isSpectator) continue
            val threat = nearestThreat(owner) ?: continue
            val partner = Cobblemon.storage.getParty(owner).mapNotNull { it.entity }
                .filter { it.distanceTo(owner) <= 14.0 }
                .sortedBy { it.distanceToSqr(owner) }
                .firstOrNull { HideBehindPolicy.shouldHide(it.pokemon.nature.name.path, it.pokemon.currentHealth, it.pokemon.maxHealth) }
                ?: continue
            retreat(owner, partner, threat.position(), now)
        }
    }

    private fun nearestThreat(owner: ServerPlayer): Mob? = owner.serverLevel()
        .getEntitiesOfClass(Mob::class.java, owner.boundingBox.inflate(HideBehindPolicy.THREAT_RANGE)) {
            it.isAlive && !it.isRemoved && !BossReaction.isBigMonster(it) && Defense.isMonster(it, owner) &&
                HideBehindPolicy.isThreat(it is Creeper, it.maxHealth, it.target === owner) &&
                clipBlock(owner, owner.eyePosition, it.eyePosition).type == net.minecraft.world.phys.HitResult.Type.MISS
        }.minByOrNull { it.distanceToSqr(owner) }

    private fun move(retreat: Retreat, threat: Vec3, now: Long) {
        val walk = WalkTarget(HideBehindPolicy.hidePoint(retreat.owner.position(), threat), 0.9f, 0)
        retreat.actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, walk, 14L)
        walk.target.currentPosition().let { retreat.actor.navigation.moveTo(it.x, it.y, it.z, 0.9) }
        Turn.hold(retreat.actor, 20)
        retreat.walkTarget = walk
        retreat.nextPathAt = now + 8 + Math.floorMod(retreat.actor.id, 5)
    }

    private fun lingerTicks(actor: PokemonEntity) = 20L + Math.floorMod(actor.id, 21).toLong()

    private fun stop(retreat: Retreat) {
        retreats.remove(retreat.actor.uuid, retreat)
        if (retreat.actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, retreat.walkTarget)) {
            retreat.actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
            retreat.actor.navigation.stop()
        }
    }
}
