package dev.companions.spectacle.mixin;

import com.cobblemon.mod.common.client.net.effect.SpawnSnowstormParticleHandler;
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket;
import dev.companions.spectacle.Scenes;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same for particles at a place, which a target that is no Pokémon gets. */
@Mixin(value = SpawnSnowstormParticleHandler.class)
abstract class SceneSpotParticlesMixin {
    @Inject(method = "handle(Lcom/cobblemon/mod/common/net/messages/client/effect/SpawnSnowstormParticlePacket;Lnet/minecraft/client/Minecraft;)V", at = @At("HEAD"), cancellable = true)
    private void companions$scene(SpawnSnowstormParticlePacket packet, Minecraft client, CallbackInfo info) {
        if (Scenes.hides(packet.getEffectId())) info.cancel();
    }
}
