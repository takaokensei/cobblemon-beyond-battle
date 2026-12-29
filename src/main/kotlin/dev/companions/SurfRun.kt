package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.action.EntityCheckResult
import dev.companions.action.MoveCatalog
import dev.companions.action.SafetyPolicy
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.tags.FluidTags
import net.minecraft.world.entity.Mob
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min

object SurfProfile {
    fun height(power: Float) = 0.46 + 2.04 * power
    fun radius(power: Float) = 0.95 + 1.85 * power
    fun stepAllowed(dy: Double) = dy in -2.0..1.001
    fun reaches(along: Double, across: Double, width: Double, power: Float) =
        abs(along) <= 0.48 + width / 2 && abs(across) <= radius(power) + width / 2
}

/** One immutable heading per release. The client follows the actual front, including early breaks. */
internal class SurfRun(private val actor: PokemonEntity, end: Vec3, private val power: Float) {
    private val world = actor.serverLevel()
    private val delta = end.subtract(actor.position()).multiply(1.0, 0.0, 1.0)
    val direction = if (delta.lengthSqr() > 1e-6) delta.normalize() else Vec3.directionFromRotation(0f, actor.yRot)
    private val length = delta.length().coerceAtMost(MoveCatalog.SURF.sustainRange)
    private val hit = mutableSetOf<UUID>()
    private var broken = false
    private var riding = true
    var front = actor.position()
        private set

    /** Sample sub-block intervals so a tall face cannot be skipped at full speed. */
    private fun floor(at: Vec3): Vec3? {
        val pos = BlockPos.containing(at)
        if (!world.worldBorder.isWithinBounds(pos) || !world.chunkSource.hasChunk(pos.x shr 4, pos.z shr 4)) return null
        val ray = world.clip(ClipContext(at.add(0.0, 1.05, 0.0), at.add(0.0, -2.05, 0.0),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.WATER, actor))
        if (ray.type == HitResult.Type.MISS || !SurfProfile.stepAllowed(ray.location.y - at.y)) return null
        return ray.location
    }

    fun advance(owner: ServerPlayer, slot: Int, policy: SafetyPolicy, age: Int): Boolean {
        if (broken) return false
        val distance = length / MoveCatalog.SURF.emitTicks
        val steps = ceil(distance / 0.24).toInt().coerceAtLeast(1)
        for (i in 1..steps) {
            val next = floor(front.add(direction.scale(distance / steps)))
            if (next == null) {
                broken = true
                break
            }
            front = next
        }
        if (policy.allowDamage && Defense.fights(owner)) sweep(owner, slot, policy)
        if (riding) ride(age)
        if (age >= MoveCatalog.SURF.emitTicks - 1) broken = true
        return broken
    }

    private fun sweep(owner: ServerPlayer, slot: Int, policy: SafetyPolicy) {
        val radius = SurfProfile.radius(power) + 0.5
        val box = AABB(front, front.add(0.0, SurfProfile.height(power), 0.0)).inflate(radius, 0.08, radius)
        for (mob in world.getEntitiesOfClass(Mob::class.java, box)) {
            if (!mob.isAlive || !Defense.isMonster(mob, owner) ||
                Targeting.checkEntitySafety(owner, actor, mob, policy) != EntityCheckResult.ALLOW) continue
            val offset = mob.position().subtract(front)
            val across = offset.x * direction.z - offset.z * direction.x
            if (!SurfProfile.reaches(offset.dot(direction), across, mob.bbWidth.toDouble(), power)) continue
            if (clipBlock(actor, front.add(0.0, 0.32, 0.0), mob.boundingBox.center).type != HitResult.Type.MISS) continue
            if (hit.add(mob.uuid)) {
                Defense.hit(owner, actor, slot, mob, power)
                mob.clearFire()
            }
            val speed = 0.34 + 0.34 * power
            mob.setDeltaMovement(direction.x * speed, mob.deltaMovement.y.coerceAtLeast(0.08), direction.z * speed)
            mob.hasImpulse = true
        }
    }

    /** Stop the rider independently if the shell cannot fit, or anyone is in the way. */
    private fun ride(age: Int) {
        val gap = front.subtract(actor.position()).dot(direction)
        val travel = min(gap - 0.35, 0.76)
        if (travel <= 0.0) return
        val remaining = MoveCatalog.SURF.emitTicks - age
        val step = direction.scale(travel * min(1.0, remaining / 4.0))
        val box = actor.boundingBox
        // A wide shell can reach a step before the middle of the wave does.
        val path = box.expandTowards(step)
        val rise = if (world.noCollision(actor, path)) 0.0 else 1.0
        val swept = path.expandTowards(0.0, rise, 0.0)
        if (!world.worldBorder.isWithinBounds(swept) ||
            !world.noCollision(actor, box.expandTowards(0.0, rise, 0.0)) ||
            !world.noCollision(actor, path.move(0.0, rise, 0.0)) ||
            world.getEntities(actor, swept.inflate(0.05)) { it.isPushable }.isNotEmpty() ||
            world.getBlockStates(swept).anyMatch { it.`is`(BlockTags.FIRE) || it.fluidState.`is`(FluidTags.LAVA) }) {
            riding = false
            return
        }
        actor.setPos(actor.position().add(step).add(0.0, rise, 0.0))
    }
}
