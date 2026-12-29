package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import java.util.List;

/**
 * Films a partner that flies away for wood, one picture per tick, in a natural world without trees near the trainer.
 * Disposable: only `tools/lab.py trip` runs it, and it is never bundled in the mod.
 */
public final class TripProbe implements ClientModInitializer {
    /** The view stays with the trainer, or goes along with the partner. */
    private record Scene(String name, String species, String order, boolean chase, int clear, int frames, String item) {
        boolean runner() { return name.equals("run") || name.equals("gallop"); }
    }

    private static final List<Scene> ALL = List.of(
        new Scene("chase", "charizard level=60", "Charizard, pega madeira", true, 28, 700, "_log"),
        new Scene("eyes", "charizard level=60", "pega madeira pra mim", false, 24, 700, "_log"),
        new Scene("stone", "squirtle level=30", "Squirtle, minere pedra", false, 0, 1300, "cobble"),
        new Scene("pidgeot", "pidgeot level=60", "Pidgeot, pega madeira", true, 28, 700, "_log"),
        new Scene("dragonite", "dragonite level=60", "Dragonite, pega madeira", true, 28, 700, "_log"),
        // Leaves cover both the partner and the only tree.
        new Scene("canopy", "charizard level=60", "Charizard, pega madeira", true, 33, 700, "oak_log"),
        // The crown starts right over the head and trunks stand all around the tree.
        new Scene("thicket", "dragonite level=60", "Dragonite, pega madeira", true, 33, 700, "oak_log"),
        new Scene("gallop", "rapidash level=60", "Rapidash, pega madeira", true, 33, 680, "oak_log"),
        new Scene("edge", "charizard level=60", "Charizard, pega madeira", true, 14, 700, "_log"),
        // Birches on terraces, at night. The logs start right at the ground and the crowns are low.
        new Scene("birch", "charizard level=60", "Charizard, pega madeira", false, 40, 900, "birch_log"),
        new Scene("birchmob", "charizard level=60", "Charizard, pega madeira", false, 40, 900, "birch_log"),
        // The only tree stands on a pillar. There is no ground to land on.
        new Scene("pillar", "charizard level=60", "Charizard, pega madeira", false, 40, 900, "birch_log"),
        new Scene("run", "arcanine level=60", "Arcanine, pega madeira", true, 33, 680, "oak_log"));

    /** TRIP_SCENES=forest,edge films only those. */
    private static final List<String> ONLY = List.of(System.getenv().getOrDefault("TRIP_SCENES", "").split(","));

    /** TRIP_FILM=1 slows the flights down and takes a picture of every tick. It takes twice as long. */
    private static final boolean FILM = "1".equals(System.getenv("TRIP_FILM"));

    private static final List<Scene> SCENES = ALL.stream().filter(s -> ONLY.contains("") || ONLY.contains(s.name)).toList();

    private boolean entered, done;
    private int seen, scene = -1, tick;
    private double farthest;
    private volatile class_243 base;
    private volatile int brought;
    private PokemonEntity partner;
    private class_1531 eye;

