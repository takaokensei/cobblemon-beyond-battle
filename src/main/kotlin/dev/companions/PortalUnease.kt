package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal enum class PortalResponse { HESITATE, DRAWN }

/** Brief, non-invasive reactions to a visible Nether portal during idle partner time. */
internal object PortalUnease {
    private const val REACTION_TICKS = 34
    private const val RETRY_TICKS = 100
    private const val COOLDOWN_TICKS = 240
    private const val PORTAL_RANGE_SQR = 36.0

    private data class Reaction(
        val portal: BlockPos,
        val response: PortalResponse,
        val until: Int,
        val hold: WalkTarget
    )

    private val reactions = WeakHashMap<PokemonEntity, Reaction>()
    private val nextScan = WeakHashMap<PokemonEntity, Int>()

    fun response(types: Iterable<String>): PortalResponse =
        if (types.any { it == "fire" || it == "ghost" || it == "dark" }) PortalResponse.DRAWN
        else PortalResponse.HESITATE

    fun isReacting(actor: PokemonEntity) = reactions.containsKey(actor)
    fun isDrawn(actor: PokemonEntity) = reactions[actor]?.response == PortalResponse.DRAWN

    /** Returns true while this brief attention owns the idle partner's body. */
    fun tick(trainer: ServerPlayer, actor: PokemonEntity, presence: PartnerPresence): Boolean {
        val now = actor.tickCount
        val active = reactions[actor]
        if (active != null) {
            if (now >= active.until || !actor.level().getBlockState(active.portal).`is`(Blocks.NETHER_PORTAL)) {
                release(actor)
                return false
            }
            holdAndLook(trainer, actor, presence, active)
            return true
        }
        if (now < (nextScan[actor] ?: now)) return false
        val portal = nearestVisiblePortal(actor)
        if (portal == null) {
            nextScan[actor] = now + RETRY_TICKS + Math.floorMod(actor.id, 23)
            return false
        }
        val response = response(actor.pokemon.types.map { it.showdownId })
        val reaction = Reaction(portal, response, now + REACTION_TICKS, WalkTarget(actor.position(), 0.1f, 1))
        reactions[actor] = reaction
        nextScan[actor] = now + COOLDOWN_TICKS + Math.floorMod(actor.id, 31)
        holdAndLook(trainer, actor, presence, reaction)
        if (response == PortalResponse.DRAWN) {
            trainer.serverLevel().sendParticles(ParticleTypes.PORTAL,
                actor.x, actor.eyeY, actor.z, 5, 0.14, 0.10, 0.14, 0.02)
        }
        return true
    }

    fun release(actor: PokemonEntity) {
        val active = reactions.remove(actor) ?: return
        if (!actor.isRemoved && actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, active.hold))
            actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
    }

    private fun holdAndLook(
        trainer: ServerPlayer,
        actor: PokemonEntity,
        presence: PartnerPresence,
        reaction: Reaction
    ) {
        actor.navigation.stop()
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, reaction.hold, 5L)
        val point = if (reaction.response == PortalResponse.DRAWN) Vec3.atCenterOf(reaction.portal) else trainer.eyePosition
        presence.lookAt(point)
    }

    private fun nearestVisiblePortal(actor: PokemonEntity): BlockPos? {
        val level = actor.level()
        val origin = actor.blockPosition()
        var nearest: BlockPos? = null
        var distance = PORTAL_RANGE_SQR
        for (pos in BlockPos.betweenClosed(origin.offset(-3, -1, -3), origin.offset(3, 1, 3))) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).`is`(Blocks.NETHER_PORTAL)) continue
            val point = Vec3.atCenterOf(pos)
            val nextDistance = actor.distanceToSqr(point)
            if (nextDistance > distance || clipBlock(actor, actor.eyePosition, point).type != HitResult.Type.MISS) continue
            nearest = pos.immutable()
            distance = nextDistance
        }
        return nearest
    }
}
