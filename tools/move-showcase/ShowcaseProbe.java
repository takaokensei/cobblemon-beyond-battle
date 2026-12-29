package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import kotlin.Unit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.class_1934;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_318;
import net.minecraft.class_3222;
import net.minecraft.class_5285;
import net.minecraft.class_5317;
import net.minecraft.class_5498;
import net.minecraft.server.MinecraftServer;
import java.io.File;
import java.util.UUID;

/** Disposable probe ordering 4 newly added Cobblemon showcase moves through the real command flow. */
public final class ShowcaseProbe implements ClientModInitializer {
    private static volatile boolean launched, stageReady, done;
    private static volatile int seen, serverTick, pendingDelay, pendingDelay2;
    private static volatile String pendingShot, pendingShot2;
    private static volatile UUID trainer;
    private static volatile class_243 camPos, lookPos, aimWallPos, monPos;
    private static volatile Pokemon charmeleon;
    private static volatile PokemonEntity monEntity;
    private static int clientTick, shots;

    private static void snap(class_310 mc, String file) {
        try {
            new File(mc.field_1697, "screenshots").mkdirs();
            class_318.method_22690(mc.field_1697, file, mc.method_1522(),
                msg -> System.out.println("SHOWCASE_SHOT " + file + " -> " + msg.getString()));
        } catch (Throwable t) {
            System.out.println("SHOWCASE_SHOT_ERR " + file + " " + t);
        }
    }

    private static void moveCam(class_310 mc, class_243 pos, class_243 target) {
        var p = mc.field_1724;
        if (p == null) return;
        p.method_5808(pos.field_1352, pos.field_1351, pos.field_1350, p.method_36454(), p.method_36455());
        var eye = p.method_33571();
        double dx = target.field_1352 - eye.field_1352;
        double dy = target.field_1351 - eye.field_1351;
        double dz = target.field_1350 - eye.field_1350;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(1e-6, Math.hypot(dx, dz))));
        p.method_36456(yaw);
        p.method_36457(pitch);
        p.method_5847(yaw);
    }

    private static void order(MinecraftServer server, class_3222 p, String phrase, String shot1, int delay1, String shot2, int delay2) {
        double dx = aimWallPos.field_1352 - camPos.field_1352;
        double dy = aimWallPos.field_1351 - (camPos.field_1351 + p.method_5751());
        double dz = aimWallPos.field_1350 - camPos.field_1350;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(1e-6, Math.hypot(dx, dz))));
        p.field_13987.method_14363(camPos.field_1352, camPos.field_1351, camPos.field_1350, yaw, pitch);
        p.method_36456(yaw);
        p.method_36457(pitch);
        p.method_5847(yaw);
        server.method_3734().method_44252(p.method_5671(), "companions order " + phrase);
        System.out.println("SHOWCASE_ORDER " + phrase + " d1=" + delay1 + " d2=" + delay2);
        pendingShot = shot1;
        pendingDelay = delay1;
        pendingShot2 = shot2;
        pendingDelay2 = delay2;
    }

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) {
            throw new IllegalStateException("Use disposable test world only");
        }
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mc.method_1530()) return;
            if (!launched && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                launched = true;
                mc.method_41735().method_41895(
                    "Demo_World", MinecraftServer.field_17704, class_5285.field_40367, class_5317::method_41598, mc.field_1755);
            }
            if (mc.field_1724 == null || mc.field_1687 == null) return;
            trainer = mc.field_1724.method_5667();
            clientTick++;
            if (mc.field_1755 != null && (mc.field_1755.getClass().getName().equals("net.minecraft.class_417")
                || (clientTick < 85 && mc.field_1755.getClass().getName().equals("net.minecraft.class_434")))) {
                mc.method_1507(null);
            }
            if (camPos != null && lookPos != null) {
                mc.field_1690.method_31043(class_5498.field_26664);
                moveCam(mc, camPos, lookPos);
            }
            if (pendingShot != null && --pendingDelay <= 0) {
                String name = pendingShot;
                pendingShot = null;
                snap(mc, name);
                shots++;
            }
            if (pendingShot2 != null && --pendingDelay2 <= 0) {
                String name = pendingShot2;
                pendingShot2 = null;
                snap(mc, name);
                shots++;
            }
            if (done || clientTick >= 1200) {
                System.out.println("SHOWCASE_DONE shots=" + shots + " clientTick=" + clientTick);
                mc.method_1592();
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (trainer == null || !server.method_3799()) return;
            var p = server.method_3760().method_14602(trainer);
            if (p == null) return;
            serverTick++;
            if (serverTick == 40) {
                p.method_7336(class_1934.field_9215);
                var src = server.method_3739();
                server.method_3734().method_44252(src, "time set noon");
                server.method_3734().method_44252(src, "weather clear");
                server.method_3734().method_44252(src, "kill @e[type=!player]");
                double x = Math.floor(p.method_23317()) + 0.5;
                double y = Math.floor(p.method_23318());
                double z = Math.floor(p.method_23321()) + 0.5;
                var w = p.method_51469();
                for (int dx = -7; dx <= 7; dx++) {
                    for (int dz = -4; dz <= 8; dz++) {
                        for (int dy = -1; dy <= 5; dy++) {
                            var bp = new class_2338((int) Math.floor(x) + dx, (int) y + dy, (int) Math.floor(z) + dz);
                            boolean wall = dy == -1 || dz == 6 || dx == 5;
                            w.method_8501(bp, (wall ? class_2246.field_10340 : class_2246.field_10124).method_9564());
                        }
                    }
                }
                monPos = new class_243(x + 0.2, y, z + 3.0);
                camPos = new class_243(x - 3.6, y + 0.2, z + 0.6);
                aimWallPos = new class_243(x + 4.5, y + 1.0, z + 3.0);
                lookPos = new class_243(monPos.field_1352, monPos.field_1351 + 1.1, monPos.field_1350);
                p.field_13987.method_14363(camPos.field_1352, camPos.field_1351, camPos.field_1350, -55f, 0f);
                var mon = PokemonProperties.Companion.parse("charmeleon level=40").create();
                String[] moves = {"swordsdance", "protect", "lightscreen"};
                for (int i = 0; i < moves.length; i++) {
                    var tmpl = Moves.getByName(moves[i]);
                    if (tmpl != null) mon.getMoveSet().setMove(i, tmpl.create());
                }
                Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
                charmeleon = mon;
                monEntity = mon.sendOut(w, monPos, null, e -> {
                    e.method_36456(-90f);
                    e.method_5847(-90f);
                    e.method_5636(-90f);
                    e.method_5880(true);
                    return Unit.INSTANCE;
                });
                System.out.println("SHOWCASE_READY mon=" + (monEntity != null ? monEntity.method_5628() : -1));
                stageReady = true;
            }
            if (!stageReady) return;
            int t = serverTick - 40;
            if (t == 120) {
                order(server, p, "usa swords dance", "showcase_swordsdance_a.png", 35, "showcase_swordsdance_b.png", 55);
            }
            if (t == 240) server.method_3734().method_44252(p.method_5671(), "companions stop");
            if (t == 260) order(server, p, "usa protect", "showcase_protect_a.png", 35, "showcase_protect_b.png", 50);
            if (t == 370) server.method_3734().method_44252(p.method_5671(), "companions stop");
            if (t == 390) order(server, p, "usa light screen", "showcase_lightscreen_a.png", 42, "showcase_lightscreen_b.png", 56);
            if (t == 500) done = true;
        });
    }
}
