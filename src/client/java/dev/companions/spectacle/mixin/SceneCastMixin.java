package dev.companions.spectacle.mixin;

import dev.companions.spectacle.Scenes;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Players who only watch are not in the picture while the camera is away from them. */
@Mixin(EntityRenderDispatcher.class)
abstract class SceneCastMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void companions$scene(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> info) {
        if (Scenes.leavesOut(entity)) info.setReturnValue(false);
    }
}
