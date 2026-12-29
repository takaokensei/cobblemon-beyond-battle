package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import java.util.UUID;

/** Run as the sole disposable probe entrypoint. The default scene has no orders. Partner AI and poses are untouched. */
public final class WakeProbe implements ClientModInitializer {
    private final boolean moodScene = Boolean.getBoolean("companions.moodScene");
    private boolean entered;
    private int seen, clientTime, ticks, age;
    private volatile UUID trainer;
    private volatile int actorId;
    private PokemonEntity actor;
    private class_243 at;

    @Override public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) {
            throw new IllegalStateException("Use disposable test world only");
        }
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mc.method_1530()) return;
            if (!entered && mc.method_18506() == null && mc.field_1755 != null && ++seen >= 8) {
                entered = true;
                System.out.println("PROBE launching fresh real-flow demo world");
                mc.method_41735().method_41895(
                    "Demo_World",
                    MinecraftServer.field_17704,
                    class_5285.field_40367,
                    class_5317::method_41598,
                    mc.field_1755
                );
            }
            if (mc.field_1724 == null || mc.field_1687 == null) return;
            trainer = mc.field_1724.method_5667();
            if (mc.field_1755 != null && mc.field_1755.getClass().getName().equals("net.minecraft.class_417")) {
                mc.method_1507(null);
            }
            clientTime++;

            if (clientTime > 800) throw new AssertionError("Partner did not appear");
            if (actorId == 0 || !(mc.field_1687.method_8469(actorId) instanceof PokemonEntity)) return;
            age++;
            if (moodScene && age == 1) {
                mc.field_1690.field_1842 = true;
                mc.method_1483().method_4878((sound, event, distance) -> {
                    String id = sound.method_4775().toString();
                    if (id.endsWith(".cry") || id.endsWith("wolf.growl") || id.endsWith("ravager.step"))
                        System.out.println("MOOD sound " + id + " pitch=" + sound.method_4782()
                            + " file=" + sound.method_4776().method_4766());
                });
            }
            if (moodScene && age == 36) mc.method_1562().method_45730("companions order fica");
            if (moodScene && age == 250) mc.method_1562().method_45730("companions order vem");
            if (age % 2 == 0 && age <= 300) {
                String name = String.format(java.util.Locale.ROOT, "wake_%03d.png", age);
                class_318.method_22690(mc.field_1697, name, mc.method_1522(), message -> {});
            }
            if (age == 324) mc.method_1592();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (trainer == null || !server.method_3799()) return;
            var p = server.method_3760().method_14602(trainer);
            if (p == null || ++ticks < 30) return;
            int t = ticks - 30;
            if (t > 0) {
                if (moodScene) {
                    if (t == 55 || t == 164) {
                        p.method_18800(0, 0, 0);
                        var pos = actor.method_19538();
                        p.field_13987.method_14363(pos.field_1352, pos.field_1351, pos.field_1350 - 8, 0f, 5f);
                    }
                    if (t == 85) actor.getPokemon().setCurrentHealth(actor.getPokemon().getMaxHealth() - 4);
                    if (t == 160) {
                        var foe = class_1299.field_6071.method_5883(p.method_51469());
                        foe.method_5977(true);
                        foe.method_5808(actor.method_23317() + 4, actor.method_23318(), actor.method_23321() - 4, 0f, 0f);
                        p.method_51469().method_8649(foe);
                        if (!p.method_5643(p.method_51469().method_48963().method_48812(foe), 1f))
                            throw new AssertionError("Trainer was not hit");
                    }
                    if (t % 10 == 0) System.out.println("MOOD t=" + t + " distance=" + actor.method_5739(p));
                    return;
                }
                if (t == 68) run(server, at, "summon husk {1.8 0 3.7} {NoAI:1b,Silent:1b,Tags:[\"wake_test\"],Rotation:[70f,0f]}");
                if (t == 123) run(server, at, "tp @e[tag=wake_test] {0 0 20}");
                if (t == 143) actor.getPokemon().setCurrentHealth(actor.getPokemon().getMaxHealth()/4);
                if (t == 196) {
                    int hp = actor.getPokemon().getCurrentHealth();
                    var result = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
                        .interact(p, p.method_51469(), class_1268.field_5808, actor, null);
                    System.out.println("WAKE pet " + result + " hp=" + hp + " after=" + actor.getPokemon().getCurrentHealth());
                }
                if (t == 260) actor.getPokemon().setCurrentHealth(actor.getPokemon().getMaxHealth());
                return;
            }
            var w = p.method_51469();
            at = new class_243(Math.floor(p.method_23317()) + 0.5, Math.floor(p.method_23318()), Math.floor(p.method_23321()) + 0.5);
            run(server, at, "gamerule doDaylightCycle false");
            run(server, at, "time set 2000");
            run(server, at, "weather clear");
            run(server, at, "gamerule doTileDrops false");
            run(server, at, "fill {-8 0 -2} {8 6 11} air");
            run(server, at, "fill {-8 -1 -2} {8 -1 11} grass_block");
            run(server, at, "difficulty normal");
            run(server, at, "gamerule doMobSpawning false");
            run(server, at, "fill {-8 0 7} {8 3 7} oak_leaves[persistent=true]");
            p.field_13987.method_14363(at.field_1352, at.field_1351, at.field_1350, 0f, 18f);
            if (moodScene) {
                run(server, at, "gamerule companionsFightMonsters false");
                run(server, at, "fill {-8 0 -10} {8 6 -3} air");
                run(server, at, "fill {-8 -1 -10} {8 -1 -3} grass_block");
                p.method_7336(class_1934.field_9215);
            }
            String species = moodScene ? System.getenv().getOrDefault("MOOD_SPECIES", "arcanine") : "pikachu";
            var mon = PokemonProperties.Companion.parse(species + " level=30 nature=relaxed").create();
            mon.setFriendship(70, false);
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
            actor = mon.sendOut(w, at.method_1031(-0.4, 0, 2.6), null, e -> kotlin.Unit.INSTANCE);
            if (actor == null) throw new AssertionError("No partner");
            actorId = actor.method_5628();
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

}
