package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import java.util.List;

/**
 * Films representative winged and wingless flying partners (Mew, Haunter, Magnemite, Noctowl)
 * going out to gather wood and returning in a real Minecraft client. Disposable: never bundled.
 */
public final class ArchetypeProbe implements ClientModInitializer {
    private record Scene(String name, String species, String order) {}

    private static final List<Scene> SCENES = List.of(
        new Scene("mew", "mew level=60", "Mew, pega madeira"),
        new Scene("haunter", "haunter level=60", "Haunter, pega madeira"),
        new Scene("magnemite", "magnemite level=60", "Magnemite, pega madeira"),
        new Scene("noctowl", "noctowl level=60", "Noctowl, pega madeira"));

    private boolean entered, done;
    private int seen, scene = -1, tick;
    private volatile class_243 base;
    private volatile int brought;
    private PokemonEntity partner;
    private class_1531 eye;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("Archetype_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            mc.field_1690.field_1842 = true;
            if (scene < 0) { if (++tick > 160) next(mc); return; }
            if (base == null) return;
            tick++;
            var now = SCENES.get(scene);
            var p = mc.field_1724;
            var mon = mc.field_1687.method_8469(partner.method_5628());
            if (mon != null && tick > 58) follow(mc, mon);
            if (mon != null && tick > 60 && tick % 10 == 0) {
                System.out.printf(java.util.Locale.ROOT, "ARCH pos %s t=%d y=%.1f away=%.1f%n",
                    now.name, tick - 60, mon.method_23318(), mon.method_5739(p));
            }
            if (tick == 50) tickRate(mc, 8);
            if (tick == 60) {
                brought = 0;
                mc.method_1562().method_45730("companions order " + now.order);
            }
            if (tick > 58 && tick < 300 && tick % 2 == 0) {
                snap(mc, String.format("arch_%s_%03d.png", now.name, tick - 58));
            }
            if (tick > 65 && tick % 10 == 0) count(mc, "_log");
            if (tick > 62 && brought > 0 && !done) {
                done = true;
                System.out.println("ARCH delivered " + now.name + " items=" + brought + " after=" + (tick - 60));
                tick = 640;
            }
            if (tick >= 660) {
                mc.method_1504(p);
                tickRate(mc, 20);
                if (!done) throw new AssertionError("Did not deliver for " + now.name);
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    System.out.println("ARCH finished");
                    mc.method_1592();
                }
            }
        });
    }

    private void follow(class_310 mc, class_1297 mon) {
        if (eye == null) {
            eye = new class_1531(mc.field_1687, mon.method_23317(), mon.method_23318(), mon.method_23321());
            eye.method_5648(true);
        }
        double turn = Math.toRadians(((class_1309) mon).field_6283 + 62);
        var spot = mon.method_19538().method_1031(-Math.sin(turn) * 5.8, 0.5, Math.cos(turn) * 5.8);
        var before = tick == 59 ? spot : eye.method_19538();
        var at = before.method_35590(spot, 0.5);
        eye.field_6014 = eye.field_6038 = before.field_1352;
        eye.field_6036 = eye.field_5971 = before.field_1351;
        eye.field_5969 = eye.field_5989 = before.field_1350;
        eye.method_23327(at.field_1352, at.field_1351, at.field_1350);
        var to = mon.method_19538().method_1031(0, 1.0, 0).method_1020(eye.method_33571());
        eye.field_5982 = eye.method_36454();
        eye.field_6004 = eye.method_36455();
        eye.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
        eye.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
        eye.field_6241 = eye.field_6259 = eye.field_6283 = eye.field_6220 = eye.method_36454();
        mc.method_1504(eye);
    }

    private static class_243 ground(net.minecraft.class_3218 world, class_243 at) {
        int y = world.method_8624(net.minecraft.class_2902.class_2903.field_13203, (int) Math.floor(at.field_1352), (int) Math.floor(at.field_1350));
        return new class_243(at.field_1352, y, at.field_1350);
    }

    private void count(class_310 mc, String item) {
        var server = mc.method_1576();
        var id = mc.field_1724.method_5667();
        server.execute(() -> {
            int n = 0;
            for (var stack : server.method_3760().method_14602(id).method_31548().field_7547)
                if (stack.method_7909().toString().contains(item)) n += stack.method_7947();
            brought = n;
        });
    }

    private static void tickRate(class_310 mc, int rate) {
        var server = mc.method_1576();
        server.execute(() -> server.method_3734().method_44252(server.method_3739(), "tick rate " + rate));
    }

    private void next(class_310 mc) {
        scene++;
        tick = 0;
        base = null;
        done = false;
        brought = 0;
        var now = SCENES.get(scene);
        var server = mc.method_1576();
        var id = mc.field_1724.method_5667();
        server.execute(() -> {
            var p = server.method_3760().method_14602(id);
            if (partner != null) partner.getPokemon().recall();
            var at = p.method_19538();
            for (var line : List.of("gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule companionsFieldWork true",
                "gamerule commandModificationBlockLimit 1000000", "time set 5000", "kill @e[type=!player]")) run(server, at, line);
            for (int y = -8; y < 24; y += 8) for (var kind : List.of("logs", "leaves"))
                run(server, at, "fill {-28 " + y + " -28} {28 " + (y + 7) + " 28} air replace #minecraft:" + kind);
            p.method_7336(class_1934.field_9215);
            p.method_31548().method_5448();
            var mon = PokemonProperties.Companion.parse(now.species).create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(p.method_51469(), ground(p.method_51469(), at.method_1031(2.5, 0, 2.5)), null, e -> kotlin.Unit.INSTANCE);
            System.out.println("ARCH scene " + now.name);
            base = at;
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

    private static void snap(class_310 mc, String name) {
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("ARCH_SHOT " + name));
    }
}
