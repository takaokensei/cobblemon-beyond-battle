package dev.companions.life

import dev.companions.serverLevel
import dev.companions.PartnerMood
import dev.companions.Turn
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.PartnerMind
import dev.companions.PartnerOrder
import dev.companions.PartnerPresence
import dev.companions.clipBlock
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal enum class FindBeat { TARGET, TRAINER, CALL }

internal object SharedFindPolicy {
    fun beat(age: Int): FindBeat = when {
        age < 12 -> FindBeat.TARGET
        age < 22 -> FindBeat.TRAINER
        else -> FindBeat.CALL
    }

    fun canStart(ready: Boolean, calm: Boolean, nearby: Boolean, offCooldown: Boolean) =
        ready && calm && nearby && offCooldown
}

/** A short, visible point of interest gets one look, one look back, and one native cry. */
internal object PartnerSharedFind {
    private const val RANGE = 7.0
    private const val COOLDOWN = 600
    private val nextScan = WeakHashMap<PokemonEntity, Int>()
    private val cooldownUntil = WeakHashMap<PokemonEntity, Int>()
    private val notices = WeakHashMap<PokemonEntity, Notice>()
    private val completed = WeakHashMap<PokemonEntity, Int>()

    private class Notice(val trainer: ServerPlayer, val target: Vec3, val presence: PartnerPresence, val startedAt: Int)

    fun register() {
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) finish(entity)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            notices.keys.toList().forEach(::finish)
            nextScan.clear()
            cooldownUntil.clear()
            completed.clear()
        }
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            for (trainer in server.playerList.players) {
                for (pokemon in Cobblemon.storage.getParty(trainer)) {
                    val actor = pokemon.entity ?: continue
                    val notice = notices[actor]
                    if (notice != null) {
                        advance(actor, notice)
                        continue
                    }
                    if ((now + trainer.id) % 10L != 0L || actor.tickCount < (nextScan[actor] ?: 0)) continue
                    nextScan[actor] = actor.tickCount + 10
                    val calm = PartnerMind.activity(actor) == null && PartnerMind.mood(actor).let { it == null || it == PartnerMood.CALM } &&
                        Turn.free(actor)
                    if (!SharedFindPolicy.canStart(
                            PartnerOrder.ready(trainer, actor), calm, actor.distanceToSqr(trainer) <= 49.0,
                            actor.tickCount >= (cooldownUntil[actor] ?: 0),
                        )) continue
                    find(trainer, actor)?.let { point ->
                        if (!PartnerMind.beginSharedFind(actor, trainer.uuid)) return@let
                        if (Turn.take(actor, 40, "shared_find"))
                            notices[actor] = Notice(trainer, point, PartnerPresence(trainer, actor), actor.tickCount)
                        else PartnerMind.endSharedFind(actor)
                    }
                }
            }
        }
    }

    private fun advance(actor: PokemonEntity, notice: Notice) {
        if (!PartnerOrder.ready(notice.trainer, actor) || !PartnerMind.continuesSharedFind(actor)) {
            finish(actor)
            return
        }
        when (SharedFindPolicy.beat(actor.tickCount - notice.startedAt)) {
            FindBeat.TARGET -> notice.presence.lookAt(notice.target)
            FindBeat.TRAINER -> notice.presence.lookAt(notice.trainer.eyePosition)
            FindBeat.CALL -> {
                if (!actor.isSilent) {
                    dev.companions.Viewers.playGesture(actor, setOf("cry"), notice.trainer)
                    actor.cry()
                }
                completed[actor] = (completed[actor] ?: 0) + 1
                cooldownUntil[actor] = actor.tickCount + COOLDOWN
                finish(actor)
            }
        }
    }

    private fun finish(actor: PokemonEntity) {
        notices.remove(actor)?.presence?.release()
        PartnerMind.endSharedFind(actor)
    }

    private fun find(trainer: ServerPlayer, actor: PokemonEntity): Vec3? {
        val level = trainer.serverLevel()
        val origin = actor.blockPosition()
        val candidates = mutableListOf<Pair<Vec3, BlockPos?>>()
        for (pos in BlockPos.betweenClosed(origin.offset(-3, -1, -3), origin.offset(3, 1, 3))) {
            if (!level.hasChunkAt(pos)) continue
            val state = level.getBlockState(pos)
            val interesting = state.`is`(Blocks.CHEST) || state.`is`(Blocks.TRAPPED_CHEST) || state.`is`(Blocks.ENDER_CHEST) ||
                state.`is`(BlockTags.DIAMOND_ORES) || state.`is`(BlockTags.EMERALD_ORES) ||
                state.`is`(BlockTags.GOLD_ORES) || state.`is`(Blocks.ANCIENT_DEBRIS)
            if (interesting) candidates += Vec3.atCenterOf(pos) to pos.immutable()
        }
        val box = actor.boundingBox.inflate(RANGE, 3.0, RANGE)
        level.getEntitiesOfClass(PokemonEntity::class.java, box) { other ->
            other !== actor && other.ownerUUID == null && other.pokemon.shiny &&
                other.isAlive && !other.isRemoved && !other.isInvisible && actor.hasLineOfSight(other)
        }.forEach { candidates += it.boundingBox.center to null }

        return candidates.asSequence()
            .filter { (target, _) -> actor.distanceToSqr(target) <= RANGE * RANGE }
            .filter { (target, block) ->
                val hit = clipBlock(actor, actor.eyePosition, target)
                hit.type == HitResult.Type.MISS || block != null && hit.blockPos == block
            }
            .minByOrNull { (target, _) -> actor.distanceToSqr(target) }
            ?.first
    }

    fun isNoticing(actor: PokemonEntity) = actor in notices
    fun noticedCount(actor: PokemonEntity) = completed[actor] ?: 0
}
