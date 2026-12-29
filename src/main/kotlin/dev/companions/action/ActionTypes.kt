package dev.companions.action

import java.util.UUID

enum class MoveMechanism {
    BEAM,
    PROJECTILE,
    CONTACT,
    AREA,
    UTILITY,
}

enum class TargetKind {
    BLOCK,
    ENTITY,
    AREA,
    GATHER,
}

enum class ResourceKind {
    WOOD,
    FOLIAGE,
    MINERAL,
    CROP,
}

enum class GatherStage {
    APPROACH_RESOURCE,
    PERFORM_TASK,
    COLLECT_DROPS,
    RETURN_TO_TRAINER,
    DELIVER_TO_INVENTORY,
    COMPLETE,
}

data class Vec3d(val x: Double, val y: Double, val z: Double)

data class BlockCoord(val x: Int, val y: Int, val z: Int)

sealed interface ActionTarget {
    val kind: TargetKind

    data class EntityTarget(
        val entityUuid: UUID,
        val entityId: Int,
        val label: String,
    ) : ActionTarget {
        override val kind: TargetKind = TargetKind.ENTITY
    }

    data class BlockTarget(
        val block: BlockCoord,
        val faceName: String,
        val hitPos: Vec3d,
    ) : ActionTarget {
        override val kind: TargetKind = TargetKind.BLOCK
    }

    data class AreaTarget(
        val center: Vec3d,
        val radius: Double,
    ) : ActionTarget {
        override val kind: TargetKind = TargetKind.AREA
    }

    data class GatherTarget(
        val block: BlockCoord,
        val faceName: String,
        val hitPos: Vec3d,
        val resourceKind: ResourceKind,
    ) : ActionTarget {
        override val kind: TargetKind = TargetKind.GATHER
    }
}

/**
 * Data-driven specification for a companion field action/move.
 * All destructive capabilities remain gated by [SafetyPolicy.SAFE_DEFAULT].
 */
data class MoveSpec(
    val id: String,
    val displayNamePtBr: String,
    val mechanism: MoveMechanism,
    val minRange: Double,
    val maxRange: Double,
    val sustainRange: Double,
    val approachMaxRange: Double,
    val supportedTargets: Set<TargetKind>,
    val allowedGatherKinds: Set<ResourceKind>,
    val allowedBlockTags: Set<String>,
    val chargeTicks: Int,
    val emitTicks: Int,
    val contactDelayTicks: Int,
    val restTicks: Int,
    val cooldownTicks: Int,
    val causesFireWhenEnabled: Boolean,
    val breaksBlocksWhenEnabled: Boolean,
    val cobblemonMoveNames: Set<String>,
    /** Played by Cobblemon's own action effect instead of the custom client visuals. */
    val officialEffect: Boolean = false,
) {
    init {
        require(id.isNotBlank()) { "Move id cannot be blank" }
        require(minRange >= 0.0 && maxRange > minRange && sustainRange >= maxRange && approachMaxRange >= maxRange) {
            "Invalid range ordering for move '$id'"
        }
        require(chargeTicks >= 0 && emitTicks > 0 && contactDelayTicks in 0 until emitTicks && restTicks >= 0) {
            "Invalid timing for move '$id'"
        }
    }

    val castDurationTicks: Int get() = chargeTicks + emitTicks + restTicks
    val contactOffsetFromCharge: Int get() = chargeTicks + contactDelayTicks

    fun canGather(resource: ResourceKind): Boolean = resource in allowedGatherKinds
}
