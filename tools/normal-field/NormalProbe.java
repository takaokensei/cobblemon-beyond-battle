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
 * Plays the Normal recipes in the real client, with the real key, and photographs them.
 * Run with tools/normal-field/scene.gradle in a disposable world only.
 */
public final class NormalProbe implements ClientModInitializer {
    private record Scene(String name, String partner, String input, String output, String fire) {}

    private static final List<Scene> SCENES = List.of(
        new Scene("steak", "ursaring level=95", "minecraft:beef", "minecraft:cooked_beef", "campfire"),
        new Scene("leek", "eevee level=10", "cobblemon:medicinal_leek", "cobblemon:roasted_leek", "soul_campfire"),
        new Scene("cancel", "eevee level=10", "minecraft:potato", "minecraft:baked_potato", "campfire"));

    private volatile boolean verified;
    private boolean canceled;
    private boolean entered;
    private int seen, scene = -1, tick;
    private volatile class_243 base;
    private volatile int sceneStart;
    private PokemonEntity partner;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay && scene >= 0 && SCENES.get(scene).name.equals("cancel") && tick >= 85
                    && message.getString().equals(class_2561.method_43471("msg.companions.order_canceled").getString())) {
                canceled = true;
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("Normal_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            if (scene < 0) { if (++tick > 100) next(mc); return; }
            // Follow the server's clock. A slow machine can stall it for seconds while the client goes on.
            if (base == null || mc.method_1576().method_3780() - sceneStart <= tick) return;
            tick++;
            var now = SCENES.get(scene);
            look(mc, tick < 86 ? -0.5 : 0.1, tick < 86 ? 0.25 : 0.75, 6.5);
            var chat = mc.field_1724.field_3944;
            if (tick == 40 && scene == 0) chat.method_45730("companions work allow");
            if (tick == 50) chat.method_45730("companions work on");
            if (tick == 70) snap(mc, "meal_" + now.name + "_before.png");
            if (tick == 80) class_304.method_1420(class_3675.method_15985(71, 0)); // G via KeyMapping.click
            if (tick == 85 && now.name.equals("cancel")) chat.method_45730("companions stop");
            // Include the impact and return even when rendering lags a few server ticks behind.
            if (tick > 84 && tick <= 234 && tick % 6 == 0) snap(mc, String.format("meal_%s_%03d.png", now.name, tick));
            if (tick == 270) {
                var server = mc.method_1576();
                var id = mc.field_1724.method_5667();
                server.execute(() -> {
                    var player = server.method_3760().method_14602(id);
                    String items = now.name.equals("cancel")
                        ? "@e[type=item,limit=1,sort=nearest] contents " + now.input
                        : player.method_5845() + " container.* " + now.output;
                    int count = run(server, base, "execute if items entity " + items);
                    System.out.println("MEAL " + now.name + " result " + count);
                    verified = count == 3 && run(server, base, "execute if block {-1 0 6} " + now.fire + "[lit=true]") == 1;
                });
            }
            if (tick == 300) {
                if (now.name.equals("cancel") && !canceled) throw new AssertionError("No cancellation reply");
                if (!verified) throw new AssertionError("Normal work failed: " + now.name);
                snap(mc, "meal_" + now.name + "_result.png");
            }
            if (tick == 320) {
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    System.out.println("MEAL finished");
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
            run(server, at, "time set 12700");
            run(server, at, "difficulty peaceful");
            run(server, at, "kill @e[type=item]");
            run(server, at, "fill {-9 0 -4} {9 6 14} air");
            run(server, at, "fill {-9 -1 -4} {9 -1 14} grass_block");
            run(server, at, "setblock {-1 0 6} " + now.fire + "[lit=true]");
            run(server, at, "summon item {0.65 0.1 6.15} {Item:{id:\"" + now.input + "\",count:3}}");
            p.method_7336(class_1934.field_9215);
            p.method_31548().method_5448();
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 10f);
            var props = PokemonProperties.Companion.parse(now.partner);
            var mon = props.create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(w, at.method_1031(1.9, 0, 4), null, e -> kotlin.Unit.INSTANCE);
            System.out.println("MEAL scene " + now.name);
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("MEAL_SHOT " + name));
    }
}
