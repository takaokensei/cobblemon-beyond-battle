package dev.companions.spectacle.mixin;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import dev.companions.spectacle.PartSize;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cobblemon multiplies sizes, so a clip cannot show a part that the idle pose shrinks to nothing. */
@Mixin(PosableModel.class)
abstract class PartSizeMixin {
    @Inject(method = "applyAnimations", at = @At("TAIL"), remap = false)
    private void companions$sizes(Entity entity, PosableState state, float a, float b, float c, float d, float e, CallbackInfo info) {
        PartSize.apply((PosableModel) (Object) this, state);
    }
}
