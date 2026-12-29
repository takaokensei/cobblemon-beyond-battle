package dev.companions.mixin;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.companions.CarryVisual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
abstract class CarriedItemRendererMixin {
    // The shared mixin config loads the common refmap. Match both names of the 1.21.1
    // ItemEntity overload explicitly, excluding the synthetic Entity bridge.
    @Inject(method = {
        "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        "method_3996(Lnet/minecraft/class_1542;FFLnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V"
    }, remap = false, at = @At("HEAD"), cancellable = true)
    private void companions$grip(ItemEntity drop, float yaw, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light, CallbackInfo ci) {
        var carry = CarryVisual.get(drop);
        if (carry == null || !(drop.level().getEntity(carry.carrier()) instanceof PokemonEntity partner)
            || !(partner.getDelegate() instanceof PosableState state)) return;

        var anchors = state.getLocatorStates();
        var hand = anchors.get("hand_primary");
        if (hand == null) hand = anchors.get("hand_secondary");
        var anchor = hand != null ? hand : anchors.get("mouth");
        if (anchor == null) return; // The original overhead drop still works on unrecognized rigs.
        var grip = anchor.getOrigin();
        double reach = partner.getBbWidth() + partner.getBbHeight() + 1;
        if (!(grip.distanceToSqr(partner.position()) < reach * reach)) return;

        // Some rigs mark the fingertips separately. Only use an item socket next to this palm.
        var tip = anchors.get("item");
        if (hand != null && tip != null && grip.distanceToSqr(tip.getOrigin()) < 0.25 * 0.25) {
            grip = grip.lerp(tip.getOrigin(), 0.75);
        }

        // Lift from the actual pickup point, then follow the animated locator without ground spin.
        double t = Mth.clamp((drop.level().getGameTime() - carry.pickedUp() + partial) / 8.0, 0, 1);
        double lift = 1 - Math.pow(1 - t, 3);
        var start = new Vec3(carry.x(), carry.y() + 0.2, carry.z());
        var end = grip.add(0, hand != null ? 0.12 : -0.11, 0);
        var point = start.lerp(end, lift).add(0, 0.12 * Math.sin(Math.PI * t), 0);

        // LevelRenderer already translated by the interpolated coordinates of the dropped entity.
        var mc = Minecraft.getInstance();
        poses.pushPose();
        poses.translate(point.x - Mth.lerp(partial, drop.xOld, drop.getX()),
                        point.y - Mth.lerp(partial, drop.yOld, drop.getY()),
                        point.z - Mth.lerp(partial, drop.zOld, drop.getZ()));
        poses.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        float size = Mth.clamp(partner.getBbHeight() * 0.34f, 0.27f, 0.48f);
        poses.scale(size, size, size);
        mc.getItemRenderer().renderStatic(drop.getItem(), ItemDisplayContext.FIXED, light,
            OverlayTexture.NO_OVERLAY, poses, buffers, drop.level(), drop.getId());
        poses.popPose();
        ci.cancel();
    }
}
