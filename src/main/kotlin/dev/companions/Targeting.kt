package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.action.*
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.OwnableEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

fun clipBlock(actor: LivingEntity, from: Vec3, to: Vec3): BlockHitResult =
    actor.level().clip(ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, actor))

// Compatibility alias for existing callers/tests.
fun clip(actor: LivingEntity, from: Vec3, to: Vec3): BlockHitResult = clipBlock(actor, from, to)

internal fun firstBody(
    actor: LivingEntity,
    from: Vec3,
    to: Vec3,
    exclude: Set<LivingEntity> = emptySet(),
): LivingEntity? =
    actor.level().getEntitiesOfClass(LivingEntity::class.java, AABB(from, to).inflate(0.25)) {
        it !== actor && it !is EffectAnchor && it !in exclude && it.isAlive && !it.isSpectator
    }.mapNotNull {
        val box = it.boundingBox.inflate(0.08)
        val hit = if (box.contains(from)) from else box.clip(from, to).orElse(null)
        hit?.let { point -> it to point.distanceToSqr(from) }
    }.minByOrNull { it.second }?.first

sealed interface TargetResolution {
    data class Resolved(
        val target: ActionTarget,
        val hitPos: Vec3,
        val hitNormal: Vec3,
        val blockHit: BlockHitResult?,
        val entity: LivingEntity?,
        val blockState: BlockState?,
    ) : TargetResolution

    data class Rejected(val reasonKey: String, val args: List<Any> = emptyList()) : TargetResolution
}

object Targeting {
    fun resourceKindOf(state: BlockState): ResourceKind? = when {
        state.`is`(BlockTags.LOGS) -> ResourceKind.WOOD
        state.`is`(BlockTags.LEAVES) -> ResourceKind.FOLIAGE
        else -> null
    }

    fun checkEntitySafety(
        owner: ServerPlayer,
        source: LivingEntity,
        candidate: LivingEntity,
        policy: SafetyPolicy,
    ): EntityCheckResult {
        val isPlayer = candidate is Player
        val ownedByOther = (candidate is OwnableEntity && candidate.ownerUUID != null && candidate.ownerUUID != owner.uuid) ||
            (candidate is PokemonEntity && candidate.ownerUUID != null && candidate.ownerUUID != owner.uuid)
        val isAllied = owner.isAlliedTo(candidate) || candidate.isAlliedTo(owner) || source.isAlliedTo(candidate)
        return policy.isEntityAllowed(
            isPlayer = isPlayer,
            isOwnedByOtherPlayer = ownedByOther,
            isAllied = isAllied,
            isInvulnerable = candidate.isInvulnerable,
            isSpectator = candidate.isSpectator,
            isPassengerOrVehicle = candidate.isPassenger || candidate.isVehicle,
        )
    }

    fun resolve(
        owner: ServerPlayer,
        source: LivingEntity,
        spec: MoveSpec,
        policy: SafetyPolicy = SafetyPolicy.SAFE_DEFAULT,
        protection: ProtectionHook = VanillaProtectionHook,
    ): TargetResolution {
        val world = owner.serverLevel()
        val from = SaddleWork.eyePosition(owner)
        val to = from.add(owner.lookAngle.scale(RangePolicy.TRAINER_AIM_RANGE))
        val blockHit = clipBlock(owner, from, to)
        val rayEnd = if (blockHit.type == HitResult.Type.BLOCK) blockHit.location else to

        // Prefer an entity directly under the trainer's crosshair when supported by the move.
        if (TargetKind.ENTITY in spec.supportedTargets) {
            val exclude = if (source !== owner) setOf(owner, source) else setOf(owner)
            val entity = firstBody(owner, from, rayEnd, exclude)
            if (entity != null) {
                val safety = checkEntitySafety(owner, source, entity, policy)
                if (safety != EntityCheckResult.ALLOW) {
                    return TargetResolution.Rejected(safety.messageKey)
                }
                val center = entity.boundingBox.center
                val normal = from.subtract(center).let { if (it.lengthSqr() > 1e-6) it.normalize() else Vec3(0.0, 1.0, 0.0) }
                return TargetResolution.Resolved(
                    target = ActionTarget.EntityTarget(entity.uuid, entity.id, entity.name.string),
                    hitPos = center,
                    hitNormal = normal,
                    blockHit = null,
                    entity = entity,
                    blockState = null,
                )
            }
        }

        if (blockHit.type != HitResult.Type.BLOCK) {
            return TargetResolution.Rejected("msg.companions.target.aim_range", listOf(RangePolicy.TRAINER_AIM_RANGE.toInt()))
        }

        val pos: BlockPos = blockHit.blockPos
        val state = world.getBlockState(pos)
        if (!protection.canActAt(world, owner, pos, mutatesBlock = spec.breaksBlocksWhenEnabled)) {
            return TargetResolution.Rejected("msg.companions.target.protected")
        }

        val normal = Vec3.atLowerCornerOf(blockHit.direction.normal)

        if (TargetKind.BLOCK !in spec.supportedTargets) {
            return TargetResolution.Rejected("msg.companions.target.no_blocks")
        }
        return TargetResolution.Resolved(
            target = ActionTarget.BlockTarget(
                block = BlockCoord(pos.x, pos.y, pos.z),
                faceName = blockHit.direction.getName(),
                hitPos = Vec3d(blockHit.location.x, blockHit.location.y, blockHit.location.z),
            ),
            hitPos = blockHit.location,
            hitNormal = normal,
            blockHit = blockHit,
            entity = null,
            blockState = state,
        )
    }
}
