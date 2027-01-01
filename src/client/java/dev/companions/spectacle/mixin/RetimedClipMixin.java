package dev.companions.spectacle.mixin;

import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimation;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.companions.spectacle.RetimedClips;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A server names the clip to play, and Cobblemon only knows names from files. */
@Mixin(value = BedrockAnimationRepository.class, remap = false)
abstract class RetimedClipMixin {
    @ModifyReturnValue(method = "tryGetAnimation", at = @At("RETURN"))
    private BedrockAnimation companions$retimed(BedrockAnimation found, String group, String name) {
        return found != null ? found : RetimedClips.find(group, name);
    }
}
