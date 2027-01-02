package dev.companions.spectacle.mixin;

import dev.companions.spectacle.Scenes;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The hand of the player stays out of a scene that is seen from elsewhere. */
@Mixin(GameRenderer.class)
abstract class SceneHandMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void companions$scene(Camera camera, float partial, Matrix4f view, CallbackInfo info) {
        if (Scenes.away()) info.cancel();
    }
}
