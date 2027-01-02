package dev.companions.spectacle.mixin;

import com.cobblemon.mod.common.client.net.effect.SpawnSnowstormEntityParticleHandler;
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormEntityParticlePacket;
import dev.companions.spectacle.Scenes;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A scene draws its move itself. Without one, Cobblemon's particles play as always. */
@Mixin(value = SpawnSnowstormEntityParticleHandler.class)
abstract class SceneParticlesMixin {
    @Inject(method = "handle(Lcom/cobblemon/mod/common/net/messages/client/effect/SpawnSnowstormEntityParticlePacket;Lnet/minecraft/client/Minecraft;)V", at = @At("HEAD"), cancellable = true)
    private void companions$scene(SpawnSnowstormEntityParticlePacket packet, Minecraft client, CallbackInfo info) {
        if (Scenes.hides(packet.getEffectId())) info.cancel();
    }
}
