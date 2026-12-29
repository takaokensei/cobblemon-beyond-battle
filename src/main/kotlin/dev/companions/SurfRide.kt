package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.isInBattle
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.BlockTags
import net.minecraft.tags.FluidTags
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID

/** Crossing a shore changes the cost of the next step, never the original allowance. */
internal class SurfDistance(power: Float) {
    private var left = 60 + (30 * power.coerceIn(0f, 1f)).toInt()

    fun spend(water: Boolean): Boolean {
        val cost = if (water) 1 else 3
        if (left < cost) return false
        left -= cost
        return true
    }
}

/** Shared by the server and the locally controlled mount. Never boost through a wall or off a ledge. */
object SurfCourse {
    const val ID = "surf_ride"

    fun water(actor: PokemonEntity) = actor.isInWater ||
        actor.level().getFluidState(BlockPos.containing(actor.position().add(0.0, -0.15, 0.0))).`is`(FluidTags.WATER)

    // A horizontal vehicle packet can clear onGround even when the feet still touch the floor.
    fun supported(actor: PokemonEntity) = water(actor) || actor.onGround() ||
        actor.level().getBlockCollisions(actor, actor.boundingBox.move(0.0, -0.08, 0.0)).any()

    fun clear(actor: PokemonEntity, step: Vec3): Boolean {
        val level = actor.level()
        val next = actor.position().add(step)
        val pos = BlockPos.containing(next)
        if (!level.chunkSource.hasChunk(pos.x shr 4, pos.z shr 4) || !level.worldBorder.isWithinBounds(pos)) return false
        val swept = actor.boundingBox.expandTowards(step)
        if (!level.noCollision(actor, swept) ||
            actor.passengers.any { !level.noCollision(it, it.boundingBox.expandTowards(step)) }) return false
        if (level.getEntities(actor, swept.inflate(0.05)) { it.vehicle !== actor && it.isPushable }.isNotEmpty()) return false
        if (level.getBlockStates(swept).anyMatch { it.`is`(BlockTags.FIRE) || it.fluidState.`is`(FluidTags.LAVA) }) return false
        val floor = level.clip(ClipContext(next.add(0.0, 0.25, 0.0), next.add(0.0, -0.65, 0.0),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.WATER, actor))
        return floor.type == HitResult.Type.BLOCK
    }
}

/** A mounted order uses Cobblemon's existing driver and seats. It never forces a mount or dismount. */
internal class SurfRide(val owner: ServerPlayer, val actor: PokemonEntity) {
    companion object {
        fun mount(p: ServerPlayer): PokemonEntity? {
            val a = p.vehicle as? PokemonEntity ?: return null
            return a.takeIf { a.controllingPassenger === p && a.pokemon.getOwnerUUID() == p.uuid &&
                (0..3).any { a.pokemon.moveSet[it]?.name == "surf" } }
        }
    }

    private val id = UUID.randomUUID()
    private var held = 0
    private var age = 0
    private var distance: SurfDistance? = null
    var holding = false
    private val power get() = Timing.held(held)

    fun ready() = mount(owner) === actor && owner.isAlive && !owner.isSpectator && !owner.isInBattle() &&
        actor.isAlive && actor.level() === owner.level() && actor.pokemon.entity === actor &&
        !actor.isBusy && !actor.isBattling && !actor.isEvolving && !actor.isSleeping && actor.beamMode == 0 &&
        !actor.isPassenger && !actor.isUnderWater && !actor.isInLava && SurfCourse.supported(actor)

    fun tick(): Boolean {
        if (!ready()) return false
        if (distance == null && holding && held < Timing.HOLD_MAX_TICKS) {
            held++
            if (held == Timing.HOLD_TAP_TICKS + Timing.HOLD_FULL_TICKS) CompanionMilestones.fullCharge(owner)
            if (held % 2 == 0) send(Phase.AIM, Vec3.ZERO)
            return true
        }
        val water = SurfCourse.water(actor)
        val budget = distance ?: SurfDistance(power).also { distance = it }
        if (!budget.spend(water)) return false
        val heading = Vec3.directionFromRotation(0f, owner.yRot)
        val step = heading.scale((if (water) 0.34 else 0.25) + power * 0.14)
        if (!SurfCourse.clear(actor, step)) return false
        if (age % 12 == 0 && !actor.isSilent) {
            actor.level().playSound(null, actor.blockPosition(),
                if (age == 0) SoundEvents.PLAYER_SPLASH_HIGH_SPEED else SoundEvents.PLAYER_SWIM,
                SoundSource.NEUTRAL, 0.64f, 1.1f - power * 0.22f)
        }
        send(Phase.FIRE, step)
        age++
        return true
    }

    fun stop() = send(Phase.DONE, Vec3.ZERO)

    private fun send(phase: Phase, step: Vec3) {
        val frame = CastFrame(id, actor.id, actor.uuid, SurfCourse.ID, phase, age, held + age,
            actor.position().add(step), step, false, phase == Phase.DONE, power)
        val viewers = PlayerLookup.tracking(actor).toMutableSet()
        viewers.add(owner)
        for (p in viewers) if (ServerPlayNetworking.canSend(p, CastFrame.TYPE)) ServerPlayNetworking.send(p, frame)
    }
}
