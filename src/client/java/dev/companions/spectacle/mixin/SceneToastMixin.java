package dev.companions.spectacle.mixin;

import dev.companions.spectacle.Scenes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** New messages in the corner wait until the scene is over. */
@Mixin(ToastComponent.class)
abstract class SceneToastMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void companions$scene(GuiGraphics graphics, CallbackInfo info) {
        if (Scenes.away()) info.cancel();
    }
}
