package dev.companions.check;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.Turn;
import dev.companions.life.PartnerSunset;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

/** Verifies the real sunset trigger and that an explicit trainer order takes priority. */
public final class PartnerSunsetChecks {
    private record Scene(class_3222 trainer, PokemonEntity actor) {}

    private static Scene scene(class_4516 h) {
        // Above the barrier walls of the test area, so the western sky is open.
        FieldChecks.fill(h, 2, 12, 2, 7, 12, 7, class_2246.field_10340);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(5, 13, 4));
        trainer.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 1.0, 0f, 0f);
        var actor = FieldChecks.spawnPartner(h, trainer,
            new class_243(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 2.0),
            "eevee level=20", List.of("tackle"));
        return new Scene(trainer, actor);
    }

    private static int command(class_4516 h, String text) {
        try {
            var server = h.method_35943().method_8503();
            return server.method_3734().method_9235().execute(text, server.method_3739().method_9217());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(text, e);
        }
    }

    @class_6302(method_35933 = "sunset", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 215)
    public void sunsetTakesAndReleasesOnePartnerTurn(class_4516 h) {
        var scene = scene(h);
        h.method_35951(5, () -> command(h, "time set 12000"));
        boolean[] seen = {false};
        for (int tick = 6; tick < 145; tick++) h.method_35951(tick, () -> {
            if (seen[0]) return;
            if (!PartnerSunset.INSTANCE.watching(scene.actor())) {
                FieldChecks.settle(scene.actor()); // No other idle gesture takes the turn first.
                return;
            }
            seen[0] = true;
            h.method_46226(!Turn.INSTANCE.free(scene.actor()), "sunset did not take the partner's turn");
        });
        h.method_35951(145, () -> h.method_46226(seen[0],
            "clear-west partner did not watch the sunset" + FieldChecks.why(scene.trainer(), scene.actor())));
        h.method_35951(200, () -> {
            h.method_46226(!PartnerSunset.INSTANCE.watching(scene.actor()), "sunset glance did not end");
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "sunset", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 70)
    public void trainerOrderWinsAtSunset(class_4516 h) {
        var scene = scene(h);
        h.method_35951(5, () -> command(h, "time set 12000"));
        h.method_46226(FieldChecks.order(scene.trainer(), "stay") == 1, "stay order was rejected");
        h.method_35951(45, () -> {
            h.method_46226(!PartnerSunset.INSTANCE.watching(scene.actor()), "sunset interrupted the trainer's order");
            h.method_36036();
        });
    }
}
