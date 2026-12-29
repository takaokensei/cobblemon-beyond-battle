package dev.companions.work

import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ItemParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity
import net.minecraft.world.level.block.state.BlockState

/** A planting trip reserves soil, never inventory. The preview is a particle, not a second item. */
internal class Sowing private constructor(
    val chest: BlockPos,
    val plot: BlockPos,
    private val source: RandomizableContainerBlockEntity,
    private val slot: Int,
    private val seed: ItemStack,
    private val crop: BlockState,
) {
    var collected = false
        private set

    fun visit(farm: Farmhand): Boolean {
        val world = farm.owner.serverLevel()
        if (!Farmhand.validChest(world, farm.owner, chest) || world.getBlockEntity(chest) !== source ||
            !source.canOpen(farm.owner) || source.lootTable != null) return false
        val stack = source.getItem(slot)
        if (stack.isEmpty || !ItemStack.isSameItemSameComponents(stack, seed)) return false
        if (!collected) {
            collected = true
            preview(farm)
            return true
        }

        if (!available(farm, world, plot, crop)) return false
        // Commit synchronously on the server. A stopped trip or a newly occupied plot costs nothing.
        if (!world.setBlock(plot, crop, 3)) return false
        stack.shrink(1)
        source.setChanged()
        world.sendParticles(ParticleTypes.HAPPY_VILLAGER, plot.x + 0.5, plot.y + 0.22, plot.z + 0.5, 6, 0.22, 0.1, 0.22, 0.0)
        world.playSound(null, plot, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 0.8f, 1.1f)
        return false
    }

    fun preview(farm: Farmhand) {
        val actor = farm.actor
        farm.owner.serverLevel().sendParticles(ItemParticleOption(ParticleTypes.ITEM, seed),
            actor.x, actor.eyeY, actor.z, 4, 0.15, 0.09, 0.15, 0.02)
    }

    companion object {
        private fun available(farm: Farmhand, world: ServerLevel, plot: BlockPos, crop: BlockState): Boolean =
            world.isPositionEntityTicking(plot) && world.isEmptyBlock(plot) &&
                world.getBlockState(plot.below()).block == Blocks.FARMLAND && crop.canSurvive(world, plot) &&
                farm.team?.canClaimBlock(farm.actor.pokemon.uuid, plot) != false &&
                Farmhand.canTouch(world, farm.owner, plot.below()) && Farmhand.canTouch(world, farm.owner, plot)

        fun plan(farm: Farmhand, chest: BlockPos, skip: BlockPos?): Sowing? {
            val world = farm.owner.serverLevel()
            // Only read the checked half of a double chest. Never generate loot by scouting a container.
            val source = world.getBlockEntity(chest) as? RandomizableContainerBlockEntity ?: return null
            if (source.lootTable != null || !source.canOpen(farm.owner)) return null
            val center = BlockPos.containing(farm.center)
            for (slot in 0 until source.containerSize) {
                val stack = source.getItem(slot)
                if (stack.isEmpty) continue
                val crop = when (stack.item) {
                    Items.WHEAT_SEEDS -> Blocks.WHEAT
                    Items.BEETROOT_SEEDS -> Blocks.BEETROOTS
                    Items.CARROT -> Blocks.CARROTS
                    Items.POTATO -> Blocks.POTATOES
                    else -> continue
                }.defaultBlockState()
                val plot = BlockPos.betweenClosed(center.offset(-6, -1, -6), center.offset(6, 2, 6))
                    .asSequence().filter { it != skip && available(farm, world, it, crop) }
                    .map { it.immutable() }.minByOrNull { it.distSqr(center) } ?: return null
                if (farm.team?.claimBlock(farm.actor.pokemon.uuid, plot) == false) return null
                return Sowing(chest, plot, source, slot, stack.copyWithCount(1), crop)
            }
            return null
        }
    }
}
