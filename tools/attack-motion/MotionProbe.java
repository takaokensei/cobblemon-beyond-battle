package dev.companions.check;

import com.cobblemon.mod.common.client.gui.PokemonGuiUtilsKt;
import com.cobblemon.mod.common.client.gui.ProfileTransformType;
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository;
import com.cobblemon.mod.common.entity.PoseType;
import dev.companions.AttackMotion;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_318;
import net.minecraft.class_332;
import org.joml.Quaternionf;

import java.util.Set;

/** Six real client models at the same animation age. Never spawn or edit an entity. */
public final class MotionProbe implements ClientModInitializer {
    private static final String[] MODELS = {"scraggy", "shinx", "mothim", "solosis", "huntail", "pikachu"};
    private static final String[] SHOTS = {"before", "windup", "ranged", "contact"};
    private int tick, shot;

    @Override public void onInitializeClient() {
        if (!Boolean.getBoolean("fieldlab.disposableDemo")) throw new IllegalStateException("Demo only");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.field_1724 == null || mc.field_1687 == null) return;
            tick++;
        });
        HudRenderCallback.EVENT.register((gui, delta) -> {
            // Software rendering can batch many ticks. Capture the rendered frame directly, outside wheel inputs.
            if (tick < 18 || (tick >= 76 && tick < 150) || tick >= 180 || shot >= SHOTS.length) return;
            var mc = class_310.method_1551();
            draw(gui, mc);
            gui.method_51452();
            String name = "motion_" + SHOTS[shot++] + ".png";
            class_318.method_22690(mc.field_1697, name, mc.method_1522(), msg -> System.out.println(msg.getString()));
        });
    }

    private void draw(class_332 gui, class_310 mc) {
        int width = gui.method_51421(), height = gui.method_51443();
        int w = width / 3, h = (height - 18) / 2;
        // Draw in front of the hotbar. The profile transform adds a vertical offset in model units.
        var pose = gui.method_51448();
        pose.method_22903();
        pose.method_46416(0, 0, 500);
        float scale = Math.min(w, h) * .46f;
        gui.method_25294(0, 0, width, height, 0xff101923);
        gui.method_25300(mc.field_1772, "Field moves  /  " + SHOTS[shot], width / 2, 5, 0xffffff);
        for (int i = 0; i < MODELS.length; i++) {
            int x = (i % 3) * w, y = 18 + (i / 3) * h;
            gui.method_25294(x + 2, y, x + w - 2, y + h - 3, 0xff243448);
            gui.method_25300(mc.field_1772, MODELS[i], x + w / 2, y + h - 14, 0xffb9e9ff);
            gui.method_51452();
            var id = class_2960.method_60655("cobblemon", MODELS[i]);
            var state = new FloatingState();
            state.setCurrentModel(VaryingModelRepository.INSTANCE.getPoser(id, state));
            state.setPoseToFirstSuitable(PoseType.PROFILE);
            queue(state, MODELS[i]);
            pose.method_22903();
            pose.method_46416(x + w / 2f, y + h * .43f - 1.3f * scale, 0);
            PokemonGuiUtilsKt.drawProfilePokemon(id, pose,
                new Quaternionf().rotationY(-.92f), PoseType.PROFILE, state, 0, scale,
                ProfileTransformType.PROFILE, false, false, 1, 1, 1, 1, 0, 0, 15);
            pose.method_22909();
        }
        pose.method_22909();
    }

    private void queue(FloatingState state, String species) {
        boolean contact = shot == 3;
        var old = Set.of(contact ? "physical" : "special");
        var names = shot == 0 ? old : AttackMotion.INSTANCE.candidates(old, species, contact);
        var selected = names.stream().filter(name ->
            state.getCurrentModel().getAnimation(state, name, state.getRuntime()) != null).findFirst().orElse("idle");
        System.out.println("MOTION " + SHOTS[shot] + " " + species + " " + selected);
        String expected = species.equals("pikachu") ? (contact ? "physical" : "special")
            : shot == 0 ? "idle" : contact ? "_contact" : "_ranged";
        if (!selected.endsWith(expected)) throw new AssertionError(species + " selected " + selected);
        state.addFirstAnimation(names);
        state.updateAge(shot == 1 ? 4 : 6);
    }
}
