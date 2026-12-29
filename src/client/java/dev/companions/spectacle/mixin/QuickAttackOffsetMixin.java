package dev.companions.spectacle.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.spectacle.QuickAttack;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fabric has no per-entity offset event. Add to the renderer's offset without moving the hitbox. */
@Mixin(EntityRenderer.class)
abstract class QuickAttackOffsetMixin {
    @Inject(method = "getRenderOffset", at = @At("RETURN"), cancellable = true)
    private void companions$dash(Entity entity, float partial, CallbackInfoReturnable<Vec3> result) {
        if (entity instanceof PokemonEntity actor) {
            Vec3 offset = QuickAttack.offset(actor, partial);
            if (offset != Vec3.ZERO) result.setReturnValue(result.getReturnValue().add(offset));
        }
    }
}
