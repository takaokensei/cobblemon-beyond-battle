package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import java.util.List;

/**
 * Plays the field work scenes in the real client, with the real key, and photographs them.
 * Disposable: only `tools/lab.py work` runs it, and it is never bundled in the mod.
 */
public final class WorkProbe implements ClientModInitializer {
    private record Scene(String name, String species, double aimY, String... setup) {}

    // {x y z}: x to the left of the trainer, z ahead. The target is around {-1 0 6}.
    private static final List<Scene> ALL = List.of(
        new Scene("fire", "charmander level=50", 0, "setblock {-2 0 7} campfire",
            "summon item {-0.9 0.1 5.9} {Item:{id:\"minecraft:beef\",count:3}}", "summon item {-0.3 0.1 6.3} {Item:{id:\"minecraft:potato\",count:4}}"),
        new Scene("water", "squirtle level=60", 0.1, "fill {-2 -1 5} {0 -1 7} farmland[moisture=0]", "fill {-2 0 5} {0 0 7} wheat[age=1]"),
        new Scene("grass", "bulbasaur level=60", 0.4, "fill {-2 -1 5} {0 -1 7} farmland[moisture=7]", "fill {-2 0 5} {0 0 7} wheat[age=7]"),
        new Scene("electric", "pikachu level=50", 1.5, "time set 14500", "setblock {-1 0 6} polished_andesite", "setblock {-1 1 6} copper_bulb"),
        // Keep night spawns from walking between the trainer and the next target.
        new Scene("soul", "umbreon level=70", 1.35, "difficulty peaceful", "time set 14500",
            "fill {-3 0 6} {-3 2 6} deepslate_bricks", "fill {1 0 6} {1 2 6} deepslate_bricks",
            "fill {-4 2 6} {2 2 6} polished_blackstone", "fill {-2 1 6} {0 1 6} lantern[hanging=true]"),
        new Scene("tint", "umbreon level=70", 1.5, "time set 14500",
            "fill {-3 0 6} {1 3 8} deepslate_bricks", "fill {-2 0 7} {0 2 7} sea_lantern",
            "fill {-2 0 6} {0 2 6} glass"),
        new Scene("cancel_dark", "umbreon level=70", 1.5, "fill {-2 0 6} {0 2 6} stone"),
        new Scene("freeze", "glaceon level=70", -0.12,
            "fill {-3 -3 4} {1 -1 8} stone_bricks", "fill {-2 -2 5} {0 -1 7} water"),
        new Scene("pack", "glaceon level=70", 1.5, "fill {-2 0 6} {0 2 6} ice"),
        new Scene("powder", "glaceon level=70", 0.55, "setblock {-1 0 6} water_cauldron[level=3]"),
        new Scene("cancel_ice", "glaceon level=70", 1.5, "fill {-2 0 6} {0 2 6} ice"),
        new Scene("berries", "pidgeotto level=95", 0.65, "difficulty peaceful", "gamerule randomTickSpeed 0",
            "fill {-3 0 6} {1 0 6} sweet_berry_bush[age=3]", "setblock {1 0 6} sweet_berry_bush[age=1]"),
        new Scene("cocoa", "noctowl level=90", 1.55, "gamerule randomTickSpeed 0",
            "fill {-2 0 7} {0 2 7} jungle_log", "fill {-2 1 6} {0 1 6} cocoa[facing=south,age=2]"),
        new Scene("glow", "pidgeotto level=95", 1.5, "gamerule randomTickSpeed 0", "time set 14000",
            "fill {-2 2 6} {0 2 6} jungle_log", "fill {-2 1 6} {0 1 6} cave_vines[berries=true]"),
        new Scene("sweep", "pidgeotto level=95", 0.55, "setblock {-2 0 6} short_grass",
            "setblock {-1 0 6} cobweb", "setblock {0 0 6} fern"),
        new Scene("shake", "pidgeotto level=95", 1.5, "fill {-2 0 7} {0 2 7} oak_log",
            "fill {-2 0 6} {0 2 6} oak_leaves[distance=1,persistent=false]"),
        new Scene("cook", "charmander level=80", 0.55, "difficulty peaceful"),
        new Scene("help", "bulbasaur level=90", 0.55, "difficulty peaceful", "gamerule randomTickSpeed 0",
            "fill {-2 -1 6} {0 -1 6} farmland[moisture=7]", "fill {-2 0 6} {0 0 6} wheat[age=7]"));

    /** WORK_SCENES=fire,help films only those. */
    private static final List<String> ONLY = List.of(System.getenv().getOrDefault("WORK_SCENES", "").split(","));

    private static final List<Scene> SCENES = ALL.stream().filter(s -> ONLY.contains("") || ONLY.contains(s.name)).toList();

