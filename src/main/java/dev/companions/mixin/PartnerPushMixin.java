package dev.companions.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Owned partners never physically shove their own trainer around, even in a group of six or near a doorway. */
@Mixin(Entity.class)
public abstract class PartnerPushMixin {
    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void companions$noPushTrainer(Entity other, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self instanceof Player player && other instanceof PokemonEntity partner) {
            if (player.getUUID().equals(partner.getPokemon().getOwnerUUID())) ci.cancel();
        } else if (self instanceof PokemonEntity partner && other instanceof Player player) {
            if (player.getUUID().equals(partner.getPokemon().getOwnerUUID())) ci.cancel();
        }
    }
}
