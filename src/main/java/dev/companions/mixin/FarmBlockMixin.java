package dev.companions.mixin;

import dev.companions.work.WetSoil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FarmBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Soil a partner watered behaves as if water were near, until it wears off. */
@Mixin(FarmBlock.class)
abstract class FarmBlockMixin {
    @Inject(method = "isNearWater", at = @At("HEAD"), cancellable = true)
    private static void companions$watered(LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> wet) {
        if (level instanceof ServerLevel world && WetSoil.isWet(world, pos)) wet.setReturnValue(true);
    }
}
