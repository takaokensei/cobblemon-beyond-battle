package dev.companions.mixin;

import dev.companions.CarriedDrop;
import dev.companions.CarryVisual;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

// Fabric has no temporary custody hook. Persisting an infinite pickup delay or invulnerability
// would strand items on reload. Guard only the original entity for the duration of its trip.
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin implements CarriedDrop {
    @Shadow private UUID target; // Vanilla pickup restriction, distinct from the thrower.
    @Shadow private int pickupDelay;
    @Unique private boolean companions$wasFloating;
    @Unique private boolean companions$carried;
    @Unique private boolean companions$released;

    public boolean companionsAllows(UUID trainer) {
        return pickupDelay == 0 && (target == null || target.equals(trainer));
    }

    public boolean companionsCarried() { return companions$carried; }
    public void companionsCarry(boolean carried) {
        if (carried == companions$carried) return;
        var item = (ItemEntity) (Object) this;
        if (carried) {
            companions$wasFloating = item.isNoGravity();
            item.setOnGround(false);
            item.hurtMarked = true; // Sync zero velocity once, even for a stationary drop.
        }
        item.setNoGravity(carried || companions$wasFloating);
        companions$carried = carried;
        companions$released = !carried;
        CarryVisual.update(item, carried);
    }

    // Clients simulate falling independently. Sync no-gravity during transit only, even across a save.
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void companions$save(CompoundTag tag, CallbackInfo ci) {
        if (companions$carried && !companions$wasFloating) tag.remove("NoGravity");
    }

    @Inject(method = "hasPickUpDelay", at = @At("HEAD"), cancellable = true)
    private void companions$preventMobPickup(CallbackInfoReturnable<Boolean> cir) {
        if (companions$carried) cir.setReturnValue(true);
    }

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void companions$pickup(Player player, CallbackInfo ci) {
        if (companions$carried) {
            ci.cancel();
        } else if (companions$released && player.hasInfiniteMaterials()) {
            // A full Creative player walking over a returned drop would silently delete it.
            var stack = ((ItemEntity) (Object) this).getItem();
            if (!CarriedDrop.fits(player, stack)) ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void companions$hold(CallbackInfo ci) {
        if (companions$carried) ci.cancel();
    }

    // Other drops can initiate a merge even when this one's tick is suspended.
    @Inject(method = {"isMergable", "hurt"}, at = @At("HEAD"), cancellable = true)
    private void companions$protect(CallbackInfoReturnable<Boolean> cir) {
        if (companions$carried) cir.setReturnValue(false);
    }
}
