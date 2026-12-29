package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.DirectOrder;
import dev.companions.OrderPacketKind;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import java.util.List;

/** Real primary orders in a disposable world. A fixed lens keeps apparent sizes comparable. */
public final class MoveScaleProbe implements ClientModInitializer {
    private record Scene(String move, String species, boolean large, float size) {
        String label() { return move + "_" + (large ? "large" : "small"); }
    }

    private static final List<Scene> SCENES = new java.util.ArrayList<>();
    static {
        pair("watergun", "squirtle", "blastoise");
        pair("dragonbreath", "bagon", "dragonite");
        pair("shadowball", "gastly", "gengar");
        pair("psychic", "abra", "mewtwo");
        pair("sludgebomb", "grimer", "muk");
        pair("stringshot", "caterpie", "galvantula");
        pair("solarbeam", "bulbasaur", "venusaur");
        pair("rockslide", "geodude", "rhyperior");
        pair("bulldoze", "gible", "garchomp");
        pair("bodyslam", "munchlax", "snorlax");
        pair("bulletpunch", "riolu", "scizor");
        pair("closecombat", "mankey", "machamp");
        pair("crunch", "sandile", "krookodile");
        pair("icebeam", "piplup", "lapras");
        pair("flamethrower", "charmander", "charizard");
        pair("thunderbolt", "pikachu", "zapdos");
        pair("thunder", "pikachu", "zapdos");
        // These two custom renderers are species restricted. Vary the same rig instead.
        pair("hydropump", "blastoise", "blastoise");
        pair("disarmingvoice", "gardevoir", "gardevoir");
    }

    private static void pair(String move, String small, String large) {
        String filter = System.getenv("SCALE_MOVES");
        if (filter != null && !List.of(filter.split(",")).contains(move)) return;
        SCENES.add(new Scene(move, small, false, small.equals(large) ? .65f : 1f));
        SCENES.add(new Scene(move, large, true, small.equals(large) ? 1.45f : 1.15f));
    }

    private boolean entered;
    private int seen, scene = -1, tick;
    private long seq = 200;
    private volatile class_243 base;
    private volatile int sceneStart;
    private volatile boolean done;
    private PokemonEntity partner;
    private class_1531 eye;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (done) return;
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("MoveScale_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            mc.field_1690.field_1842 = true;
            if (scene < 0) { if (++tick > 90) next(mc); return; }
            if (base == null || mc.method_1576().method_3780() - sceneStart <= tick) return;
            tick++;
            var now = SCENES.get(scene);
            var p = mc.field_1724;
            lookPlayer(mc, 0, 1.45, 6);
            if (tick >= 14) placeEye(mc);
            int age = tick - 26;
            if (age == 0) {
                System.out.println("SCALE order " + now.label() + " species=" + now.species
                    + " width=" + partner.method_17681() + " height=" + partner.method_17682());
                ClientPlayNetworking.send(new DirectOrder(++seq, OrderPacketKind.TRIGGER_PRIMARY, "", 1.0f, false));
            }
            if (age >= 8 && age <= 92 && age % 2 == 0)
                snap(mc, String.format("scale_%s_%03d.png", now.label(), age));
            if (age >= 99) {
                mc.method_1504(p);
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    done = true;
                    System.out.println("SCALE finished");
                    mc.method_1592();
                }
            }
        });
    }

    private void placeEye(class_310 mc) {
        if (eye == null) {
            eye = new class_1531(mc.field_1687, base.field_1352, base.field_1351, base.field_1350);
            eye.method_5648(true);
        }
        var spot = base.method_1031(-5.65, .60, 3.85);
        eye.field_6014 = eye.field_6038 = spot.field_1352;
        eye.field_6036 = eye.field_5971 = spot.field_1351;
        eye.field_5969 = eye.field_5989 = spot.field_1350;
        eye.method_23327(spot.field_1352, spot.field_1351, spot.field_1350);
        var lookAt = base.method_1031(0.0, 1.40, 3.8);
        var to = lookAt.method_1020(eye.method_33571());
        eye.field_5982 = eye.method_36454();
        eye.field_6004 = eye.method_36455();
        eye.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
        eye.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
        eye.field_6241 = eye.field_6259 = eye.field_6283 = eye.field_6220 = eye.method_36454();
        mc.method_1504(eye);
    }

    private void lookPlayer(class_310 mc, double x, double y, double z) {
        var p = mc.field_1724;
        var to = base.method_1031(x, y, z).method_1020(p.method_33571());
        p.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
        p.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
    }

    private void next(class_310 mc) {
        scene++;
        tick = 0;
        base = null;
        var now = SCENES.get(scene);
        var server = mc.method_1576();
        var id = mc.field_1724.method_5667();
        server.execute(() -> {
            var p = server.method_3760().method_14602(id);
            var w = p.method_51469();
            if (partner != null) partner.getPokemon().recall();
            var at = new class_243(Math.floor(p.method_23317()) + 0.5, scene == 0 ? Math.floor(p.method_23318()) : p.method_23318(), Math.floor(p.method_23321()) + 0.5);
            run(server, at, "difficulty peaceful");
            run(server, at, "gamerule doMobSpawning false");
            run(server, at, "gamerule doDaylightCycle false");
            run(server, at, "time set 6000");
            run(server, at, "kill @e[type=!player]");
            run(server, at, "fill {-9 0 -4} {9 8 11} air");
            run(server, at, "fill {-9 -1 -4} {9 -1 11} smooth_stone");
            run(server, at, "fill {-4 0 6} {4 5 7} stone_bricks");
            p.method_7336(class_1934.field_9215);
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 0f);
            var mon = PokemonProperties.Companion.parse(now.species + " level=60 moves=" + now.move).create();
            mon.getMoveSet().clear();
            mon.getMoveSet().setMove(0, com.cobblemon.mod.common.api.moves.Moves.INSTANCE.getByName(now.move).create());
            mon.setScaleModifier(now.size);
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(w, at.method_1031(0.0, 0.0, 1.5), null, e -> kotlin.Unit.INSTANCE);
            sceneStart = server.method_3780();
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> {});
    }
}
