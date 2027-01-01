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
 * Films Flamethrower in the real client, one picture per tick, with the game slowed down so that no tick is lost.
 * Disposable: only `tools/lab.py flame` runs it, and it is never bundled in the mod.
 */
public final class FlameProbe implements ClientModInitializer {
    /** The camera stands at {0 0 0} and looks at the aim, which is also the target. */
    private record Scene(String name, String species, class_243 partner, class_243 aim, int frames, String... setup) {}

    // HYDRO_PROBE=1 python3 tools/lab.py flame uses the same camera and the real order key.
    private static final boolean HYDRO = "1".equals(System.getenv("HYDRO_PROBE"));
    // THUNDER_PROBE=1 films the same electric field order as the standard client check.
    private static final boolean THUNDER = "1".equals(System.getenv("THUNDER_PROBE"));
    private static final boolean HOLD = "1".equals(System.getenv("THUNDER_HOLD"));
    // Optional move-lab batch. Each pair still uses the normal G order and renderer.
    private static final String REPLAYS = System.getenv("MOVE_LAB_CASTS");
    private static double[] framing(String pair) {
        String value = System.getenv("MOVE_LAB_VIEW_" + pair.replace('-', '_'));
        if (value == null) return new double[]{8, 1.7, 70, 0, -.6, 0, -2.45, 120};
        return java.util.Arrays.stream(value.split(",")).mapToDouble(Double::parseDouble).toArray();
    }

    private static List<Scene> replays() {
        return java.util.Arrays.stream(REPLAYS.split(",")).map(pair -> {
            if (!pair.matches("[a-z0-9_]+-[a-z0-9]+")) throw new IllegalArgumentException(pair);
            String actor = pair.substring(0, pair.indexOf('-'));
            double[] view = framing(pair);
            double depth = view[0];
            var start = new class_243(view[6], 0, depth + view[4]);
            return new Scene(pair, actor + " level=80", start,
                new class_243(2.5, 1, depth), (int) view[7], "time set 6000", "weather clear",
                "summon husk {3.0 0.0 " + (depth + .5) + "} {NoAI:1b,PersistenceRequired:1b}",
                "attribute @e[type=husk,limit=1] minecraft:generic.max_health base set 100",
                "data merge entity @e[type=husk,limit=1] {Health:100.0f}");
        }).toList();
    }
    private static final List<Scene> SCENES = REPLAYS != null ? replays() : THUNDER ? List.of(
        new Scene("meadow", "pikachu level=60", new class_243(-3, 0, 5), new class_243(2.5, 0, 6), 105,
            "time set 6000"),
        new Scene("masonry", "pikachu level=60", new class_243(3, 0, 5), new class_243(-2, 1.6, 7), 105,
            "time set 18000", "fill {-7 0 7} {5 4 7} stone_bricks", "setblock {4 0 6} lantern"),
        new Scene("monster", "pikachu level=60", new class_243(-3, 0, 5), new class_243(2.5, 1, 7), 100,
            "time set 6000", "summon husk {2.5 0.0 7.0} {NoAI:1b,PersistenceRequired:1b}")) : HYDRO ? List.of(
        new Scene("grass", "blastoise level=60", new class_243(-3, 0, 5), new class_243(2, 0, 6), 135, "time set 6000"),
        new Scene("wall", "blastoise level=60", new class_243(3, 0, 5), new class_243(-2, 1.6, 7), 135, "time set 18000",
            "fill {-7 0 7} {5 4 7} stone_bricks", "setblock {1 0 6} lantern"),
        new Scene("husk", "vaporeon level=60", new class_243(-3, 0, 5), new class_243(2.5, 1, 7), 78, "time set 13200",
            "summon husk {2.5 0.0 7.0} {NoAI:1b,PersistenceRequired:1b}")) : List.of(
        new Scene("grass", "charmeleon level=50", new class_243(-3.2, 0, 5), new class_243(3, 0, 8), 95, "time set 6000"),
        new Scene("wall", "charizard level=60", new class_243(4.2, 0, 5.2), new class_243(-2.5, 1.6, 8), 95, "time set 18000",
            "fill {-7 0 8} {5 4 8} stone_bricks", "setblock {4 0 7} lantern"),
        new Scene("husk", "charmeleon level=40", new class_243(-3.2, 0, 5), new class_243(2.5, 1, 7), 60, "time set 13200",
            "summon husk {2.5 0.0 7.0} {NoAI:1b,PersistenceRequired:1b}"),
        new Scene("other", "arcanine level=40", new class_243(-3.2, 0, 5), new class_243(3, 0, 8), 60, "time set 6000"));

