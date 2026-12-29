package dev.companions.check;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.Turn;
import dev.companions.life.BellManners;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

public final class BellMannersChecks {
    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 10, 10);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(3, 2, 2));
        trainer.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        return trainer;
    }

    private static PokemonEntity partner(class_4516 h, class_3222 trainer) {
        return FieldChecks.spawnPartner(h, trainer,
            new class_243(trainer.method_23317(), trainer.method_23318(), trainer.method_23321() + 2.5),
            "eevee level=20", List.of("tackle"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void nearbyPartnerTurnsAndReturnsToItsTurn(class_4516 h) {
        var trainer = trainer(h);
        var actor = partner(h, trainer);
        h.method_35951(25, () -> {
            FieldChecks.settle(actor);
            BellManners.INSTANCE.react(h.method_35943(), actor.method_33571().method_1031(0, 0, 3));
            h.method_46226(BellManners.INSTANCE.coolingDown(actor), "nearby partner did not react to the bell");
            h.method_46226(!Turn.INSTANCE.free(actor), "reaction did not take the partner's turn");
        });
        boolean[] ended = {false};
        for (int tick = 26; tick < 65; tick++) h.method_35951(tick, () -> ended[0] |= Turn.INSTANCE.free(actor));
        h.method_35951(65, () -> {
            h.method_46226(ended[0], "short bell reaction did not end");
            actor.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void trainerOrderWinsOverBell(class_4516 h) {
        var trainer = trainer(h);
        var actor = partner(h, trainer);
        h.method_35951(25, () -> {
            h.method_46226(FieldChecks.order(trainer, "fica") == 1, "stay order was rejected");
            BellManners.INSTANCE.react(h.method_35943(), actor.method_33571().method_1031(0, 0, 3));
            h.method_46226(!BellManners.INSTANCE.coolingDown(actor), "bell interrupted the trainer's order");
            h.method_46226(!Turn.INSTANCE.free(actor), "trainer order lost its turn");
            h.method_36036();
        });
    }
}
