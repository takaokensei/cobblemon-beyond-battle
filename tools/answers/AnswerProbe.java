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

/** Run as the sole disposable probe entrypoint. Two real orders and one simulated inventory warning. */
public final class AnswerProbe implements ClientModInitializer {
    private boolean entered;
    private int seen, clientTime, ticks, age;
    private volatile UUID trainer;
    private volatile int actorId;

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

            if (clientTime > 800) throw new AssertionError("Partner did not appear");
            if (actorId == 0 || !(mc.field_1687.method_8469(actorId) instanceof PokemonEntity)) return;
            age++;
            if (age == 74) mc.method_1562().method_45730("companions order fica");
            if (age == 108) mc.method_1562().method_45730("companions order xyzzy");
            if (age == 145) mc.field_1705.method_1758(class_2561.method_43471("msg.companions.partner.inventory_full"), false);
            if (age == 80 || age == 114 || age == 151) {
                String name = String.format(java.util.Locale.ROOT, "answer_%03d.png", age);
                class_318.method_22690(mc.field_1697, name, mc.method_1522(), message -> {});
            }
            if (age == 180) mc.method_1592();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (trainer == null || !server.method_3799()) return;
            var p = server.method_3760().method_14602(trainer);
            if (p == null || ++ticks != 30) return;
            var w = p.method_51469();
            var at = new class_243(Math.floor(p.method_23317()) + 0.5, Math.floor(p.method_23318()), Math.floor(p.method_23321()) + 0.5);
            run(server, at, "gamerule doDaylightCycle false");
            run(server, at, "time set 2000");
            run(server, at, "weather clear");
            run(server, at, "fill {-8 0 -2} {8 6 11} air");
            run(server, at, "fill {-8 -1 -2} {8 -1 11} grass_block");
            run(server, at, "setblock {0 0 3} poppy");
            run(server, at, "setblock {0 0 4} dandelion");
            run(server, at, "setblock {3 0 6} oak_log");
            run(server, at, "setblock {-3 0 6} oak_log");
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 19f);
            for (int i = 0; i < 1; i++) {
                var props = PokemonProperties.Companion.parse("pikachu level=30 nature=" + (i == 0 ? "naive" : "relaxed"));
                var mon = props.create();
                mon.setFriendship(70, false);
                Cobblemon.INSTANCE.getStorage().getParty(p).set(i, mon);
                var entity = mon.sendOut(w, at.method_1031(0.8, 0, 3.4), null, e -> kotlin.Unit.INSTANCE);
                if (entity == null) throw new AssertionError("No partner");
                System.out.println("MIND " + mon.getNature().getName() + " friendship=" + mon.getFriendship());
                actorId = entity.method_5628();
            }
        });
    }

    private static void run(MinecraftServer server, class_243 at, String line) {
        var full = java.util.regex.Pattern.compile("\\{(-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)}").matcher(line).replaceAll(m -> {
            double x = at.field_1352 - 0.5 + Double.parseDouble(m.group(1)), y = at.field_1351 + Double.parseDouble(m.group(2)),
                z = at.field_1350 - 0.5 + Double.parseDouble(m.group(3));
            return m.group().contains(".") ? String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f", x, y, z)
                : (int) Math.floor(x) + " " + (int) Math.floor(y) + " " + (int) Math.floor(z);
        });
        server.method_3734().method_44252(server.method_3739(), full);
    }

}
