package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

/** Run as the sole disposable probe entrypoint. Capture the Y wheel at GUI scales 1 and 2. */
public final class RadialProbe implements ClientModInitializer {
    private boolean entered;
    private int seen, clientTime, ticks, age;
    private volatile UUID trainer;
    private volatile int actorId;
    private volatile boolean workOn, workOff;

    @Override public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) {
            throw new IllegalStateException("Use disposable test world only");
        }
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mc.method_1530()) return;
            if (!entered && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                System.out.println("PROBE launching fresh real-flow demo world");
                mc.method_41735().method_41895(
                    "Demo_World",
                    MinecraftServer.field_17704,
                    class_5285.field_40367,
                    class_5317::method_41598,
                    mc.field_1755
                );
            }
            if (mc.field_1724 == null || mc.field_1687 == null) return;
            trainer = mc.field_1724.method_5667();
            if (mc.field_1755 != null && mc.field_1755.getClass().getName().equals("net.minecraft.class_417")) {
                mc.method_1507(null);
            }
            clientTime++;

            if (clientTime > 500) throw new AssertionError("Partner did not appear");
            if (actorId == 0 || !(mc.field_1687.method_8469(actorId) instanceof PokemonEntity)) return;
            age++;
            if (age == 35 || age == 98) {
                mc.field_1690.method_42474().method_41748(age == 35 ? 1 : 2);
                mc.method_15993();
            }
            if (age == 48 || age == 110 || age == 150 || age == 185 || age == 216)
                class_304.method_1420(class_3675.method_15985(89, 0));
            if (age == 68 || age == 130 || age == 173 || age == 231) {
                if (mc.field_1755 == null) throw new AssertionError("Y did not open the wheel");
                String name = switch (age) {
                    case 68 -> "scale1.png";
                    case 130 -> "scale2.png";
                    case 173 -> "focus.png";
                    default -> "active.png";
                };
                class_318.method_22690(mc.field_1697, name, mc.method_1522(),
                    message -> System.out.println(message.getString()));
            }
            if (age == 80 || age == 142) {
                mc.field_1755.method_25404(256, 0, 0);
                if (mc.field_1755 != null) throw new AssertionError("Escape did not close the wheel");
            }
            if (age == 145 && Boolean.getBoolean("radial.baseline")) {
                mc.method_1592();
                return;
            }
            // At 854x480 with GUI scale 2 the menu uses 427x240 logical pixels.
            if (age == 158) mc.field_1755.method_16014(258, 54);
            if (age == 173) {
                mc.field_1755.method_16803(89, 0, 0);
                if (mc.field_1755 != null) throw new AssertionError("Release did not select");
                mc.field_1724.field_3944.method_45730("companions stop");
                System.out.println("PROBE release closed wheel");
            }
            if (age == 193) {
                var menu = mc.field_1755;
                menu.method_16014(213, 75);
                menu.method_16803(89, 0, 0);
                if (mc.field_1755 != menu) throw new AssertionError("Field work must require a click");
                menu.method_25402(213, 75, 0);
                if (mc.field_1755 != null) throw new AssertionError("Click did not close");
                System.out.println("PROBE field switch requires explicit click");
            }
            if (age == 231) {
                if (!workOn) throw new AssertionError("No server confirmation of field work");
                mc.field_1755.method_25402(213, 75, 0);
            }
            if (age == 260) {
                if (!workOff) throw new AssertionError("Field work did not switch off");
                System.out.println("PROBE server observed both switch transitions");
                mc.method_1592();
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (trainer == null || !server.method_3799()) return;
            var p = server.method_3760().method_14602(trainer);
            if (p == null) return;
            var w = p.method_51469();
            ticks++;
            var work = dev.companions.work.FieldSwitch.INSTANCE;
            if (work.isOn(p)) workOn = true;
            else if (workOn) workOff = true;
            if (ticks == 30) {
                if (!Boolean.getBoolean("radial.baseline")) work.allow(p, true);
                p.method_7336(class_1934.field_9215); // Survival
                double x = Math.floor(p.method_23317()) + 0.5;
                double y = Math.floor(p.method_23318());
                double z = Math.floor(p.method_23321()) + 0.5;
                for (int dx = -8; dx <= 5; dx++) {
                    for (int dz = -2; dz <= 10; dz++) {
                        for (int dy = -1; dy <= 5; dy++) {
                            var bp = new class_2338((int) Math.floor(x) + dx, (int) y + dy, (int) Math.floor(z) + dz);
                            boolean floor = dy == -1;
                            boolean wall = dz == 6 && dx >= -1 && dx <= 1 && dy >= 0 && dy <= 3;
                            w.method_8501(bp, (floor || wall ? class_2246.field_10340 : class_2246.field_10124).method_9564());
                        }
                    }
                }
                var props = PokemonProperties.Companion.parse("mew level=50");
                props.setMoves(java.util.List.of("flamethrower", "watergun", "thunderbolt", "razorleaf"));
                var mon = props.create();
                Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
                // Face the trainer, with ordinary AI enabled.
                var entity = mon.sendOut(w, new class_243(x, y, z + 2.1), null, e -> kotlin.Unit.INSTANCE);
                if (entity != null) {
                    entity.method_36456(180f);
                    entity.method_5847(180f);
                    entity.method_5636(180f);
                    actorId = entity.method_5628();
                }
                // Move the trainer on the server. A client-side move is undone by the next position sync.
                p.field_13987.method_14363(x, y, z, 0f, 29f);

                System.out.println("PROBE stage ready (Survival, NoAI=false, initialYaw=180) actorId=" + actorId);
            }
        });
    }
}
