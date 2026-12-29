package dev.companions.check;

import dev.companions.life.HeatCue;
import dev.companions.life.HeatRest;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

public class HeatRestGameTest {
    @class_6302(method_35933 = "heat_rest_1", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 180)
    public void hotRestStartsEndsAndYieldsToOrder(class_4516 h) {
        FieldChecks.floor(h, 12, 12);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(3, 2, 1));
        p.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        var actor = FieldChecks.spawnPartner(h, p, FieldChecks.at(h, 3, 2, 3),
            "growlithe level=30", List.of("flamethrower"));
        h.method_35951(30, () -> {
            actor.method_5942().method_6340();
            actor.method_18800(0.0, actor.method_18798().field_1351, 0.0);
            actor.method_18868().method_18875(class_4140.field_18445);
            FieldChecks.settle(actor);
            long now = 1000;
            h.method_46226(HeatRest.INSTANCE.activate(p, actor, now) == HeatCue.STRETCH,
                "Fire partner did not start its stretch rest: ready=" + dev.companions.PartnerOrder.Companion.ready(p, actor)
                    + " ordered=" + dev.companions.Turn.INSTANCE.getOrdered().invoke(actor)
                    + " mood=" + dev.companions.PartnerMind.INSTANCE.mood(actor)
                    + " activity=" + dev.companions.PartnerMind.INSTANCE.activity(actor)
                    + " turnFree=" + dev.companions.Turn.INSTANCE.free(actor)
                    + " resting=" + HeatRest.INSTANCE.isResting(actor));
            h.method_46226(HeatRest.INSTANCE.isResting(actor), "stretch rest was not held briefly");
            HeatRest.INSTANCE.tickResting(now + 100, true);
            h.method_46226(!HeatRest.INSTANCE.isResting(actor), "stretch rest did not end");

            h.method_46226(HeatRest.INSTANCE.activate(p, actor, now + 200) == HeatCue.STRETCH,
                "Fire partner did not start the second rest");
            h.method_46226(FieldChecks.order(p, "vem") == 1, "come order was rejected");
            HeatRest.INSTANCE.tickResting(now + 203, true);
            h.method_46226(!HeatRest.INSTANCE.isResting(actor), "heat rest held up a trainer order");
            HeatRest.INSTANCE.tickResting(now + 400, true);
            h.method_36036();
        });
    }
}
