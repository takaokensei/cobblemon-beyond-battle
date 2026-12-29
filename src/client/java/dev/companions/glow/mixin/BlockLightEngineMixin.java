package dev.companions.glow.mixin;

import dev.companions.glow.PartnerGlow;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockLightEngine.class)
abstract class BlockLightEngineMixin implements PartnerGlow.Emitters {
    @Unique private Long2IntOpenHashMap companions$lights;

    @Inject(method = "getEmission", at = @At("RETURN"), cancellable = true)
    private void companions$emission(long pos, BlockState state, CallbackInfoReturnable<Integer> result) {
        if (companions$lights == null) return;
        int extra = companions$lights.get(pos);
        if (extra > result.getReturnValueI()) result.setReturnValue(extra);
    }

    @Override public void companions$updateLights(Long2IntOpenHashMap next) {
        var engine = (BlockLightEngine) (Object) this;
        var old = companions$lights;
        companions$lights = next.isEmpty() ? null : next;
        // Relight both ends of a move. Vanilla handles occlusion, falloff and existing torches.
        if (old != null) {
            for (long key : old.keySet()) {
                if (!next.containsKey(key)) engine.checkBlock(BlockPos.of(key));
            }
        }
        for (long key : next.keySet()) {
            var pos = BlockPos.of(key);
            // Chunk sync can replace client light data even while a partner stands still.
            if (old == null || old.get(key) != next.get(key) || engine.getLightValue(pos) < next.get(key)) {
                engine.checkBlock(pos);
            }
        }
    }
}