    private boolean entered;
    private int seen, scene = -1, tick;
    private volatile class_243 base;
    private PokemonEntity partner;
    private double floorY;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                // Apply to the disposable client after startup, before loading its world.
                if (REPLAYS != null) {
                    Cobblemon.INSTANCE.getConfig().setEnableSpawning(false);
                    var options = mc.field_1690;
                    options.method_42503().method_41748(4);
                    options.method_42510().method_41748(5);
                    options.method_42534().method_41748(class_5365.field_25427);
                    options.method_42475().method_41748(class_4066.field_18197);
                    options.method_42433().method_41748(false);
                    options.method_42448().method_41748(false);
                    options.field_1837 = false;
                }
                mc.method_41735().method_41895("Flame_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            mc.field_1690.field_1842 = !HOLD;
            if (scene < 0) { if (++tick > 100) next(mc); return; }
            if (base == null) return;
            tick++;
            var now = SCENES.get(scene);
            var p = mc.field_1724;
            if (REPLAYS != null && tick == 1) {
                mc.field_1690.method_41808().method_41748((int) framing(now.name)[2]);
            }
            // The order needs the crosshair on the target. After it, the view moves to show both ends of the jet.
            var focus = tick < (REPLAYS == null ? 61 : 60) ? now.aim : now.aim.method_35590(now.partner.method_1031(0, 1, 0), 0.5);
            if (REPLAYS != null && tick >= 60) {
                // Finish the pan before the first screenshot, after the crosshair order.
                var view = framing(now.name);
                focus = new class_243(view[3], view[1], view[0]);
            }
            var to = base.method_1019(focus).method_1020(p.method_33571());
            p.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
            p.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
            if (tick == 50) tickRate(mc, REPLAYS == null ? 4 : Integer.getInteger("moveLab.rate", 4));
            // Let the normal AI take over when the order arrives. Otherwise the
            // companion can walk back to the trainer and obscure the camera.
            if (REPLAYS != null && tick == 59) {
                var current = partner;
                mc.method_1576().execute(() -> {
                    System.out.println("FLAME release " + now.name + " held=" + current.method_5987()
                        + " dx=" + (current.method_23317() - base.field_1352 - now.partner.field_1352)
                        + " dz=" + (current.method_23321() - base.field_1350 - now.partner.field_1350));
                    current.method_5977(false);
                });
            }
            if (tick == 58) class_304.method_1420(class_3675.method_15985(71, 0)); // G via KeyMapping.click
            // THUNDER_HOLD=1 keeps the key down until the charge is full.
            if (HOLD && tick >= 57 && tick <= 58 + 58) class_304.method_1416(class_3675.method_15985(71, 0), tick < 58 + 58);
            // The first draw after the pan can still interpolate from the targeting angle.
            int start = REPLAYS == null ? 60 : 61;
            if (tick > start && tick <= start + frames(now)) {
                snap(mc, String.format(java.util.Locale.ROOT, "flame_%s_%03d.png", now.name, tick - start));
            }
            if (tick % 10 == 0) {
                var at = class_2338.method_49638(base.method_1019(now.aim)).method_10084();
                System.out.println("FLAME light=" + mc.field_1687.method_8314(class_1944.field_9282, at));
            }
            if (tick == 62 + frames(now)) tickRate(mc, 20);
            if (tick == 100 + frames(now)) {
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    System.out.println("FLAME finished");
                    mc.method_1592();
                }
            }
        });
    }

    private static int frames(Scene scene) { return scene.frames + (HOLD ? 60 : 0); }

    private static void tickRate(class_310 mc, int rate) {
        var server = mc.method_1576();
        server.execute(() -> server.method_3734().method_44252(server.method_3739(), "tick rate " + rate));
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
            if (partner != null) partner.getPokemon().recall();
            if (scene == 0) floorY = REPLAYS == null ? Math.floor(p.method_23318()) : 288;
            var at = new class_243(Math.floor(p.method_23317()) + 0.5, REPLAYS == null && scene > 0 ? p.method_23318() : floorY,
                Math.floor(p.method_23321()) + 0.5);
            run(server, at, "gamerule doDaylightCycle false");
            run(server, at, "gamerule doMobSpawning false");
            if (REPLAYS != null) run(server, at, "gamerule doMobLoot false");
            run(server, at, "kill @e[type=!player]");
            if (REPLAYS != null) {
                // Above natural terrain, within the loaded chunks and below the build limit.
                run(server, at, "fill {-48 -1 -32} {48 -1 48} grass_block");
                run(server, at, "setblock {0 2 0} air");
            } else {
                run(server, at, "fill {-14 0 -4} {14 9 20} air");
                run(server, at, "fill {-14 -1 -4} {14 -1 20} grass_block");
            }
            for (var line : now.setup) run(server, at, line);
            p.method_7336(class_1934.field_9215);
            // Look down on close approaches to separate small bodies from the target.
            int rise = REPLAYS == null ? 0 : (int) framing(now.name)[5];
            if (rise > 0) run(server, at, "setblock {0 2 0} barrier");
            p.field_13987.method_14363(at.field_1352, at.field_1351 + rise, at.field_1350, 0f, 10f);
            var mon = PokemonProperties.Companion.parse(now.species).create();
            mon.getMoveSet().clear();
            String move = REPLAYS != null ? now.name.substring(now.name.indexOf('-') + 1)
                : THUNDER ? "thunderbolt" : HYDRO ? "hydropump" : "flamethrower";
            mon.getMoveSet().setMove(0, com.cobblemon.mod.common.api.moves.Moves.INSTANCE.getByName(move).create());
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(p.method_51469(), at.method_1019(now.partner), null, e -> kotlin.Unit.INSTANCE);
            if (REPLAYS != null) {
                partner.method_5977(true);
            }
            System.out.println("FLAME scene " + now.name);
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("FLAME_SHOT " + name));
    }
}
