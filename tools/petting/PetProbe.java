package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.UUID;

/** Run as the sole disposable probe entrypoint. Uses the ordinary client interaction packet. */
public final class PetProbe implements ClientModInitializer {
    private boolean entered;
    private int seen, clientTime, ticks, age;
    private volatile UUID trainer;
    private volatile int actorId;
    private final Set<Object> reactions = Collections.newSetFromMap(new IdentityHashMap<>());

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

            if (clientTime > 500) throw new AssertionError("Partner did not appear");
            if (actorId == 0 || !(mc.field_1687.method_8469(actorId) instanceof PokemonEntity partner)) return;
            age++;
            // Terrain clearing can drop seeds into slot 1. Use the empty last slot.
            if (age == 35) mc.field_1724.method_31548().field_7545 = 8;
            if (age == 60 || age == 67) {
                if (!mc.field_1724.method_6047().method_7960()) throw new AssertionError("Expected empty hand");
                if (!(mc.field_1765 instanceof class_3966 hit) || hit.method_17782() != partner)
                    throw new AssertionError("Camera missed the partner");
                class_304.method_1420(mc.field_1690.field_1904.method_1429()); // Default use key
                System.out.println("PET click " + age);
            }
            if (age >= 58 && age <= 90 && partner.getDelegate() instanceof PosableState pose) {
                if (pose.getPrimaryAnimation() != null) clip(pose.getPrimaryAnimation().getAnimation());
                pose.getActiveAnimations().forEach(this::clip);
            }
            if (age == 55 || age == 63 || age == 66 || age == 72 || age == 78 || age == 87) {
                class_318.method_22690(mc.field_1697, "pet_" + age + ".png", mc.method_1522(),
                    message -> System.out.println(message.getString()));
            }
            if (age == 115) {
                int expected = Boolean.getBoolean("pet.baseline") ? 0 : 1;
                if (reactions.size() != expected) throw new AssertionError("Unexpected clip count " + reactions.size());
                System.out.println("PET complete reactions=" + reactions.size());
                mc.method_1592();
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (trainer == null || !server.method_3799()) return;
            var p = server.method_3760().method_14602(trainer);
            if (p == null) return;
            var w = p.method_51469();
            ticks++;
            if (ticks == 30) {
                p.method_7336(class_1934.field_9215); // Survival
                double x = Math.floor(p.method_23317()) + 0.5;
                double y = Math.floor(p.method_23318());
                double z = Math.floor(p.method_23321()) + 0.5;
                for (int dx = -8; dx <= 5; dx++) {
                    for (int dz = -2; dz <= 10; dz++) {
                        for (int dy = -1; dy <= 5; dy++) {
                            var bp = new class_2338((int) Math.floor(x) + dx, (int) y + dy, (int) Math.floor(z) + dz);
                            boolean floor = dy == -1;
                            boolean wall = dz == 6 && dx >= -1 && dx <= 1 && dy >= 0 && dy <= 3;
                            w.method_8501(bp, (floor || wall ? class_2246.field_10340 : class_2246.field_10124).method_9564());
                        }
                    }
                }
                var props = PokemonProperties.Companion.parse("eevee level=25");
                var mon = props.create();
                Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
                // Face the trainer, with ordinary AI enabled.
                var entity = mon.sendOut(w, new class_243(x, y, z + 2.1), null, e -> kotlin.Unit.INSTANCE);
                if (entity != null) {
                    entity.method_36456(180f);
                    entity.method_5847(180f);
                    entity.method_5636(180f);
                    actorId = entity.method_5628();
                }
                // Move the trainer on the server. A client-side move is undone by the next position sync.
                p.field_13987.method_14363(x, y, z, 0f, 29f);

                System.out.println("PROBE stage ready (Survival, NoAI=false, initialYaw=180) actorId=" + actorId);
            }
        });
    }

    private void clip(Object animation) {
        if (animation instanceof BedrockActiveAnimation active) {
            String name = active.getAnimation().getName();
            if ((name.endsWith(".cry") || name.endsWith(".happy")) && reactions.add(active))
                System.out.println("PET clip " + name);
        }
    }
}
