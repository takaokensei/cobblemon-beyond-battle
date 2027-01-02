package dev.companions.spectacle.mixin;

import dev.companions.spectacle.Stage;
import dev.companions.spectacle.Scenes;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A strong hit nearby shakes the view for a moment. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow private boolean detached;

    @Shadow public abstract Vec3 getPosition();

    @Shadow protected abstract void setPosition(Vec3 at);

    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void companions$shake(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partial, CallbackInfo info) {
        Scenes.Shot shot = Scenes.view(getPosition(), yRot, xRot, partial);
        if (shot != null) {
            setPosition(shot.at);
            setRotation(shot.yaw, shot.pitch);
            if (shot.far) this.detached = true;
        }
        double[] sway = Stage.sway(getPosition(), partial);
        if (sway != null) setRotation(yRot + (float) sway[0], xRot + (float) sway[1]);
    }
}
