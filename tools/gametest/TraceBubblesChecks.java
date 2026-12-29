package dev.companions.check;

import dev.companions.TraceBubbles;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

/** Server check for underwater eligibility and order priority. */
public final class TraceBubblesChecks {
    private static int command(class_4516 h, String command) {
        try {
            var server = h.method_35943().method_8503();
            return server.method_3734().method_9235().execute(command, server.method_3739().method_9217());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(command, e);
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void bubblesNeedWaterAndGiveWayToAnOrder(class_4516 h) {
        FieldChecks.floor(h, 10, 10);
        var trainer = h.method_51891();
        var spot = FieldChecks.at(h, 1.5, 2, 1.5);
        trainer.method_5808(spot.field_1352, spot.field_1351, spot.field_1350, 0f, 0f);
        var actor = FieldChecks.spawnPartner(h, trainer, FieldChecks.at(h, 4.5, 2, 4.5),
            "squirtle level=20", List.of("tackle"));
        FieldChecks.fill(h, 0, 2, 0, 7, 7, 7, FieldChecks.block("water"));
        h.method_35951(68, () -> {
            h.method_46226(TraceBubbles.INSTANCE.eligible(actor, trainer), "underwater partner should breathe bubbles" + FieldChecks.why(trainer, actor));
            h.method_46226(FieldChecks.order(trainer, "stay") == 1, "stay order was rejected");
            h.method_46226(!dev.companions.Turn.INSTANCE.free(actor), "stay order did not take priority");
            h.method_46226(TraceBubbles.INSTANCE.eligible(actor, trainer), "ambient bubbles should not reserve the partner's turn");
            h.method_36036();
        });
    }
}
