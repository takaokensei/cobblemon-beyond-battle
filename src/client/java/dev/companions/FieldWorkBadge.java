package dev.companions;

import dev.companions.work.FieldWorkState;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** While field work is on, the order key changes the world. This badge beside the hotbar always says so. */
public final class FieldWorkBadge implements ClientModInitializer {
    private static final int SLIDE = 6;
    private static final ItemStack ICON = new ItemStack(Items.CAMPFIRE);
    private static boolean on;
    private static float shown;

    static boolean isOn() { return on; }

    @Override
    public void onInitializeClient() {
        dev.companions.spectacle.HyperBeam.register();
        dev.companions.spectacle.BodySlam.register();
        dev.companions.spectacle.QuickAttack.register();
        dev.companions.spectacle.Crunch.register();
        dev.companions.spectacle.Bulldoze.register();
        dev.companions.spectacle.SurfWave.register();
        dev.companions.spectacle.BulletPunch.register();
        dev.companions.spectacle.IceBeam.register();
        dev.companions.spectacle.DisarmingVoice.register();
        dev.companions.spectacle.PsychicWave.register();
        dev.companions.spectacle.SludgeBomb.register();
        dev.companions.spectacle.RockSlide.register();
        dev.companions.spectacle.DragonBreath.register();
        dev.companions.spectacle.CloseCombat.register();
        dev.companions.spectacle.HydroPump.register();
        dev.companions.spectacle.StringWeb.register();
        dev.companions.spectacle.WaterfallShow.register();
        ClientPlayNetworking.registerGlobalReceiver(FieldWorkState.Companion.getTYPE(), (state, context) -> on = state.getOn());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { on = false; shown = 0; });
        HudRenderCallback.EVENT.register((g, time) -> {
            shown = Mth.clamp(shown + (on ? 1 : -1) * time.getRealtimeDeltaTicks() / SLIDE, 0f, 1f);
            var mc = Minecraft.getInstance();
            if (shown == 0f || mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
            var key = Component.keybind("key.companions.train");
            int width = 26 + mc.font.width(key);
            int x = g.guiWidth() / 2 + 98 + (mc.options.attackIndicator().get() == net.minecraft.client.AttackIndicatorStatus.HOTBAR ? 24 : 0);
            // It rises from the edge of the screen when it turns on.
            int y = g.guiHeight() - Math.round(21 * shown);
            g.fill(x + 1, y, x + width - 1, y + 20, 0xd0101d2e);
            g.fill(x, y + 1, x + width, y + 19, 0xd0101d2e);
            g.fill(x + 1, y, x + width - 1, y + 1, 0xffffdf87);
            g.renderItem(ICON, x + 2, y + 2);
            g.drawString(mc.font, key, x + 21, y + 6, 0xffffdf87);
        });
    }
}
