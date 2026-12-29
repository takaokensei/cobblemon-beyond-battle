package dev.companions;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

// Original masks and pictograms from art/radial-orders/Draw.java.
final class WheelArt {
    private static final ResourceLocation ATLAS =
        ResourceLocation.fromNamespaceAndPath("companions_wheel", "textures/gui/radial.png");

    static void sector(GuiGraphics g, WheelMoves wheel, int key, int rgb, float focus) {
        int row = (wheel.span(key) - 2) * 112;
        g.pose().pushPose();
        g.pose().mulPose(new Quaternionf().rotationZ((float) wheel.angle(key)));
        g.pose().translate(0, -6 * focus, 0);
        tile(g, -108, -108, 0, row, 216, 112);
        RenderSystem.setShaderColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1);
        tile(g, -108, -108, 216, row, 216, 112);
        if (focus > 0) tile(g, -108, -108, 432, row, 216, 112);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.pose().popPose();
    }

    static void hub(GuiGraphics g) {
        tile(g, -56, -56, 0, 336, 112, 112);
    }

    static int help(GuiGraphics g, boolean working, boolean focused) {
        int edge = working ? 0xffffcf65 : 0xff77e8db;
        int ink = focused || working ? 0xff102234 : edge;
        int fill = focused ? 0xffecfffb : working ? edge : 0xff102c38;
        g.fill(-28, 22, 28, 36, edge);
        g.fill(-30, 24, 30, 34, edge);
        g.fill(-27, 23, 27, 35, fill);
        g.fill(-29, 25, 29, 33, fill);
        if (working) {
            g.fill(-25, 26, -19, 32, ink);
        } else {
            // A sprout for the patch.
            g.fill(-23, 28, -21, 33, ink);
            g.fill(-26, 26, -23, 29, ink);
            g.fill(-21, 25, -18, 28, ink);
        }
        return ink;
    }

    static void glyph(GuiGraphics g, int key) {
        tile(g, -16, -22, 112 + (key - 1) * 32, 376, 32, 32);
    }

    private static void tile(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().scale(0.5f, 0.5f, 1);
        g.blit(ATLAS, x * 2, y * 2, u * 2f, v * 2f, w * 2, h * 2, 1296, 896);
        g.pose().popPose();
        RenderSystem.disableBlend();
    }
}
