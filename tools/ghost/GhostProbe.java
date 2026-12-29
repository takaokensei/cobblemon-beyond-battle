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
 * Plays the Ghost recipes in the real client, with the real key, and photographs them.
 * Disposable: only `tools/lab.py work` runs it, and it is never bundled in the mod.
 */
public final class GhostProbe implements ClientModInitializer {
    private record Scene(String name, double aimY, String condition, int count, String... setup) {}

    private static final List<Scene> SCENES = List.of(
        new Scene("sculk", 0.5, "block {-1 0 6} minecraft:sculk", 1,
            "fill {-3 0 6} {1 1 6} moss_block", "fill {-3 -1 4} {1 -1 6} moss_block"),
        new Scene("haunt", 0, "items entity @me container.* minecraft:jack_o_lantern", 3,
            "summon item {-0.5 0.1 6.0} {Item:{id:\"minecraft:pumpkin\",count:3}}"),
        new Scene("echo", 0, "items entity @me container.* minecraft:echo_shard", 1,
            "summon item {-0.5 0.1 6.0} {Item:{id:\"minecraft:amethyst_shard\",count:8}}"));

    private volatile boolean verified;
    private boolean entered;
    private int seen, scene = -1, tick;
    private volatile class_243 base;
    private volatile int sceneStart;
    private PokemonEntity partner;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("Ghost_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            if (scene < 0) { if (++tick > 100) next(mc); return; }
            // Follow the server's clock. A slow machine can stall it for seconds while the client goes on.
            if (base == null || mc.method_1576().method_3780() - sceneStart <= tick) return;
            tick++;
            var now = SCENES.get(scene);
            look(mc, -0.5, now.aimY, 6);
            var chat = mc.field_1724.field_3944;
            if (tick == 40 && scene == 0) chat.method_45730("companions work allow");
            if (tick == 50) chat.method_45730("companions work on");
            if (tick == 70) snap(mc, "ghost_" + now.name + "_before.png");
            if (tick == 80) class_304.method_1420(class_3675.method_15985(71, 0)); // G via KeyMapping.click
            // Include the impact and return even when rendering lags a few server ticks behind.
            if (tick > 84 && tick <= 234 && tick % 6 == 0) snap(mc, String.format("ghost_%s_%03d.png", now.name, tick));
            if (tick == 270) {
                var server = mc.method_1576();
                var id = mc.field_1724.method_5667();
                server.execute(() -> {
                    var player = server.method_3760().method_14602(id);
                    int count = run(server, base, "execute if " + now.condition.replace("@me", player.method_5845()));
                    System.out.println("GHOST " + now.name + " result " + count);
                    verified = count == now.count;
                });
            }
            if (tick == 300) {
                if (!verified) throw new AssertionError("Ghost work failed: " + now.name);
                snap(mc, "ghost_" + now.name + "_result.png");
            }
            if (tick == 320) {
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    System.out.println("GHOST finished");
                    mc.method_1592();
                }
            }
        });
    }

    private void next(class_310 mc) {
        scene++;
        verified = false;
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
            // A wild animal in the line of the move cancels it.
            run(server, at, "gamerule doMobSpawning false");
            run(server, at, "kill @e[type=!player]");
            run(server, at, "fill {-9 0 -4} {9 6 14} air");
            run(server, at, "fill {-9 -1 -4} {9 -1 14} grass_block");
            for (var line : now.setup) run(server, at, line);
            p.method_7336(class_1934.field_9215);
            p.method_31548().method_5448();
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 10f);
            var props = PokemonProperties.Companion.parse("gengar level=80");
            var mon = props.create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(w, at.method_1031(1.9, 0, 4), null, e -> kotlin.Unit.INSTANCE);
            System.out.println("GHOST scene " + now.name);
            sceneStart = server.method_3780();
            base = at;
        });
    }

    private static int run(MinecraftServer server, class_243 at, String line) {
        var full = java.util.regex.Pattern.compile("\\{(-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)}").matcher(line).replaceAll(m -> {
            double x = at.field_1352 - 0.5 + Double.parseDouble(m.group(1)), y = at.field_1351 + Double.parseDouble(m.group(2)),
                z = at.field_1350 - 0.5 + Double.parseDouble(m.group(3));
            return m.group().contains(".") ? String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f", x, y, z)
                : (int) Math.floor(x) + " " + (int) Math.floor(y) + " " + (int) Math.floor(z);
        });
        if (!line.startsWith("execute if ")) {
            server.method_3734().method_44252(server.method_3739(), full);
            return 0;
        }
        try {
            return server.method_3734().method_9235().execute(full, server.method_3739().method_9217());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(full, e);
        }
    }

    private void look(class_310 mc, double x, double y, double z) {
        var p = mc.field_1724;
        var to = base.method_1031(x - 0.5, y, z - 0.5).method_1020(p.method_33571());
        p.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
        p.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
    }

    private static void snap(class_310 mc, String name) {
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("GHOST_SHOT " + name));
    }
}
