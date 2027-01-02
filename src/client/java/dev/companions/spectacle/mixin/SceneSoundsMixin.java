package dev.companions.spectacle.mixin;

import dev.companions.spectacle.Scenes;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A scene has its own sound, so the one the move has elsewhere stays out of it. */
@Mixin(SoundManager.class)
abstract class SceneSoundsMixin {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void companions$scene(SoundInstance sound, CallbackInfo info) {
        if (Scenes.mutes(sound)) info.cancel();
    }
}
