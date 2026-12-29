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

/**
 * Films Blastoise (Hydro Pump), Gengar (Shadow Ball) and Mewtwo (Psychic) across a quick tap (0 ticks),
 * half charge (25 ticks) and full charge (50 ticks) using real DirectOrder HOLD_PRIMARY/RELEASE_PRIMARY packets.
 * Disposable: never bundled in the mod JAR.
 */
public final class ChargedTrioProbe implements ClientModInitializer {
    private record Scene(String name, String species, String move, int holdTicks, double camX, double camY, double camZ, double lookY, int tailTicks) {}

    private static final boolean AIR = Boolean.getBoolean("fieldlab.airCharge");
    private static final List<Scene> SCENES = AIR ? List.of(
        new Scene("articuno_air", "articuno", "icebeam", 80, -9, 5, 5, 4, 48),
        new Scene("zapdos_air", "zapdos", "thunderbolt", 80, -9, 5, 5, 4, 48),
        new Scene("moltres_air", "moltres", "flamethrower", 80, -9, 5, 5, 4, 48)
    ) : List.of(
        new Scene("blastoise_tap", "blastoise", "hydropump", 0, -6.2, 2.3, 3.2, 1.35, 78),
        new Scene("blastoise_half", "blastoise", "hydropump", 25, -6.2, 2.3, 3.2, 1.35, 78),
        new Scene("blastoise_full", "blastoise", "hydropump", 50, -6.2, 2.3, 3.2, 1.35, 78),
        new Scene("gengar_tap", "gengar", "shadowball", 0, -5.6, 2.1, 3.2, 1.2, 85),
        new Scene("gengar_half", "gengar", "shadowball", 25, -5.6, 2.1, 3.2, 1.2, 85),
        new Scene("gengar_full", "gengar", "shadowball", 50, -5.6, 2.1, 3.2, 1.2, 85),
        new Scene("mewtwo_tap", "mewtwo", "psychic", 0, -6.5, 2.5, 3.2, 1.55, 85),
        new Scene("mewtwo_half", "mewtwo", "psychic", 25, -6.5, 2.5, 3.2, 1.55, 85),
        new Scene("mewtwo_full", "mewtwo", "psychic", 50, -6.5, 2.5, 3.2, 1.55, 85));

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
                mc.method_41735().method_41895("ChargedTrio_World", MinecraftServer.field_17704, class_5285.field_40367,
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
            lookPlayer(mc, 0.0, AIR ? 4.0 : 1.5, 6.0);
            if (tick >= 18) placeEye(mc, now);
            int orderTick = 36;
            int releaseTick = orderTick + now.holdTicks;
            if (tick == 32) snap(mc, "ct_" + now.name + "_before.png");
            if (tick == orderTick) {
                System.out.println("CT order " + now.name + " hold=" + now.holdTicks);
                ClientPlayNetworking.send(new DirectOrder(++seq, OrderPacketKind.TRIGGER_PRIMARY, "", 1.0f, false));
                if (now.holdTicks > 0) {
                    ClientPlayNetworking.send(new DirectOrder(++seq, OrderPacketKind.HOLD_PRIMARY, "", 1.0f, false));
                }
            }
            if (now.holdTicks > 0 && tick == releaseTick) {
                System.out.println("CT release " + now.name + " t=" + (tick - orderTick));
                ClientPlayNetworking.send(new DirectOrder(++seq, OrderPacketKind.RELEASE_PRIMARY, "", 1.0f, false));
            }
            int endShot = releaseTick + now.tailTicks;
            if (tick >= orderTick + 3 && tick <= endShot && (tick - orderTick) % 3 == 0) {
                if (AIR && mc.field_1687.method_8469(partner.method_5628()) instanceof PokemonEntity bird) {
                    System.out.println("CT pose " + now.name + " tick=" + (tick - orderTick)
                        + " pose=" + bird.getCurrentPoseType());
                }
                snap(mc, String.format("ct_%s_%03d.png", now.name, tick - orderTick));
            }
            if (tick >= endShot + 8) {
                System.out.println("CT scene_done " + now.name);
                mc.method_1504(p);
                if (scene + 1 < SCENES.size()) next(mc);
                else {
                    done = true;
                    System.out.println("CT finished");
                    mc.method_1592();
                }
            }
        });
    }

    private void placeEye(class_310 mc, Scene now) {
        if (eye == null) {
            eye = new class_1531(mc.field_1687, base.field_1352, base.field_1351, base.field_1350);
            eye.method_5648(true);
        }
        var spot = base.method_1031(now.camX, now.camY, now.camZ);
        eye.field_6014 = eye.field_6038 = spot.field_1352;
        eye.field_6036 = eye.field_5971 = spot.field_1351;
        eye.field_5969 = eye.field_5989 = spot.field_1350;
        eye.method_23327(spot.field_1352, spot.field_1351, spot.field_1350);
        var lookAt = base.method_1031(0.0, now.lookY, 3.8);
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
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(w, at.method_1031(0.0, AIR ? 3.0 : 0.0, 1.5), null, e -> kotlin.Unit.INSTANCE);
            if (AIR) partner.setFlying(true);
            System.out.println("CT scene " + now.name);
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("CT_SHOT " + name));
    }
}
