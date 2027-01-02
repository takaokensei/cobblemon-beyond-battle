package dev.companions.spectacle.mixin;

import dev.companions.spectacle.Scenes;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A scene is framed for one width of view, so it goes there and back to the one the player chose. */
@Mixin(GameRenderer.class)
abstract class SceneFovMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void companions$scene(Camera camera, float partial, boolean chosen, CallbackInfoReturnable<Double> info) {
        if (chosen && Scenes.away()) info.setReturnValue(Scenes.fov(info.getReturnValue()));
    }
}
