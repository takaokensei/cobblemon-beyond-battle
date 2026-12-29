package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.PartnerMind;
import dev.companions.Pastime;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class PartnerFlowersGameTest {
    private static PokemonEntity grassPartner(class_4516 h, class_3222 trainer) {
        var mon = PokemonProperties.Companion.parse("bulbasaur level=30 nature=naive").create();
        mon.setFriendship(70, false);
        Cobblemon.INSTANCE.getStorage().getParty(trainer).set(0, mon);
        var actor = mon.sendOut(h.method_35943(), trainer.method_19538().method_1031(0, 0, 3.4), null,
            e -> kotlin.Unit.INSTANCE);
        h.method_46226(actor != null, "Grass partner did not spawn");
        var bee = h.method_36007(class_1299.field_20346, 5, 2, 5);
        bee.method_5977(true);
        return actor;
    }

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var pos = h.method_36052(new class_2338(4, 2, 1));
        trainer.method_5808(pos.method_10263() + 0.5, pos.method_10264(), pos.method_10260() + 0.5, 0f, 0f);
        return trainer;
    }

    @class_6302(method_35933 = "bee_watch_ends", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void beeWatchStartsAndEnds(class_4516 h) {
        var trainer = trainer(h);
        var actor = grassPartner(h, trainer);
        h.method_35951(68, () -> h.method_46226(PartnerMind.INSTANCE.activity(actor) == Pastime.BEE,
            "Grass partner did not follow the nearby bee"));
        h.method_35951(99, () -> {
            h.method_46226(PartnerMind.INSTANCE.activity(actor) == null, "bee watching did not end");
            actor.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "bee_watch_yields", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 90)
    public void trainerOrderEndsBeeWatch(class_4516 h) {
        var trainer = trainer(h);
        var actor = grassPartner(h, trainer);
        h.method_35951(68, () -> {
            h.method_46226(PartnerMind.INSTANCE.activity(actor) == Pastime.BEE, "bee watching did not start");
            h.method_46226(!dev.companions.Turn.INSTANCE.free(actor), "bee watching did not take the voluntary turn");
            h.method_46226(FieldChecks.order(trainer, "fica") == 1, "stay order was rejected");
            h.method_46226(PartnerMind.INSTANCE.activity(actor) == null, "bee watching overrode the order");
            actor.getPokemon().recall();
            h.method_36036();
        });
    }
}
