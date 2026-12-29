package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import kotlin.Unit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.class_1542;
import net.minecraft.class_1802;
import net.minecraft.class_1934;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_238;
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

/** Disposable probe testing Poison field work: mycelium spread, huge mushroom growth, rotting beef, and mud -> slime. */
public final class PoisonProbe implements ClientModInitializer {
    private static volatile boolean launched, stageReady, done;
    private static volatile int seen, serverTick, pendingDelay;
    private static volatile String pendingShot;
    private static volatile UUID trainer;
    private static volatile class_243 camPos, lookPos, aimTarget;
    private static volatile class_2338 origin;
    private static volatile PokemonEntity partner;
    private static int clientTick, shots;

    private static void snap(class_310 mc, String file) {
        try {
            new File(mc.field_1697, "screenshots").mkdirs();
            class_318.method_22690(mc.field_1697, file, mc.method_1522(),
                msg -> System.out.println("POISON_SHOT " + file + " -> " + msg.getString()));
        } catch (Throwable t) {
            System.out.println("POISON_SHOT_ERR " + file + " " + t);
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

    private static void aimAndWork(MinecraftServer server, class_3222 p, class_243 target) {
        double dx = target.field_1352 - camPos.field_1352;
        double dy = target.field_1351 - (camPos.field_1351 + p.method_5751());
        double dz = target.field_1350 - camPos.field_1350;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(1e-6, Math.hypot(dx, dz))));
        p.field_13987.method_14363(camPos.field_1352, camPos.field_1351, camPos.field_1350, yaw, pitch);
        p.method_36456(yaw);
        p.method_36457(pitch);
        p.method_5847(yaw);
        server.method_3734().method_44252(p.method_5671(), "companions work");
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
            if (done || clientTick >= 1500) {
                System.out.println("POISON_DONE shots=" + shots + " clientTick=" + clientTick);
                mc.method_1592();
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (trainer == null || !server.method_3799()) return;
            var p = server.method_3760().method_14602(trainer);
            if (p == null) return;
            serverTick++;
            var w = p.method_51469();
            if (serverTick == 40) {
                p.method_7336(class_1934.field_9215);
                var src = server.method_3739();
                server.method_3734().method_44252(src, "time set noon");
                server.method_3734().method_44252(src, "weather clear");
                server.method_3734().method_44252(src, "kill @e[type=!player]");
                int bx = (int) Math.floor(p.method_23317());
                int by = (int) Math.floor(p.method_23318());
                int bz = (int) Math.floor(p.method_23321());
                origin = new class_2338(bx, by, bz);
                // Clear generous open-air grass arena with stone border wall behind it
                for (int dx = -8; dx <= 8; dx++) {
                    for (int dz = -6; dz <= 10; dz++) {
                        for (int dy = -1; dy <= 10; dy++) {
                            var bp = new class_2338(bx + dx, by + dy, bz + dz);
                            if (dy == -1) {
                                boolean patch = Math.abs(dx) <= 4 && dz >= 2 && dz <= 7;
                                w.method_8501(bp, (patch ? class_2246.field_10566 : class_2246.field_10340).method_9564());
                            } else {
                                w.method_8501(bp, class_2246.field_10124.method_9564());
                            }
                        }
                    }
                }
                camPos = new class_243(bx - 3.6, by + 1.8, bz - 0.8);
                aimTarget = new class_243(bx + 0.5, by - 0.05, bz + 4.5);
                lookPos = new class_243(bx + 0.3, by + 0.3, bz + 4.2);
                p.field_13987.method_14363(camPos.field_1352, camPos.field_1351, camPos.field_1350, -35f, 15f);

                var mon = PokemonProperties.Companion.parse("crobat level=100").create();
                Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
                partner = mon.sendOut(w, new class_243(bx - 1.5, by, bz + 3.5), null, e -> {
                    e.method_36456(-90f);
                    e.method_5847(-90f);
                    e.method_5636(-90f);
                    e.method_5880(true);
                    return Unit.INSTANCE;
                });
                server.method_3734().method_44252(p.method_5671(), "companions work allow");
                server.method_3734().method_44252(p.method_5671(), "companions work on");
                System.out.println("POISON_READY mon=" + (partner != null ? partner.method_5628() : -1));
                stageReady = true;
            }
            if (!stageReady) return;
            int t = serverTick - 40;
            int bx = origin.method_10263(), by = origin.method_10264(), bz = origin.method_10260();
            // Stage 1: grow red mushroom on mycelium into a huge mushroom
            if (t == 60) {
                w.method_8501(new class_2338(bx + 1, by - 1, bz + 4), class_2246.field_10402.method_9564());
                w.method_8501(new class_2338(bx + 1, by, bz + 4), class_2246.field_10559.method_9564());
                camPos = new class_243(bx - 5.2, by + 2.4, bz - 2.0);
                lookPos = new class_243(bx + 0.6, by + 2.2, bz + 4.2);
                pendingShot = "poison_03_mushroom_before.png";
                pendingDelay = 3;
            }
            if (t == 80) {
                System.out.println("POISON_CMD mushroom");
                aimAndWork(server, p, new class_243(bx + 1.5, by + 0.2, bz + 4.5));
            }
            if (t == 195) {
                boolean stillSmall = w.method_8320(new class_2338(bx + 1, by, bz + 4)).method_27852(class_2246.field_10559);
                System.out.println("POISON_CHECK mushroom_grew=" + (!stillSmall));
                pendingShot = "poison_04_mushroom_after.png";
                pendingDelay = 2;
            }
            // Stage 2: rot dropped raw beef -> rotten flesh
            if (t == 220) {
                if (partner != null && partner.method_5805()) partner.method_5808(bx - 1.5, by, bz + 3.5, -90f, 0f);
                server.method_3734().method_44252(server.method_3739(),
                    String.format("summon minecraft:item %d.5 %d.2 %d.5 {Item:{id:\"minecraft:beef\",count:2}}", bx, by, bz + 4));
            }
            if (t == 235) {
                System.out.println("POISON_CMD rot");
                aimAndWork(server, p, new class_243(bx + 0.5, by + 0.0, bz + 4.5));
            }
            if (t == 360) {
                var items = w.method_8390(class_1542.class, new class_238(bx - 8, by - 2, bz - 4, bx + 8, by + 8, bz + 10), e -> true);
                var found = new StringBuilder();
                int flesh = 0, beef = 0;
                for (var it : items) {
                    found.append(it.method_6983().toString()).append(',');
                    if (it.method_6983().method_31574(class_1802.field_8511)) flesh += it.method_6983().method_7947();
                    if (it.method_6983().method_31574(class_1802.field_8046)) beef += it.method_6983().method_7947();
                }
                int invFlesh = p.method_31548().method_18861(class_1802.field_8511);
                System.out.println("POISON_CHECK rot beef=" + beef + " world_flesh=" + flesh + " inv_flesh=" + invFlesh + " items=[" + found + "]");
                server.method_3734().method_44252(server.method_3739(), "kill @e[type=item]");
            }
            // Stage 3: brew slime (4 mud -> 1 slime_ball)
            if (t == 390) {
                if (partner != null && partner.method_5805()) partner.method_5808(bx - 1.5, by, bz + 3.5, -90f, 0f);
                server.method_3734().method_44252(server.method_3739(),
                    String.format("summon minecraft:item %d.5 %d.2 %d.5 {Item:{id:\"minecraft:mud\",count:4}}", bx, by, bz + 4));
            }
            if (t == 405) {
                System.out.println("POISON_CMD slime");
                aimAndWork(server, p, new class_243(bx + 0.5, by + 0.0, bz + 4.5));
            }
            if (t == 540) {
                var items = w.method_8390(class_1542.class, new class_238(bx - 8, by - 2, bz - 4, bx + 8, by + 8, bz + 10), e -> true);
                var found = new StringBuilder();
                int slime = 0, mud = 0;
                for (var it : items) {
                    found.append(it.method_6983().toString()).append(',');
                    if (it.method_6983().method_31574(class_1802.field_8777)) slime += it.method_6983().method_7947();
                    if (it.method_6983().method_31574(class_1802.field_37537)) mud += it.method_6983().method_7947();
                }
                int invSlime = p.method_31548().method_18861(class_1802.field_8777);
                System.out.println("POISON_CHECK slime mud=" + mud + " world_slime=" + slime + " inv_slime=" + invSlime + " items=[" + found + "]");
                done = true;
            }
        });
    }
}
