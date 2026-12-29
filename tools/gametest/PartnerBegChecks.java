package dev.companions.check;

import dev.companions.Turn;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

public final class PartnerBegChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void noticesHeldFoodAndGivesUp(class_4516 h) {
        FieldChecks.floor(h, 10, 10);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        trainer.method_31548().method_5447(0, new class_1799(class_1802.field_8046)); // raw beef
        var spot = h.method_36052(new class_2338(3, 2, 1));
        trainer.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        var actor = FieldChecks.spawnPartner(h, trainer, FieldChecks.at(h, 3.5, 2, 4.5),
            "pikachu level=20", List.of("tackle"));

        h.method_35951(30, () -> {
            h.method_46226(!Turn.INSTANCE.free(actor), "food gesture did not take the partner's turn");
        });
        h.method_35951(75, () -> {
            h.method_46226(Turn.INSTANCE.free(actor), "food gesture did not give up its turn");
            h.method_36036();
        });
    }
}
