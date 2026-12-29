package dev.companions.life

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.Gesture
import dev.companions.PartnerMind
import dev.companions.PartnerMood
import dev.companions.PartnerOrder
import dev.companions.Turn
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.pathfinder.Path
import java.util.WeakHashMap

internal object DeepDarkPolicy {
    private val SCULK_BLOCKS = setOf(
        Blocks.SCULK, Blocks.SCULK_VEIN, Blocks.SCULK_CATALYST,
        Blocks.SCULK_SENSOR, Blocks.CALIBRATED_SCULK_SENSOR, Blocks.SCULK_SHRIEKER
    )

    fun isSculk(block: Block) = block in SCULK_BLOCKS
    fun shouldApproach(distanceSqr: Double) = distanceSqr > 6.25
}

/** A brief quiet pause and approach when an idle partner finds sculk underfoot. */
internal object DeepDark {
    private const val GESTURE_TICKS = 48
    private const val MAX_TICKS = 96
    private const val APPROACH_SPEED = 0.72
    private const val PATH_REFRESH_TICKS = 10
    private const val COOLDOWN_TICKS = 360
    private const val COOLDOWN_VARIANCE = 240

    private class QuietStep(
        val trainer: ServerPlayer,
        val actor: PokemonEntity,
        val wasSilent: Boolean,
        val startedAt: Int,
        val endsAt: Int,
        val moveAt: Int,
        val hold: WalkTarget
    ) {
        var nextPathAt = moveAt
        var path: Path? = null
    }

    private val active = WeakHashMap<PokemonEntity, QuietStep>()
    private val nextAt = WeakHashMap<PokemonEntity, Int>()

    fun tick(trainer: ServerPlayer, actor: PokemonEntity): Boolean {
        active[actor]?.let { return continueStep(it) }
        val now = actor.tickCount
        if (now < (nextAt[actor] ?: now) || !onSculk(actor) || !canStart(trainer, actor)) return false
        if (!Turn.take(actor, MAX_TICKS, "sculk")) return false

        val moveAt = now + 12 + actor.random.nextInt(13)
        val hold = WalkTarget(actor.position(), 0.1f, 1)
        val quiet = QuietStep(trainer, actor, actor.isSilent, now, now + MAX_TICKS, moveAt, hold)
        active[actor] = quiet
        nextAt[actor] = now + COOLDOWN_TICKS + actor.random.nextInt(COOLDOWN_VARIANCE)
        actor.isSilent = true
        actor.navigation.stop()
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, hold, (moveAt - now + 2).toLong())
        dev.companions.Viewers.playGesture(actor, setOf(Gesture.CURIOUS), trainer)
        return true
    }

    fun isActive(actor: PokemonEntity) = actor in active

    fun release(actor: PokemonEntity) {
        val quiet = active.remove(actor) ?: return
        if (!actor.isRemoved) {
            if (actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, quiet.hold))
                actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
            quiet.path?.let { if (actor.navigation.path === it) actor.navigation.stop() }
            actor.isSilent = quiet.wasSilent
        }
        Turn.done(actor)
    }

    private fun continueStep(quiet: QuietStep): Boolean {
        val actor = quiet.actor
        val trainer = quiet.trainer
        val now = actor.tickCount
        if (now >= quiet.endsAt || !canContinue(trainer, actor)) {
            release(actor)
            return false
        }
        if (now < quiet.moveAt) {
            actor.navigation.stop()
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, quiet.hold, (quiet.moveAt - now + 2).toLong())
            return true
        }

        if (!DeepDarkPolicy.shouldApproach(actor.distanceToSqr(trainer))) {
            if (now >= quiet.startedAt + GESTURE_TICKS) {
                release(actor)
                return false
            }
            return true
        }
        if (now >= quiet.nextPathAt) {
            quiet.nextPathAt = now + PATH_REFRESH_TICKS
            val target = WalkTarget(trainer.position(), APPROACH_SPEED.toFloat(), 2)
            quiet.path = if (actor.navigation.moveTo(trainer.x, trainer.y, trainer.z, APPROACH_SPEED))
                actor.navigation.path else null
            quiet.path?.let { actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, target, 14L) }
        }
        return true
    }

    private fun canStart(trainer: ServerPlayer, actor: PokemonEntity) =
        trainer.isAlive && !actor.isRemoved && trainer.level() === actor.level() &&
            PartnerOrder.ready(trainer, actor) && actor.distanceToSqr(trainer) <= 100.0 &&
            PartnerMind.activity(actor) == null && PartnerMind.mood(actor).let { it == null || it == PartnerMood.CALM }

    private fun canContinue(trainer: ServerPlayer, actor: PokemonEntity) =
        trainer.isAlive && !actor.isRemoved && trainer.level() === actor.level() &&
            PartnerOrder.ready(trainer, actor) && PartnerMind.activity(actor) == null &&
            PartnerMind.mood(actor).let { it == null || it == PartnerMood.CALM }

    private fun onSculk(actor: PokemonEntity) = DeepDarkPolicy.isSculk(
        actor.level().getBlockState(actor.blockPosition().below()).block
    )
}
