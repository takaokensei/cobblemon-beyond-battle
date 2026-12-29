package dev.companions.check;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.life.FishingWatch;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public final class FishingWatchGameTest {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 200)
    public void watchesTheBobberAndYieldsToAnOrder(class_4516 h) {
        FieldChecks.floor(h, 12, 12);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(3, 2, 1));
        trainer.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        PokemonEntity actor = FieldChecks.spawnPartner(h, trainer,
            new class_243(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 3.5),
            "pikachu level=30", java.util.List.of("thundershock"));
        trainer.method_6122(class_1268.field_5808, new class_1799(class_1802.field_8378));
        var hook = new class_1536(trainer, h.method_35943(), 0, 0);
        hook.method_5814(spot.method_10263() + 0.5, spot.method_10264() + 1.0, spot.method_10260() + 6.0);
        h.method_46226(h.method_35943().method_8649(hook), "fishing bobber did not spawn");

        boolean[] tugged = {false};
        for (int tick = 1; tick <= 130; tick++) h.method_35951(tick, () -> {
            if (!tugged[0] && FishingWatch.INSTANCE.isWatching(actor)) {
                tugged[0] = true;
                hook.method_18799(new class_243(0, -0.22, 0));
            }
        });
        h.method_35951(135, () -> {
            h.method_46226(tugged[0], "partner never started watching the bobber" + FieldChecks.why(trainer, actor) + hook.method_31481());
            h.method_46226(FishingWatch.INSTANCE.reactions(actor) == 1, "partner did not react to the bite");
            h.method_46226(FieldChecks.order(trainer, "vem") == 1, "come order was rejected");
        });
        h.method_35951(142, () -> {
            h.method_46226(!FishingWatch.INSTANCE.isWatching(actor), "fishing watch kept control after an order");
            actor.getPokemon().recall();
            h.method_36036();
        });
    }
}
