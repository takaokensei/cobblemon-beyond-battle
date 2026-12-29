package dev.companions.check;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.class_1944;
import net.minecraft.class_2338;
import net.minecraft.class_310;
import net.minecraft.class_318;
import net.minecraft.class_6025;

import java.io.File;
import java.util.UUID;

/** Night A/B in the existing recovery pause. No changes to the trainer, partner or server clock. */
public final class GlowProbe implements ClientModInitializer {
    private static final String DISABLE = "companions.disablePartnerGlow";
    private int age;
    private long day;
    private String original;
    private volatile UUID trainer;
    private volatile class_2338 sample;
    private volatile int serverLight = -1;
    private class_2338 initial;
    private int baseline;
    private boolean recalled;

    @Override public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        // Start with unlit terrain. Software rendering can still show the previous section
        // mesh for several frames after the block light samples have already changed.
        original = System.setProperty(DISABLE, "true");
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var point = sample;
            if (point == null || trainer == null) return;
            var player = server.method_3760().method_14602(trainer);
            if (player != null) serverLight = player.method_51469().method_8314(class_1944.field_9282, point);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var level = mc.field_1687;
            if (level == null || mc.field_1724 == null || recalled) return;
            var shots = new File(mc.field_1697, "screenshots");
            if (age == 0) {
                if (!new File(shots, "m2_05_rest.png").isFile()) return;
                trainer = mc.field_1724.method_5667();
                day = level.method_8532();
            }
            age++;
            if (age <= 48) level.method_8435(18000L);
            if (age == 49) level.method_8435(day + age);
            if (age == 15) {
                if (original == null) System.clearProperty(DISABLE);
                else System.setProperty(DISABLE, original);
            }
            if (age == 1 || age == 14 || age == 45 || age % 10 == 0) {
                for (var entity : level.method_18112()) {
                    if (entity instanceof class_6025 owned && trainer.equals(owned.method_6139())) {
                        sample = class_2338.method_49637(entity.method_23317(), entity.method_23323(0.5), entity.method_23321());
                        break;
                    }
                }
            }
            if (age == 14 || age == 45) {
                var point = sample;
                if (point == null) throw new AssertionError("No trainer-owned partner");
                int light = level.method_8314(class_1944.field_9282, point);
                if (age == 14) {
                    initial = point;
                    baseline = light;
                }
                System.out.println("GLOW age=" + age + " pos=" + point + " client=" + light + " server=" + serverLight);
                if (age == 45 && (light <= baseline || serverLight != baseline)) {
                    throw new AssertionError("Expected the partner to light only the client");
                }
                snap(mc, age == 14 ? "glow_before.png" : "glow_after.png");
            }
            if (age > 48 && age % 10 == 0 && new File(shots, "official_thunderbolt_07.png").isFile()) {
                int remaining = level.method_8314(class_1944.field_9282, initial);
                System.out.println("GLOW after recall=" + remaining + " baseline=" + baseline);
                if (remaining > baseline) throw new AssertionError("Light left behind after recall");
                recalled = true;
                sample = null;
            }
        });
    }

    private static void snap(class_310 mc, String name) {
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println(msg.getString()));
    }
}
