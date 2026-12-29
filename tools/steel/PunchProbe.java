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
import dev.companions.CastFrame;
import dev.companions.Phase;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Run as the sole disposable probe entrypoint. Run one full strike and interrupt the second before impact. */
public final class PunchProbe implements ClientModInitializer {
    private boolean entered;
    private int seen, clientTime, ticks, age;
    private volatile UUID trainer;
    private volatile int actorId;

    private int charge = -1, hit = -1, starts, contacts, done;
    private boolean retry;

    @SuppressWarnings("unchecked")
    private void listen() {
        var type = CastFrame.Companion.getTYPE();
        var original = (ClientPlayNetworking.PlayPayloadHandler<CastFrame>) ClientPlayNetworking.unregisterGlobalReceiver(type.comp_2242());
        if (original == null) throw new AssertionError("Missing receiver");
        ClientPlayNetworking.registerGlobalReceiver(type, (msg, ctx) -> {
            original.receive(msg, ctx);
            if (!"bulletpunch".equals(msg.getMoveId())) return;
            if (msg.getPhase() == Phase.CHARGE && charge < 0) {
                starts++;
                charge = age;
            }
            if (msg.getContact()) {
                contacts++;
                hit = age;
            }
            if (msg.getCanceled() || msg.getPhase() == Phase.DONE) {
                charge = -1;
                done = age;
            }
        });
    }

    @Override public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) {
            throw new IllegalStateException("Use disposable test world only");
        }
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) System.out.println("STEEL_REPLY " + message.getString());
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mc.method_1530()) return;
            if (!entered && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                listen();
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
            if (age == 56 || (hit >= 0 && age - hit == 54)) {
                var server = mc.method_1576();
                String rate = age == 56 ? "tick rate 4" : "tick rate 20";
                server.execute(() -> server.method_3734().method_44252(server.method_3739(), rate));
            }
            if (age == 75 || (!retry && done > 0 && age - done > 85)) {
                retry = age != 75;
                mc.method_1562().method_45730("companions order use Bullet Punch");
            }
            if (retry && charge >= 0 && age - charge == 7) mc.method_1562().method_45730("companions stop");
            if (charge >= 0 && hit < 0 && age - charge >= 17 && age - charge <= 25)
                snap(mc, "windup_" + (age - charge));
            if (hit >= 0 && (age - hit <= 18 || age - hit == 31 || age - hit == 49))
                snap(mc, "impact_" + (age - hit));
            if (retry && starts == 2 && charge < 0 && age - done > 42) {
                if (contacts != 1) throw new AssertionError("Expected one contact, got " + contacts);
                System.out.println("STEEL_OK starts=2 contacts=1");
                mc.method_1592();
            }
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
            run(server, at, "fill {-2 0 5} {2 3 5} smooth_stone");
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 1.5f);
            var props = PokemonProperties.Companion.parse(System.getProperty("steel.partner") + " level=60");
            props.setMoves(java.util.List.of("bulletpunch"));
            var mon = props.create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            var entity = mon.sendOut(w, at.method_1031(1.5, 0, 2.5), null, e -> kotlin.Unit.INSTANCE);
            if (entity == null) throw new AssertionError("No partner");
            actorId = entity.method_5628();
        });
    }

    private static void snap(class_310 mc, String label) {
        class_318.method_22690(mc.field_1697, label + ".png", mc.method_1522(), message -> {});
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
