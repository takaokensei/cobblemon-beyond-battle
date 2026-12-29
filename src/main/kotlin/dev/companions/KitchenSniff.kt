package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.SingleRecipeInput
import net.minecraft.world.level.block.AbstractFurnaceBlock
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import java.util.WeakHashMap

internal object KitchenSniffPolicy {
    fun cooking(lit: Boolean, edibleResult: Boolean, roomForResult: Boolean) =
        lit && edibleResult && roomForResult
}

/** The idle mind lends us one tick at a time. Never resume after an interruption. */
internal object KitchenSniff {
    private data class Sniff(val stove: BlockPos, val start: Int, val lickAt: Int, var last: Int)
    private val active = WeakHashMap<PokemonEntity, Sniff>()
    private val nextScan = WeakHashMap<PokemonEntity, Int>()

    fun isReacting(actor: PokemonEntity) = PartnerMind.canWonder(actor) &&
        active[actor]?.let { actor.tickCount - it.last in 0..1 } == true

    fun tick(trainer: ServerPlayer, actor: PokemonEntity, presence: PartnerPresence): Boolean {
        val now = actor.tickCount
        val sniff = active[actor] ?: run {
            if (now < (nextScan[actor] ?: 0)) return false
            nextScan[actor] = now + 40 + actor.random.nextInt(21)
            val origin = actor.blockPosition()
            val stove = BlockPos.withinManhattan(origin, 4, 2, 4)
                .firstOrNull { cooking(actor, it) }?.immutable() ?: return false
            nextScan[actor] = now + 400 + actor.random.nextInt(301)
            Sniff(stove, now, 20 + actor.random.nextInt(7), now).also { active[actor] = it }
        }
        val age = now - sniff.start
        if (now - sniff.last > 1 || age >= sniff.lickAt + 8 || !cooking(actor, sniff.stove)) {
            active.remove(actor)
            return false
        }
        sniff.last = now
        Turn.hold(actor, 1)
        val point = Vec3.atCenterOf(sniff.stove)
        val dip = age in 8..11 || age in 15..18
        presence.lookAt(point.add(0.0, if (dip) -0.32 else 0.24, 0.0))
        val lick = age - sniff.lickAt
        if (!actor.isSilent && (age == 9 || lick == 0)) {
            val sound = if (lick == 0) SoundEvents.FOX_EAT else SoundEvents.FOX_SNIFF
            trainer.playNotifySound(sound, SoundSource.NEUTRAL, 0.32f, 1.05f + actor.random.nextFloat() * 0.2f)
        }
        if (lick in 0..4) {
            // Most species have no lick clip. Sweep a small pink arc across the muzzle.
            val forward = actor.lookAngle
            val side = Vec3(-forward.z, 0.0, forward.x).normalize()
            val width = actor.bbWidth.toDouble().coerceIn(0.4, 2.0)
            val t = (lick - 2) / 2.0
            val mouth = actor.eyePosition.add(forward.scale(width * 0.56))
                .add(side.scale(width * 0.16 * t)).add(0.0, -width * (0.08 + 0.1 * t * t), 0.0)
            val pink = DustParticleOptions(Vector3f(1f, 0.28f, 0.42f), 0.42f)
            trainer.serverLevel().sendParticles(trainer, pink, false, mouth.x, mouth.y, mouth.z, 1, 0.0, 0.0, 0.0, 0.0)
        }
        return true
    }

    private fun cooking(actor: PokemonEntity, pos: BlockPos): Boolean {
        val level = actor.serverLevel()
        if (!level.hasChunkAt(pos)) return false
        val state = level.getBlockState(pos)
        if (!state.`is`(Blocks.FURNACE) && !state.`is`(Blocks.SMOKER)) return false
        val center = Vec3.atCenterOf(pos)
        if (actor.distanceToSqr(center) > 16.0 || clipBlock(actor, actor.eyePosition, center).blockPos != pos) return false
        val stove = level.getBlockEntity(pos) as? AbstractFurnaceBlockEntity ?: return false
        val input = SingleRecipeInput(stove.getItem(0))
        val recipes = level.recipeManager
        val recipe = if (state.`is`(Blocks.SMOKER)) recipes.getRecipeFor(RecipeType.SMOKING, input, level).orElse(null)
            else recipes.getRecipeFor(RecipeType.SMELTING, input, level).orElse(null)
        val result = recipe?.value()?.getResultItem(level.registryAccess()) ?: return false
        val output = stove.getItem(2)
        val room = output.isEmpty || (ItemStack.isSameItemSameComponents(output, result) &&
            output.count + result.count <= output.maxStackSize)
        return KitchenSniffPolicy.cooking(state.getValue(AbstractFurnaceBlock.LIT), result.has(DataComponents.FOOD), room)
    }
}
