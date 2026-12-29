package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;

/**
 * Reusable disposable client harness driven by a JSON suite passed via {@code -Dcompanions.scene=<path>}.
 * Never bundled in the mod JAR. Run with {@code python3 tools/lab.py scene --scene <path>}.
 */
public final class SceneHarness implements ClientModInitializer {
    private SceneSpec.Suite suite;
    private volatile boolean verified;
    private boolean entered;
    private boolean allowedOnce;
    private int seen;
    private int sceneIndex = -1;
    private int tick;
    private volatile class_243 base;
    private volatile int sceneStart;
    private PokemonEntity partner;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) {
            throw new IllegalStateException("SceneHarness is disposable-only");
        }
        String scenePath = System.getProperty("companions.scene");
        if (scenePath == null || scenePath.isBlank()) {
            throw new IllegalStateException("Missing -Dcompanions.scene=<path>");
        }
        try {
            suite = SceneSpec.load(Path.of(scenePath));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read scene suite: " + scenePath, e);
        }

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!entered && mc.method_1530() && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                mc.method_41735().method_41895(
                    suite.worldName(), MinecraftServer.field_17704, class_5285.field_40367,
                    class_5317::method_41598, mc.field_1755
                );
            }
            if (mc.field_1724 == null || mc.field_1687 == null || mc.method_1576() == null) return;
            if (mc.field_1755 != null) mc.method_1507(null);
            if (sceneIndex < 0) {
                if (++tick > 100) next(mc);
                return;
            }
            if (base == null || mc.method_1576().method_3780() - sceneStart <= tick) return;
            tick++;
            SceneSpec.Scene now = suite.scenes().get(sceneIndex);
            look(mc, now.aim()[0], now.aim()[1], now.aim()[2]);
            var chat = mc.field_1724.field_3944;
            if (now.fieldWork() && tick == 40 && !allowedOnce) {
                allowedOnce = true;
                chat.method_45730("companions work allow");
            }
            if (now.fieldWork() && tick == 50) {
                chat.method_45730("companions work on");
            }
            if (tick == now.beforeTick()) snap(mc, suite.name() + "_" + now.name() + "_before.png");
            if (tick == now.actionTick()) class_304.method_1420(class_3675.method_15985(now.keyCode(), 0));
            if (now.shotEvery() > 0 && tick >= now.shotStart() && tick <= now.shotEnd() && (tick - now.shotStart()) % now.shotEvery() == 0) {
                snap(mc, String.format("%s_%s_%03d.png", suite.name(), now.name(), tick));
            }
            if (tick == now.checkTick()) {
                var server = mc.method_1576();
                var id = mc.field_1724.method_5667();
                server.execute(() -> {
                    var player = server.method_3760().method_14602(id);
                    String query = "execute if " + now.expect().replace("@me", player.method_5845());
                    int count = run(server, base, query);
                    System.out.println("SCENE " + suite.name() + " " + now.name() + " result " + count);
                    verified = count == now.count();
                });
            }
            if (tick == now.resultTick()) {
                if (!verified) throw new AssertionError("Scene failed: " + suite.name() + "/" + now.name());
                snap(mc, suite.name() + "_" + now.name() + "_result.png");
            }
            if (tick >= now.duration()) {
                if (sceneIndex + 1 < suite.scenes().size()) next(mc);
                else {
                    System.out.println("SCENE finished " + suite.name());
                    mc.method_1592();
                }
            }
        });
    }

    private void next(class_310 mc) {
        sceneIndex++;
        verified = false;
        tick = 0;
        base = null;
        SceneSpec.Scene now = suite.scenes().get(sceneIndex);
        var server = mc.method_1576();
        var id = mc.field_1724.method_5667();
        server.execute(() -> {
            var p = server.method_3760().method_14602(id);
            var w = p.method_51469();
            if (partner != null) partner.getPokemon().recall();
            var at = new class_243(
                Math.floor(p.method_23317()) + 0.5,
                sceneIndex == 0 ? Math.floor(p.method_23318()) : p.method_23318(),
                Math.floor(p.method_23321()) + 0.5
            );
            run(server, at, "gamerule doDaylightCycle false");
            run(server, at, "time set " + now.time());
            // A passing animal in the line of the move cancels it, as it should.
            run(server, at, "gamerule doMobSpawning false");
            run(server, at, "kill @e[type=!player]");
            run(server, at, "fill {-9 0 -4} {9 6 14} air");
            run(server, at, "fill {-9 -1 -4} {9 -1 14} grass_block");
            for (String line : now.setup()) run(server, at, line);
            p.method_7336(class_1934.field_9215);
            p.method_31548().method_5448();
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 10f);
            var mon = PokemonProperties.Companion.parse(now.partner()).create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            partner = mon.sendOut(w, at.method_1031(now.partnerOffset()[0], now.partnerOffset()[1], now.partnerOffset()[2]), null, e -> kotlin.Unit.INSTANCE);
            System.out.println("SCENE start " + suite.name() + " " + now.name());
            sceneStart = server.method_3780();
            base = at;
        });
    }

    private static int run(MinecraftServer server, class_243 at, String line) {
        String full = SceneSpec.formatRelative(line, at.field_1352, at.field_1351, at.field_1350);
        if (!line.startsWith("execute if ")) {
            server.method_3734().method_44252(server.method_3739(), full);
            return 0;
        }
        try {
            return server.method_3734().method_9235().execute(full, server.method_3739().method_9217());
        } catch (CommandSyntaxException e) {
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
        class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println("SCENE_SHOT " + name));
    }
}
