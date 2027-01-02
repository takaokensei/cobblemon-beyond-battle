package dev.companions.spectacle.mixin;

import dev.companions.spectacle.Scenes;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Like F1 while a scene leads the camera. The setting of the player is not touched, so nothing can stay hidden. */
@Mixin(Gui.class)
abstract class SceneHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void companions$scene(GuiGraphics graphics, DeltaTracker ticks, CallbackInfo info) {
        if (Scenes.away()) info.cancel();
    }
}