    private String playing = "";

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("Trip_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            mc.field_1690.field_1842 = true;
            if (scene < 0) { if (++tick > 200) next(mc); return; }
            if (base == null) return;
            tick++;
            var now = SCENES.get(scene);
            var p = mc.field_1724;
            var mon = mc.field_1687.method_8469(partner.method_5628());
            if (mon != null) {
                if (now.runner() && ((PokemonEntity) mon).getDelegate() instanceof PosableState pose) {
                    var primary = pose.getPrimaryAnimation();
                    String name = primary != null && primary.getAnimation() instanceof BedrockActiveAnimation active
                        ? active.getAnimation().getName() : "";
                    if (!name.equals(playing) && !name.isEmpty())
                        System.out.println("TRIP client " + now.name + " frame=" + (tick - 58) + " clip=" + name);
                    playing = name;
                }
                if (tick > 60) farthest = Math.max(farthest, mon.method_5739(p));
                if (now.chase && tick > 58) {
                    // The trainer stays on the ground. Only the view goes along.
                    follow(mc, mon);
                } else {
                    var to = mon.method_19538().method_1031(0, 1.2, 0).method_1020(p.method_33571());
                    p.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
                    p.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
                }
                if (tick > 60 && tick % 5 == 0) System.out.printf(java.util.Locale.ROOT, "TRIP pos t=%d %.1f %.1f %.1f away=%.1f pose=%s%n", tick - 60,
                    mon.method_23317(), mon.method_23318(), mon.method_23321(), mon.method_5739(p), ((PokemonEntity) mon).getCurrentPoseType());
            }
            // The chase camera can leave the trainer pointing at a stump after the canopy is cleared.
            // Give the server a sky aim before switching views so this tests a distant search.
            if (now.chase && tick >= 54 && tick <= 60) p.method_36457(-80f);
            if (tick == 50 && now.chase && FILM) tickRate(mc, 6);
            if (tick == 60) brought = 0;
            if (tick == 60) mc.method_1562().method_45730("companions order " + now.order);
            int every = !FILM ? 20 : now.chase ? 1 : 4;
            if (tick > 58 && (tick < 320 || !now.chase) && tick % every == 0) snap(mc, String.format("trip_%s_%04d.png", now.name, tick - 58));
            if (tick > 65 && tick % 10 == 0) count(mc, now.item);
            if (tick > 62 && brought > 0 && !done) {
                done = true;
                System.out.println("TRIP delivered " + now.name + " items=" + brought + " after=" + (tick - 60));
                tick = Math.max(tick, 30 + now.frames);
            }
            if (tick >= 60 + now.frames) {
                if (now.runner() && farthest <= 24) throw new AssertionError("Runner only reached " + farthest);
                if (now.runner() && brought != 4)
                    throw new AssertionError("Expected the four oak logs, got " + brought);
                mc.method_1504(p);
                if (now.chase && FILM) tickRate(mc, 20);
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    System.out.println("TRIP finished");
                    mc.method_1592();
                }
            }
        });
    }

    /** An invisible stand that exists only in this client flies next to the partner, in front of its shoulder. */
    private void follow(class_310 mc, class_1297 mon) {
        if (eye == null) {
            eye = new class_1531(mc.field_1687, mon.method_23317(), mon.method_23318(), mon.method_23321());
            eye.method_5648(true);
        }
        double turn = Math.toRadians(((class_1309) mon).field_6283 + 62);
        var spot = mon.method_19538().method_1031(-Math.sin(turn) * 6.5, 0.6, Math.cos(turn) * 6.5);
        var before = tick == 59 ? spot : eye.method_19538();
        var at = before.method_35590(spot, 0.5);
        eye.field_6014 = eye.field_6038 = before.field_1352;
        eye.field_6036 = eye.field_5971 = before.field_1351;
        eye.field_5969 = eye.field_5989 = before.field_1350;
        eye.method_23327(at.field_1352, at.field_1351, at.field_1350);
        var to = mon.method_19538().method_1031(0, 1.3, 0).method_1020(eye.method_33571());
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
        farthest = 0;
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
                "gamerule commandModificationBlockLimit 1000000", "time set 5000", "difficulty easy", "kill @e[type=!player]")) run(server, at, line);
            for (int y = -8; y < 24 && now.clear > 0; y += 8) for (var kind : List.of("logs", "leaves"))
                run(server, at, "fill {" + -now.clear + " " + y + " " + -now.clear + "} {" + now.clear + " " + (y + 7) + " " + now.clear + "} air replace #minecraft:" + kind);
            if (now.name.equals("canopy") || now.name.equals("thicket")) {
                run(server, at, "fill {-9 0 -8} {9 12 40} air");
                run(server, at, "fill {-9 -1 -8} {9 -1 40} grass_block");
                run(server, at, "fill {-4 5 -2} {8 6 9} oak_leaves[persistent=true]");
                run(server, at, "fill {2 0 24} {2 4 24} oak_log");
                run(server, at, "fill {-6 5 16} {9 6 32} oak_leaves[distance=1,persistent=false]");
                if (now.name.equals("thicket")) {
                    run(server, at, "fill {-6 3 16} {9 6 32} oak_leaves[distance=1,persistent=false] keep");
                    for (int x = -4; x <= 8; x += 4) for (int z = 20; z <= 28; z += 4)
                        run(server, at, "fill {" + x + " 0 " + z + "} {" + x + " 5 " + z + "} oak_log");
                }
            }
            if (now.name.startsWith("birch")) {
                run(server, at, "time set 18000");
                run(server, at, "fill {-20 0 -20} {20 14 30} air");
                run(server, at, "fill {-20 -1 -20} {20 -1 30} grass_block");
                for (int step = 0; step < 3; step++)
                    run(server, at, "fill {-20 " + step + " " + (5 + step * 3) + "} {20 " + step + " 30} grass_block");
                int[][] trees = {{1, 1, 8}, {-3, 2, 11}, {4, 3, 13}, {-7, 3, 14}, {8, 2, 10}, {0, 3, 17}, {-4, 3, 19}, {6, 3, 18}, {-9, 1, 8}, {11, 3, 15}};
                for (var t : trees) run(server, at, "place feature minecraft:birch {" + t[0] + " " + t[1] + " " + t[2] + "}");
                if (now.name.equals("birchmob")) {
                    run(server, at, "difficulty normal");
                    run(server, at, "effect give @a resistance 90 4 true"); // They are here to distract the partner.
                    for (int i = 0; i < 3; i++) run(server, at, "summon zombie {" + (-6 + i * 6) + " 3 21}");
                }
            }
            if (now.name.equals("pillar")) {
                run(server, at, "fill {-20 0 -20} {20 20 30} air");
                run(server, at, "fill {-20 -1 -20} {20 -1 30} grass_block");
                run(server, at, "fill {1 0 14} {1 4 14} dirt");
                run(server, at, "place feature minecraft:birch {1 5 14}");
            }
            if (now.name.equals("run")) {
                runnerLane(server, at);
            } else if (now.name.equals("gallop")) {
                runnerLane(server, at);
            }
            p.method_7336(class_1934.field_9215);
            p.method_31548().method_5448();
            var mon = PokemonProperties.Companion.parse(now.species).create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(p.method_51469(), ground(p.method_51469(), at.method_1031(2.5, 0, 2.5)), null, e -> kotlin.Unit.INSTANCE);
            System.out.println("TRIP scene " + now.name);
            base = at;
        });
    }

    private static void runnerLane(MinecraftServer server, class_243 at) {
        // A flat lane and exactly four logs. The order still has to find, chop and deliver the tree.
        run(server, at, "fill {-9 0 -8} {9 12 40} air");
        run(server, at, "fill {-9 -1 -8} {9 -1 40} grass_block");
        run(server, at, "fill {2 0 31} {2 3 31} oak_log");
        run(server, at, "fill {1 4 30} {3 5 32} oak_leaves[distance=1,persistent=false]");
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("TRIP_SHOT " + name));
    }
}
