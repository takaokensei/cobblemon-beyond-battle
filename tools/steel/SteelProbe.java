package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

/** Runs real G orders in the disposable client and checks the integrated server, including a Fabric veto. */
public final class SteelProbe implements ClientModInitializer {
    private static final boolean BASELINE = Boolean.getBoolean("steel.baseline");
    private static final String[] SCENES = {"row", "return", "cancel"};
    private int scene = -1, tick, seen;
    private boolean entered;
    private volatile boolean verified, vetoed;
    private volatile class_2338 claim;
    private volatile class_243 base;
    private volatile int sceneStart;
    private PokemonEntity partner;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
            if (!pos.equals(claim)) return true;
            vetoed = true;
            return false;
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895("Steel_World", MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            if (scene < 0) { if (++tick > 100) next(mc); return; }
            if (base == null || mc.method_1576().method_3780() - sceneStart <= tick) return;
            tick++;
            var name = SCENES[scene];
            mc.field_1690.field_1842 = scene == 0;
            look(mc, 0.5, scene == 1 ? 0 : 0.65, 4.5);
            var chat = mc.field_1724.field_3944;
            if (tick == 40 && scene == 0) chat.method_45730("companions work allow");
            if (tick == 50) chat.method_45730("companions work on");
            if (tick == 70) snap(mc, "steel_" + name + "_before.png");
            if (tick == 80) class_304.method_1420(class_3675.method_15985(71, 0)); // G
            if (tick == 85 && scene == 2) chat.method_45730("companions stop");
            if (scene != 2 && tick >= 105 && tick <= 195 && tick % 5 == 0)
                snap(mc, "steel_" + name + "_" + tick + ".png");
            if (tick == 275) {
                var server = mc.method_1576();
                var id = mc.field_1724.method_5667();
                server.execute(() -> {
                    if (scene == 1) {
                        var player = server.method_3760().method_14602(id);
                        // Wild animals drop unrelated items even in Peaceful. Count every anvil in the world.
                        String inventory = "items entity " + player.method_5845() + " container.* minecraft:";
                        boolean exact = run(server, base, "execute if " + inventory + "anvil") == 2;
                        for (var idName : new String[]{"anvil", "chipped_anvil", "damaged_anvil"}) {
                            String filter = "@e[type=item,nbt={Item:{id:\"minecraft:" + idName + "\"}}]";
                            exact &= run(server, base, "execute unless entity " + filter) == 1;
                            if (!idName.equals("anvil"))
                                exact &= run(server, base, "execute unless " + inventory + idName) == 1;
                        }
                        verified = exact;
                    } else {
                        boolean repaired = !BASELINE && scene == 0;
                        verified = (!repaired || vetoed)
                            && block(server, 0, repaired ? "anvil[facing=east]" : "damaged_anvil[facing=east]")
                            && block(server, 1, repaired ? "anvil[facing=north]" : "chipped_anvil[facing=north]")
                            && block(server, -1, "damaged_anvil[facing=west]");
                    }
                    if (verified) System.out.println("STEEL verified " + name);
                });
            }
            if (tick == 295) {
                snap(mc, "steel_" + name + "_result.png");
                if (!verified) throw new AssertionError("Steel check failed for " + name);
            }
            if (tick == 325) {
                if (!BASELINE && scene + 1 < SCENES.length) next(mc);
                else mc.method_1592();
            }
        });
    }

    private boolean block(MinecraftServer server, int x, String state) {
        return run(server, base, "execute if block {" + x + " 0 4} " + state) == 1;
    }

    private void next(class_310 mc) {
        scene++;
        tick = 0;
        verified = vetoed = false;
        var previous = base;
        base = null;
        var server = mc.method_1576();
        var id = mc.field_1724.method_5667();
        server.execute(() -> {
            var p = server.method_3760().method_14602(id);
            if (partner != null) partner.getPokemon().recall();
            var at = previous != null ? previous : new class_243(Math.floor(p.method_23317()) + 0.5,
                Math.floor(p.method_23318()), Math.floor(p.method_23321()) + 0.5);
            run(server, at, "difficulty peaceful");
            run(server, at, "gamerule doDaylightCycle false");
            run(server, at, "time set 5000");
            run(server, at, "kill @e[type=item]");
            run(server, at, "fill {-9 0 -4} {9 7 14} air");
            run(server, at, "fill {-9 -1 -4} {9 -1 14} grass_block");
            run(server, at, "fill {-4 -1 1} {4 -1 6} spruce_planks");
            run(server, at, "fill {-3 -1 4} {3 -1 4} polished_andesite");
            claim = null;
            if (scene == 1) {
                run(server, at, "summon item {0.5 0.1 4.5} {Item:{id:\"minecraft:chipped_anvil\",count:2}}");
            } else {
                run(server, at, "fill {-1 0 -1} {1 1 0} spruce_planks");
                run(server, at, "setblock {0 0 4} damaged_anvil[facing=east]");
                run(server, at, "setblock {1 0 4} chipped_anvil[facing=north]");
                run(server, at, "setblock {-1 0 4} damaged_anvil[facing=west]");
                if (scene == 0) claim = class_2338.method_49637(at.field_1352 - 1, at.field_1351, at.field_1350 + 4);
            }
            p.method_7336(class_1934.field_9215);
            p.method_31548().method_5448();
            p.field_13987.method_14363(at.field_1352, at.field_1351 + (scene == 1 ? 0 : 2), at.field_1350, 0f, 10f);
            var mon = PokemonProperties.Companion.parse(scene == 1 ? "aron level=60" : "scizor level=90").create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(p.method_51469(), at.method_1031(2.0, 0, 2.7), null, e -> kotlin.Unit.INSTANCE);
            System.out.println("STEEL scene " + SCENES[scene]);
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
        if (!line.startsWith("execute ")) {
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("STEEL_SHOT " + name));
    }
}
