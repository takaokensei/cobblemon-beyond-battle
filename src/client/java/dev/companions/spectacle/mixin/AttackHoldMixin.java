package dev.companions.spectacle.mixin;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.animation.PrimaryAnimation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.companions.spectacle.AttackHold;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Cobblemon has no event for this, and the server cannot ask for a clip that survives a pose change. */
@Mixin(value = PosableState.class, remap = false)
abstract class AttackHoldMixin {
    @WrapOperation(method = "addPrimaryAnimation",
        at = @At(value = "INVOKE", target = "Ljava/util/List;removeIf(Ljava/util/function/Predicate;)Z"))
    private boolean companions$keepAttack(List<?> clips, Predicate<?> drop, Operation<Boolean> original,
                                          PrimaryAnimation next) {
        var actor = ((PosableState) (Object) this).getEntity();
        if (actor != null && AttackHold.keeps(actor.getUUID(), next)) return false;
        return original.call(clips, drop);
    }
}
