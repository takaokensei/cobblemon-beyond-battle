package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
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
import net.minecraft.class_5285;
import net.minecraft.class_5317;
import net.minecraft.class_5498;
import net.minecraft.server.MinecraftServer;
import java.io.File;
import java.util.Locale;
import java.util.UUID;

/** Disposable client probe verifying Pikachu calm, sad (low HP), and angry (nearby zombie) reactions. */
public final class EmotionProbe implements ClientModInitializer {
    private static volatile boolean launched, stageReady, done;
    private static volatile int seen, serverTick, pendingDelay, entityId = -1;
    private static volatile String pendingShot;
    private static volatile UUID trainer;
    private static volatile class_243 camPos, lookPos, monPos;
    private static volatile Pokemon pikachu;
    private static volatile PokemonEntity monEntity;
    private static int clientTick, shots;

    private static void snap(class_310 mc, String file) {
        try {
            if (mc.field_1687 != null && entityId >= 0) {
                var e = mc.field_1687.method_8469(entityId);
                if (e instanceof PokemonEntity pe && pe.getDelegate() instanceof PosableState pose) {
                    System.out.println("EMOTION_POSE file=" + file + " bodyYaw=" + String.format(Locale.ROOT, "%.1f", pe.field_6283)
                        + " headYaw=" + String.format(Locale.ROOT, "%.1f", pe.field_6241)
                        + " pitch=" + String.format(Locale.ROOT, "%.1f", pe.method_36455()));
                    for (var anim : pose.getActiveAnimations()) {
                        if (anim instanceof BedrockActiveAnimation b) {
                            System.out.println("EMOTION_CLIP file=" + file + " clip=" + b.getAnimation().getName());
                        }
                    }
                }
            }
            new File(mc.field_1697, "screenshots").mkdirs();
            class_318.method_22690(mc.field_1697, file, mc.method_1522(),
                msg -> System.out.println("EMOTION_SHOT " + file + " -> " + msg.getString()));
        } catch (Throwable t) {
            System.out.println("EMOTION_SHOT_ERR " + file + " " + t);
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

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) {
            throw new IllegalStateException("Use disposable test world only");
        }
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mc.method_1530()) return;
            if (!launched && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                launched = true;
                System.out.println("EMOTION_PROBE launching");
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
            if (done || clientTick >= 900) {
                System.out.println("EMOTION_DONE shots=" + shots + " clientTick=" + clientTick);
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
                for (int dx = -8; dx <= 8; dx++) {
                    for (int dz = -4; dz <= 8; dz++) {
                        for (int dy = -1; dy <= 5; dy++) {
                            var bp = new class_2338((int) Math.floor(x) + dx, (int) y + dy, (int) Math.floor(z) + dz);
                            w.method_8501(bp, (dy == -1 || dz == 6 ? class_2246.field_10340 : class_2246.field_10124).method_9564());
                        }
                    }
                }
                monPos = new class_243(x, y, z + 2.8);
                camPos = new class_243(x, y, z - 0.8);
                lookPos = new class_243(x, y + 0.6, z + 2.8);
                p.field_13987.method_14363(camPos.field_1352, camPos.field_1351, camPos.field_1350, 0f, 0f);
                var mon = PokemonProperties.Companion.parse("pikachu level=20").create();
                Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
                pikachu = mon;
                monEntity = mon.sendOut(w, monPos, null, e -> {
                    e.method_36456(180f);
                    e.method_5847(180f);
                    e.method_5636(180f);
                    e.method_5880(true);
                    return Unit.INSTANCE;
                });
                entityId = monEntity != null ? monEntity.method_5628() : -1;
                System.out.println("EMOTION_SPAWN pikachu id=" + entityId + " maxHp=" + mon.getMaxHealth());
                stageReady = true;
            }
            if (!stageReady) return;
            int t = serverTick - 40;
            if (t == 110) {
                server.method_3734().method_44252(p.method_5671(), "companions order fica");
                System.out.println("EMOTION_STAY issued");
            }
            if (t == 135) {
                pendingShot = "emotion_01_calm.png";
                pendingDelay = 1;
            }
            if (t == 160 && pikachu != null) {
                int low = Math.max(1, pikachu.getMaxHealth() / 4);
                pikachu.setCurrentHealth(low);
                System.out.println("EMOTION_SAD hp=" + low + "/" + pikachu.getMaxHealth());
                pendingShot = "emotion_02_sad.png";
                pendingDelay = 8;
            }
            if (t == 205 && pikachu != null) {
                pikachu.setCurrentHealth(pikachu.getMaxHealth());
                double zx = monPos.field_1352 + 2.7;
                double zy = monPos.field_1351;
                double zz = monPos.field_1350 + 0.6;
                server.method_3734().method_44252(server.method_3739(),
                    String.format(Locale.ROOT, "summon minecraft:zombie %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b}", zx, zy, zz));
                System.out.println("EMOTION_ANGRY zombie spawned at " + zx + "," + zy + "," + zz);
                pendingShot = "emotion_03_angry.png";
                pendingDelay = 10;
            }
            if (t == 240) {
                done = true;
            }
        });
    }
}
