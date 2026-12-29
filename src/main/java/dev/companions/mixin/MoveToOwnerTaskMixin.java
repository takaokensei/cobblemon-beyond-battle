package dev.companions.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.entity.pokemon.ai.tasks.MoveToOwnerTask;
import dev.companions.AwayPartners;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cobblemon teleports a party partner back once it is 32 blocks from its trainer. Not while it is out on an errand. */
@Mixin(value = MoveToOwnerTask.class, remap = false)
public class MoveToOwnerTaskMixin {
    @Inject(method = "tryTeleportTo", at = @At("HEAD"), cancellable = true, remap = false)
    private void companions$stayAway(PokemonEntity partner, Entity owner, int x, int y, int z, CallbackInfoReturnable<Boolean> result) {
        if (AwayPartners.contains(partner.getUUID())) result.setReturnValue(false);
    }
}
