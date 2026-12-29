package dev.companions.action

/**
 * Explicit server-side safety switches.
 * Every destructive, combat, PvP, PP-consuming, or autonomous capability is OFF by default
 * until the project owner explicitly approves a concrete matrix.
 */
data class SafetyPolicy(
    val allowDamage: Boolean = false,
    val allowFireSpread: Boolean = false,
    val allowBlockBreak: Boolean = false,
    val allowPpConsume: Boolean = false,
    val allowPvp: Boolean = false,
    val allowOtherPlayersPets: Boolean = false,
    val allowGatherMutation: Boolean = false,
    val allowAutonomousCombat: Boolean = false,
) {
    companion object {
        val SAFE_DEFAULT = SafetyPolicy()
    }

    fun isEntityAllowed(
        isPlayer: Boolean,
        isOwnedByOtherPlayer: Boolean,
        isAllied: Boolean,
        isInvulnerable: Boolean,
        isSpectator: Boolean,
        isPassengerOrVehicle: Boolean,
    ): EntityCheckResult = when {
        isSpectator || isInvulnerable -> EntityCheckResult.DENY_INVALID_STATE
        isPlayer && !allowPvp -> EntityCheckResult.DENY_PVP_DISABLED
        isOwnedByOtherPlayer && !allowOtherPlayersPets -> EntityCheckResult.DENY_OTHER_PLAYER_PET
        isAllied -> EntityCheckResult.DENY_ALLIED
        isPassengerOrVehicle -> EntityCheckResult.DENY_MOUNTED
        else -> EntityCheckResult.ALLOW
    }

    fun isGatherAllowed(move: MoveSpec, resource: ResourceKind): GatherCheckResult {
        if (move.causesFireWhenEnabled && resource == ResourceKind.WOOD) {
            return GatherCheckResult.DENY_FIRE_FOR_WOOD
        }
        if (!move.canGather(resource)) {
            return GatherCheckResult.DENY_UNSUPPORTED_MOVE
        }
        return GatherCheckResult.ALLOW_DRY_RUN
    }
}

enum class EntityCheckResult(val messageKey: String) {
    ALLOW(""),
    DENY_INVALID_STATE("msg.companions.entity.invalid_state"),
    DENY_PVP_DISABLED("msg.companions.entity.pvp_disabled"),
    DENY_OTHER_PLAYER_PET("msg.companions.entity.other_pet"),
    DENY_ALLIED("msg.companions.entity.allied"),
    DENY_MOUNTED("msg.companions.entity.mounted"),
}

enum class GatherCheckResult(val messageKey: String) {
    ALLOW_DRY_RUN(""),
    DENY_FIRE_FOR_WOOD("msg.companions.gather.fire_for_wood"),
    DENY_UNSUPPORTED_MOVE("msg.companions.gather.unsupported"),
}
