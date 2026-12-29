package dev.companions.mixin;

import dev.companions.VoiceHud;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the original Fabric message event available to other mods. Only replace our own overlay. */
@Mixin(Gui.class)
abstract class AnswerOverlayMixin {
    // Shared common refmap. Match both the development and intermediary 1.21.1 names.
    @Inject(method = {"setOverlayMessage", "method_1758"}, remap = false, at = @At("HEAD"), cancellable = true)
    private void companions$reply(Component message, boolean animate, CallbackInfo ci) {
        if (VoiceHud.INSTANCE.reply(message)) ci.cancel();
    }
}
