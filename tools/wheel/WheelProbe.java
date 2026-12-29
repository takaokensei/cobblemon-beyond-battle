package dev.companions.check;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.class_304;
import net.minecraft.class_318;
import net.minecraft.class_3675;

import java.io.File;

// A second entry point only in the disposable lab. Leave the original cast and fetch inputs alone.
public final class WheelProbe implements ClientModInitializer {
    private int tick;
    private int hintTick = -1;
    private boolean moveSent, moveAccepted, moveCanceled;
    private boolean choosing;
    private boolean sent;

    @Override public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (message.getString().equals("Press Y for partner orders")) {
                if (!overlay || hintTick >= 0) throw new AssertionError("Expected one private wheel hint");
                hintTick = tick;
                System.out.println("WHEEL first hint: " + message.getString());
            }
            if (moveSent && overlay && !moveCanceled) {
                System.out.println("WHEEL move reply " + message.getString());
                if (message.getString().equals("Flamethrower!")) moveAccepted = true;
                if (moveAccepted && message.getString().equals("Order canceled.")) {
                    moveCanceled = true;
                    System.out.println("WHEEL move accepted and canceled");
                }
            }
            if (sent && overlay) System.out.println("WHEEL reply " + message.getString());
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.field_1724 == null || mc.field_1687 == null) return;
            var shots = new File(mc.field_1697, "screenshots");
            tick++;
            if (hintTick >= 0 && tick == hintTick + 12) {
                class_318.method_22690(mc.field_1697, "wheel_hint.png", mc.method_1522(),
                    msg -> System.out.println(msg.getString()));
            }
            if (tick == 80 || tick == 118) {
                String name = tick == 80 ? "wheel_before.png" : "wheel_open.png";
                class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println(msg.getString()));
            }
            if (tick == 90) open();
            if (tick == 119) {
                requireMenu(mc.field_1755);
                // Dispatch the same scaled screen event as a pointer move. Xvfb may ignore cursor warps.
                var menu = mc.field_1755;
                menu.method_16014(menu.field_22789 / 2, centre(menu) - 77 * scale(menu));
            }
            if (tick == 135) {
                class_318.method_22690(mc.field_1697, "wheel_fetch.png", mc.method_1522(),
                    msg -> System.out.println(msg.getString()));
            }
            if (tick == 140) {
                if (hintTick < 0) throw new AssertionError("No wheel hint on the first send-out");
                requireMenu(mc.field_1755);
                mc.field_1755.method_25404(256, 0, 0); // Escape
                if (mc.field_1755 != null) throw new AssertionError("Escape left the wheel open");
                System.out.println("WHEEL closed on Escape");
            }
            // Click the guaranteed first move, then cancel before the original cast sequence.
            if (tick == 142) open();
            if (tick == 143) {
                var menu = mc.field_1755;
                requireMenu(menu);
                menu.method_25402(menu.field_22789 / 2 + 104 * scale(menu), centre(menu) + 103 * scale(menu), 0);
                if (mc.field_1755 == null || !mc.field_1755.getClass().getName().equals("dev.companions.settings.SettingsScreen")) throw new AssertionError("No settings screen");
            }
            if (tick == 147) class_318.method_22690(mc.field_1697, "settings.png", mc.method_1522(),
                msg -> System.out.println(msg.getString()));
            if (tick == 149) {
                mc.field_1755.method_25419(); // Close, like Done and Escape
                if (mc.field_1755 != null) throw new AssertionError("Settings stayed open");
                System.out.println("WHEEL settings opened and closed");
                open();
            }
            if (tick == 152 || tick == 166) {
                var menu = mc.field_1755;
                requireMenu(menu);
                // The first attack is always on the north-east diagonal.
                double offset = 77 * scale(menu) / Math.sqrt(2);
                double x = menu.field_22789 / 2 + offset, y = centre(menu) - offset;
                if (tick == 152) menu.method_16014(x, y);
                else {
                    class_318.method_22690(mc.field_1697, "wheel_move.png", mc.method_1522(),
                        msg -> System.out.println(msg.getString()));
                    moveSent = true;
                    menu.method_25402(x, y, 0);
                    if (mc.field_1755 != null) throw new AssertionError("Move left the wheel open");
                    mc.field_1724.field_3944.method_45730("companions stop");
                }
            }
            if (tick == 700 && !moveCanceled) // The server may stall for seconds on a slow machine.
                throw new AssertionError("Expected move and cancel replies");
            // Only issue a new movement order once the lab has counted and captured the delivered diamond.
            if (choosing && mc.field_1755 != null) {
                var menu = mc.field_1755;
                requireMenu(menu);
                menu.method_25402(menu.field_22789 / 2, centre(menu) + 77 * scale(menu), 0);
                if (mc.field_1755 != null) throw new AssertionError("Stay left the wheel open");
                System.out.println("WHEEL clicked Stay after handoff");
                choosing = false;
                sent = true;
            } else if (!sent && !choosing && new File(shots, "fetch_03_handoff.png").isFile()) {
                choosing = true;
                open();
            }
        });
    }

    private static float scale(net.minecraft.class_437 menu) {
        return Math.min(1.6f, Math.min(menu.field_22789 - 8, menu.field_22790 - 50) / 228f);
    }

    private static int centre(net.minecraft.class_437 menu) {
        return Math.min(menu.field_22790 / 2, menu.field_22790 - 46 - (int) Math.ceil(114 * scale(menu)));
    }

    private static void requireMenu(Object screen) {
        if (screen == null || !screen.getClass().getName().equals("dev.companions.OrderWheel$Menu"))
            throw new AssertionError("Expected order wheel, got " + screen);
    }

    private static void open() {
        class_304.method_1420(class_3675.method_15985(89, 0)); // Y via KeyMapping.click
    }
}
