package dev.companions.action

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer

/**
 * Extension point for land-protection mods (FTB Chunks, Flan, GOML, etc.) without hard dependencies.
 */
fun interface ProtectionHook {
    fun canActAt(world: ServerLevel, owner: ServerPlayer, pos: BlockPos, mutatesBlock: Boolean): Boolean
}

object VanillaProtectionHook : ProtectionHook {
    override fun canActAt(world: ServerLevel, owner: ServerPlayer, pos: BlockPos, mutatesBlock: Boolean): Boolean {
        if (!world.worldBorder.isWithinBounds(pos)) return false
        if (!mutatesBlock) return true
        if (world.server.isUnderSpawnProtection(world, pos, owner)) return false
        return world.mayInteract(owner, pos)
    }
}
