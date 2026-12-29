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
 * Plays Bug field work scenes in the real client and verifies cobweb spinning, composting, and cancel.
 * Disposable: never bundled in the mod.
 */
public final class BugProbe implements ClientModInitializer {
    private record Scene(String name, String species, String setup) {}

    private static final List<Scene> SCENES = List.of(
        new Scene("web", "butterfree level=60", "summon item {-0.8 0.1 5.5} {Item:{id:\"minecraft:string\",count:8}}"),
        new Scene("compost", "butterfree level=60", "summon item {-0.8 0.1 5.5} {Item:{id:\"minecraft:wheat_seeds\",count:8}}"),
        new Scene("cancel", "butterfree level=60", "summon item {-0.8 0.1 5.5} {Item:{id:\"minecraft:string\",count:8}}"));

    private boolean entered;
    private volatile boolean cancelConfirmed;
    private volatile boolean verified;
    private int seen, scene = -1, tick;
    private volatile class_243 base;
    private volatile int sceneStart;
    private PokemonEntity partner;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            var text = message.getString().toLowerCase(java.util.Locale.ROOT);
            if (overlay && scene >= 0 && SCENES.get(scene).name.equals("cancel") && tick >= 84
                    && (text.contains("cancel"))) {
                cancelConfirmed = true;
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("Bug_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            if (scene < 0) { if (++tick > 100) next(mc); return; }
            if (base == null || mc.method_1576().method_3780() - sceneStart <= tick) return;
            tick++;
            var now = SCENES.get(scene);
            boolean aim = tick < 84 || (tick < 110 && !now.name.equals("cancel"));
            look(mc, aim ? -0.8 : -0.4, aim ? 0.1 : 0.8, aim ? 5.5 : 5.0);
            var chat = mc.field_1724.field_3944;
            if (tick == 40 && scene == 0) chat.method_45730("companions work allow");
            if (tick == 50) chat.method_45730("companions work on");
            if (tick == 70) snap(mc, "bug_" + now.name + "_before.png");
            if (tick == 80) class_304.method_1420(class_3675.method_15985(71, 0)); // G
            if (tick == 85 && now.name.equals("cancel")) chat.method_45730("companions stop");
            if (tick > 84 && tick <= 170 && tick % 6 == 0) snap(mc, String.format("bug_%s_%03d.png", now.name, tick));
            if (tick == 250) snap(mc, "bug_" + now.name + "_result.png");
            if (tick == 260) verify(mc, now.name);
            if (tick == 300) {
                if (!verified) throw new AssertionError("Verification did not complete for " + now.name);
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    System.out.println("BUG finished");
                    mc.method_1592();
                }
            }
        });
    }

    private void verify(class_310 mc, String sceneName) {
        var server = mc.method_1576();
        var id = mc.field_1724.method_5667();
        var origin = base;
        server.execute(() -> {
            var p = server.method_3760().method_14602(id);
            var w = p.method_51469();
            switch (sceneName) {
                case "web" -> {
                    int webs = countItem(p, w, origin, "minecraft:cobweb");
                    int str = countItem(p, w, origin, "minecraft:string");
                    if (webs != 2 || str != 0) throw new AssertionError("web expected 2/0, got " + webs + "/" + str);
                    System.out.println("BUG verified web cobweb=" + webs + " string=" + str);
                }
                case "compost" -> {
                    int meal = countItem(p, w, origin, "minecraft:bone_meal");
                    int seeds = countItem(p, w, origin, "minecraft:wheat_seeds");
                    if (meal != 2 || seeds != 0) throw new AssertionError("compost expected 2/0, got " + meal + "/" + seeds);
                    System.out.println("BUG verified compost bone_meal=" + meal + " wheat_seeds=" + seeds);
                }
                case "cancel" -> {
                    if (!cancelConfirmed) throw new AssertionError("cancel message not observed");
                    int webs = countItem(p, w, origin, "minecraft:cobweb");
                    int str = countItem(p, w, origin, "minecraft:string");
                    if (webs != 0 || str != 8) throw new AssertionError("cancel expected 0/8, got " + webs + "/" + str);
                    System.out.println("BUG verified cancel cobweb=" + webs + " string=" + str);
                }
                default -> throw new AssertionError("Unknown scene " + sceneName);
            }
            verified = true;
        });
    }

    private static int countItem(class_3222 p, class_3218 w, class_243 origin, String itemId) {
        int total = 0;
        var inv = p.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            var st = inv.method_5438(i);
            if (st.method_7947() > 0 && class_7923.field_41178.method_10221(st.method_7909()).toString().equals(itemId)) {
                total += st.method_7947();
            }
        }
        var box = new class_238(origin.field_1352 - 12, origin.field_1351 - 4, origin.field_1350 - 8,
            origin.field_1352 + 12, origin.field_1351 + 8, origin.field_1350 + 16);
        for (var e : w.method_18467(class_1542.class, box)) {
            var st = e.method_6983();
            if (st.method_7947() > 0 && class_7923.field_41178.method_10221(st.method_7909()).toString().equals(itemId)) {
                total += st.method_7947();
            }
        }
        return total;
    }

    private void next(class_310 mc) {
        scene++;
        tick = 0;
        verified = false;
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
            run(server, at, "gamerule doDaylightCycle false");
            run(server, at, "time set 6000");
            run(server, at, "kill @e[type=item]");
            run(server, at, "fill {-9 0 -4} {9 6 14} air");
            run(server, at, "fill {-9 -1 -4} {9 -1 14} smooth_stone");
            run(server, at, now.setup);
            p.method_7336(class_1934.field_9215);
            p.method_31548().method_5448();
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 10f);
            var mon = PokemonProperties.Companion.parse(now.species).create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(w, at.method_1031(1.9, 0, 4), null, e -> kotlin.Unit.INSTANCE);
            System.out.println("BUG scene " + now.name);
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("BUG_SHOT " + name));
    }
}
