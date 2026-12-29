package dev.companions.check;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.*;

/** Companion to the stock disposable demo. Only presses crouch and observes the rendered partner. */
public final class ReactionProbe implements ClientModInitializer {
    private int age;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Disposable demo only");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var p = mc.field_1724;
            if (p == null || mc.field_1687 == null || p.method_31548().method_18861(class_1802.field_8477) != 1) return;
            age++;
            mc.field_1690.field_1832.method_23481(age >= 164 && age < 200);
            if (age < 160 || age > 205) return;
            for (var e : mc.field_1687.method_18112()) {
                if (!(e instanceof PokemonEntity actor) || actor.method_5739(p) > 6 ||
                    !(actor.getDelegate() instanceof PosableState pose)) continue;
                if (age == 182) System.out.println("REACTION distance=" + actor.method_5739(p)
                        + " crouching=" + p.method_5715());
                for (var clip : pose.getActiveAnimations()) {
                    if (clip instanceof BedrockActiveAnimation bedrock)
                        System.out.println("REACTION age=" + age + " clip=" + bedrock.getAnimation().getName());
                }
            }
            if (age == 182 || age == 189) {
                String name = "reaction_" + age + ".png";
                class_318.method_22690(mc.field_1697, name, mc.method_1522(),
                    msg -> System.out.println("REACTION screenshot " + msg.getString()));
            }
        });
    }
}