    private boolean entered;
    private boolean cancelConfirmed;
    private int seen, scene = -1, tick;
    private volatile class_243 base;
    private volatile int sceneStart;
    private PokemonEntity partner;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay && scene >= 0 && SCENES.get(scene).name.startsWith("cancel_") && tick >= 85
                    && message.getString().equals(net.minecraft.class_2561.method_43471("msg.companions.order_canceled").getString())) cancelConfirmed = true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("Work_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null && !wheelOpen(mc)) mc.method_1507(null);
            if (scene < 0) { if (++tick > 100) next(mc); return; }
            // Follow the server's clock. A slow machine can stall it for seconds while the client goes on.
            if (base == null || mc.method_1576().method_3780() - sceneStart <= tick) return;
            tick++;
            var now = SCENES.get(scene);
            boolean frameScene = switch (now.name) {
                case "soul", "tint", "freeze", "pack", "cancel_ice" -> true;
                default -> false;
            };
            boolean aim = tick < 82 && (!frameScene || tick > 70);
            double viewY = now.name.equals("freeze") ? -0.15 : 0.5;
            look(mc, aim ? -0.5 : 0.2, aim ? now.aimY : viewY, aim ? 6 : 5);
            var chat = mc.field_1724.field_3944;
            if (tick == 40 && scene == 0) chat.method_45730("companions work allow");
            if (tick == 10) {
                var at = base;
                var server = mc.method_1576();
                server.execute(() -> { for (var line : now.setup) if (line.contains("wheat")) run(server, at, line); });
            }
            if (tick == 50) chat.method_45730("companions work on");
            if (tick == 70) snap(mc, "work_" + now.name + "_before.png");
            boolean viaWheel = now.name.equals("cook") || now.name.equals("help");
            if (viaWheel) {
                if (tick == 60 || tick == 108) class_304.method_1420(class_3675.method_15985(89, 0)); // Y
                if (tick == 72 || tick == 119) snap(mc, "work_" + now.name + (tick == 72 ? "_wheel.png" : "_active.png"));
                if (tick == 74 || tick == 80) {
                    if (!wheelOpen(mc)) throw new AssertionError("Wheel missing");
                    var menu = mc.field_1755;
                    float scale = Math.min(1.6f, Math.min(menu.field_22789 - 8, menu.field_22790 - 50) / 228f);
                    int cy = Math.min(menu.field_22790 / 2, menu.field_22790 - 46 - (int) Math.ceil(114 * scale));
                    double x = menu.field_22789 / 2, y = cy + 29 * scale;
                    if (tick == 74) menu.method_16014(x, y);
                    else menu.method_25402(x, y, 0);
                }
                if (tick == 121) {
                    if (!wheelOpen(mc)) throw new AssertionError("Missing status wheel");
                    mc.field_1755.method_25404(256, 0, 0);
                }
            }
            else if (tick == 80) class_304.method_1420(class_3675.method_15985(71, 0)); // G via KeyMapping.click
            if (tick == 85 && now.name.startsWith("cancel_")) chat.method_45730("companions stop");
            if (tick > 84 && tick <= 180 && tick % 6 == 0) snap(mc, String.format("work_%s_%03d.png", now.name, tick));
            if (tick == 230) snap(mc, "work_" + now.name + "_result.png");
            if (now.name.equals("cook")) {
                if (tick > 180 && tick <= 360 && tick % 12 == 0) snap(mc, "work_cook_" + tick + ".png");
                if (tick == 370) {
                    var inventory = mc.field_1724.method_31548();
                    if (inventory.method_18861(class_1802.field_8176) != 3 || inventory.method_18861(class_1802.field_8046) != 0)
                        throw new AssertionError("Expected three steaks via the wheel");
                    System.out.println("WORK verified cook");
                    chat.method_45730("companions stop");
                }
            }
            if (now.name.equals("help")) {
                if (tick > 180 && tick <= 360 && tick % 12 == 0) snap(mc, "work_help_" + tick + ".png");
                if (tick == 490) {
                    var pos = class_2338.method_49637(base.field_1352 - 1, base.field_1351, base.field_1350 + 6);
                    var crop = mc.field_1687.method_8320(pos);
                    if (crop.method_26204() != class_2246.field_10293 || crop.method_11654(class_2741.field_12550) != 0)
                        throw new AssertionError("Expected replanted wheat, got " + crop);
                    System.out.println("WORK verified help");
                    chat.method_45730("companions stop");
                }
            }
            if (tick == 240) checkBlocks(mc, now.name);
            // The rest after an order is up to 200 ticks and belongs to the trainer. A slow server needs the slack.
            if (tick == (now.name.equals("help") ? 510 : now.name.equals("cook") ? 390 : 330)) {
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    System.out.println("WORK finished");
                    mc.method_1592();
                }
            }
        });
    }

    private static boolean wheelOpen(class_310 mc) {
        return mc.field_1755 != null && mc.field_1755.getClass().getName().equals("dev.companions.OrderWheel$Menu");
    }

    private void checkBlocks(class_310 mc, String scene) {
        if (scene.startsWith("cancel_") && !cancelConfirmed) {
            throw new AssertionError(scene + " had no cancellation reply");
        }
        if (scene.equals("sweep")) {
            for (int x = -2; x <= 0; x++) {
                var pos = class_2338.method_49637(base.field_1352 + x, base.field_1351, base.field_1350 + 6);
                if (!mc.field_1687.method_8320(pos).method_26215()) throw new AssertionError("not swept at " + pos);
            }
            System.out.println("WORK verified sweep");
            return;
        }
        if (scene.equals("berries") || scene.equals("cocoa") || scene.equals("glow")) {
            // The three middle plants are within reach even when stats roll low.
            for (int x = -2; x <= 0; x++) {
                var pos = class_2338.method_49637(base.field_1352 + x,
                    base.field_1351 + (scene.equals("berries") ? 0 : 1), base.field_1350 + 6);
                var state = mc.field_1687.method_8320(pos);
                boolean picked = switch (scene) {
                    case "berries" -> state.method_26204() == class_2246.field_16999
                        && state.method_11654(class_2741.field_12497) == 1; // sweet berry bush, age 1
                    case "cocoa" -> state.method_26204() == class_2246.field_10302
                        && state.method_11654(class_2741.field_12556) == 0; // new cocoa pod
                    default -> state.method_26204() == class_2246.field_28675
                        && !state.method_11654(class_2741.field_28716); // cave vine, no berries
                };
                if (!picked) throw new AssertionError(scene + " at " + pos + " got " + state);
            }
            System.out.println("WORK verified " + scene);
            return;
        }
        if (scene.equals("powder")) {
            expect(mc, scene, -1, 0, 6, class_2246.field_27878); // powder snow cauldron
            System.out.println("WORK verified powder");
            return;
        }
        if (scene.equals("freeze")) {
            for (int dx = -2; dx <= 0; dx++) {
                for (int dz = 5; dz <= 7; dz++) {
                    expect(mc, scene, dx, -1, dz, class_2246.field_10295); // ice
                    expect(mc, scene, dx, -2, dz, class_2246.field_10382); // water beneath
                }
            }
            System.out.println("WORK verified freeze");
            return;
        }
        var expected = switch (scene) {
            case "soul" -> class_2246.field_22110; // soul lantern
            case "tint" -> class_2246.field_27115; // tinted glass
            case "cancel_dark" -> class_2246.field_10340; // unchanged stone
            case "shake" -> class_2246.field_10503; // oak leaves still intact
            case "pack" -> class_2246.field_10225; // packed ice
            case "cancel_ice" -> class_2246.field_10295; // unchanged ice
            default -> null;
        };
        if (expected == null) return;
        for (int dx = -2; dx <= 0; dx++) {
            for (int dy = 0; dy < 3; dy++) {
                if (scene.equals("soul") && dy != 1) continue;
                expect(mc, scene, dx, dy, 6, expected);
            }
        }
        System.out.println("WORK verified " + scene);
    }

    private void expect(class_310 mc, String scene, int dx, int dy, int dz, class_2248 expected) {
        var pos = class_2338.method_49637(base.field_1352 + dx, base.field_1351 + dy, base.field_1350 + dz);
        var state = mc.field_1687.method_8320(pos);
        if (state.method_26204() != expected) throw new AssertionError(scene + " at " + pos + " got " + state);
    }

    private void next(class_310 mc) {
        scene++;
        cancelConfirmed = false;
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
            run(server, at, "gamerule doDaylightCycle false");
            run(server, at, "time set 6000");
            // A passing animal in the line of the move cancels it, as it should.
            run(server, at, "gamerule doMobSpawning false");
            run(server, at, "kill @e[type=!player]");
            run(server, at, "fill {-9 0 -4} {9 6 14} air");
            run(server, at, "fill {-9 -1 -4} {9 -1 14} grass_block");
            // The blocks of the last scene leave a shadow for a few ticks, and wheat falls in the dark. It is planted later.
            for (var line : now.setup) if (!line.contains("wheat")) run(server, at, line);
            p.method_7336(class_1934.field_9215);
            p.method_31548().method_5448();
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 10f);
            var props = PokemonProperties.Companion.parse(now.species);
            var mon = props.create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(w, at.method_1031(1.9, 0, 4), null, e -> kotlin.Unit.INSTANCE);
            if (now.name.equals("cook")) {
                var beef = new class_1542(w, at.field_1352 - 1, at.field_1351 + 0.1, at.field_1350 + 5,
                    new class_1799(class_1802.field_8046, 3), 0, 0, 0);
                beef.method_6981(p);
                if (!w.method_8649(beef)) throw new AssertionError("No beef");
            }
            if (now.name.equals("shake")) {
                PokemonProperties.Companion.parse("caterpie level=8").create()
                    .sendOut(w, at.method_1031(-2.25, 0, 4), null, e -> kotlin.Unit.INSTANCE);
            }
            System.out.println("WORK scene " + now.name);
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

    private void look(class_310 mc, double x, double y, double z) {
        var p = mc.field_1724;
        var to = base.method_1031(x - 0.5, y, z - 0.5).method_1020(p.method_33571());
        p.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
        p.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
    }

    private static void snap(class_310 mc, String name) {
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("WORK_SHOT " + name));
    }
}
