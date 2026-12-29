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
 * Captures 5 non-signature official moves across distinct elements and block materials:
 * Poison on stone bricks, Dragon on stone bricks, Fairy on oak planks, Psychic on glass,
 * and Ghost on iron block. Disposable: never bundled in the mod JAR.
 */
public final class ImpactProbe implements ClientModInitializer {
    private record Scene(String name, String species, String move, String wallBlock) {}

    private static final List<Scene> SCENES = List.of(
        new Scene("poison_stone", "arbok", "sludge", "stone_bricks"),
        new Scene("dragon_stone", "dragonite", "dragonrage", "stone_bricks"),
        new Scene("fairy_wood", "clefable", "fairywind", "oak_planks"),
        new Scene("psychic_glass", "alakazam", "psybeam", "glass"),
        new Scene("ghost_iron", "gengar", "nightshade", "iron_block"));

    private boolean entered;
    private int seen, scene = -1, tick;
    private volatile class_243 base;
    private volatile int sceneStart;
    private PokemonEntity partner;
    private class_1531 eye;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("Impact_World", MinecraftServer.field_17704, class_5285.field_40367,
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
            lookPlayer(mc, 0.0, 1.5, 6.0);
            if (tick >= 18) placeEye(mc);
            if (tick == 40) snap(mc, "im_" + now.name + "_before.png");
            if (tick == 50) mc.field_1724.field_3944.method_45730("companions order " + now.species + ", usa " + now.move);
            if (tick >= 52 && tick <= 130 && tick % 2 == 0) {
                snap(mc, String.format("im_%s_%03d.png", now.name, tick - 50));
            }
            if (tick == 145) {
                System.out.println("IM scene_done " + now.name);
                mc.method_1504(p);
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    System.out.println("IM finished");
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
        var spot = base.method_1031(-5.6, 2.2, 3.3);
        eye.field_6014 = eye.field_6038 = spot.field_1352;
        eye.field_6036 = eye.field_5971 = spot.field_1351;
        eye.field_5969 = eye.field_5989 = spot.field_1350;
        eye.method_23327(spot.field_1352, spot.field_1351, spot.field_1350);
        var lookAt = base.method_1031(0.0, 1.35, 3.8);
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
            run(server, at, "fill {-4 0 6} {4 5 7} " + now.wallBlock);
            p.method_7336(class_1934.field_9215);
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 0f);
            var mon = PokemonProperties.Companion.parse(now.species + " level=60 moves=" + now.move).create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(w, at.method_1031(0.0, 0.0, 1.5), null, e -> kotlin.Unit.INSTANCE);
            System.out.println("IM scene " + now.name);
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("IM_SHOT " + name));
    }
}
