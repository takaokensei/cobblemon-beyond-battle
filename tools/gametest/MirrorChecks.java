package dev.companions.check;

import dev.companions.Mirror;
import dev.companions.MirrorPhase;
import dev.companions.PartnerMind;
import dev.companions.PartnerOrder;
import dev.companions.Turn;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

/** Verifies a partner walks to a nearby water edge, leans over to stay, and yields to an order. */
public final class MirrorChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 260)
    public void partnerWalksToWaterEdgeStaysAndYieldsToOrder(class_4516 h) {
        FieldChecks.floor(h, 12, 12);
        // Carve a 2x2 calm water pool recessed into the floor with stone underneath.
        for (int x = 6; x <= 7; x++) {
            for (int z = 6; z <= 7; z++) {
                h.method_35946(x, 0, z, class_2246.field_10340);
                h.method_35946(x, 1, z, class_2246.field_10382);
            }
        }

        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var origin = h.method_36052(new class_2338(3, 2, 2));
        trainer.method_5808(origin.method_10263() + 0.5, origin.method_10264(), origin.method_10260() + 0.5, 0f, 0f);

        // Spawn partner 4 blocks from the water (outside the old 3.5-block radius).
        var spawnPos = h.method_36052(new class_2338(2, 2, 6));
        var actor = FieldChecks.spawnPartner(
            h, trainer,
            new class_243(spawnPos.method_10263() + 0.5, spawnPos.method_10264(), spawnPos.method_10260() + 0.5),
            "eevee level=20", List.of("tackle")
        );

        // After Cobblemon's post-spawn hold, clear any unrelated ambient turn and start the water-edge visit.
        h.method_35951(35, () -> {
            if (!Mirror.INSTANCE.isActive(actor)) {
                Turn.INSTANCE.forget(actor);
                PartnerMind.INSTANCE.yieldToOrder(actor);
            }
            boolean started = Mirror.INSTANCE.isActive(actor) || Mirror.INSTANCE.notice(trainer, actor);
            h.method_46226(started && Mirror.INSTANCE.isActive(actor),
                "Partner did not notice water: ready=" + PartnerOrder.Companion.ready(trainer, actor)
                    + " turnFree=" + Turn.INSTANCE.free(actor)
                    + " beam=" + actor.getBeamMode()
                    + " dist2=" + actor.method_5858(trainer)
                    + " pos=" + actor.method_24515());
        });

        // By tick 130, partner should have reached the bank and be leaning over the water.
        h.method_35951(130, () -> {
            h.method_46226(Mirror.INSTANCE.isActive(actor),
                "Mirror visit ended before the partner could stay at the water edge");
            h.method_46226(Mirror.INSTANCE.phase(actor) == MirrorPhase.GAZING,
                "Partner did not transition to gazing at the water edge, phase=" + Mirror.INSTANCE.phase(actor));
        });

        // Past the old 42-tick glance duration, partner should still be staying at the edge.
        // The visit may start by itself before tick 35, so count from the arrival.
        int[] gazed = {0};
        for (int tick = 36; tick < 150; tick++) h.method_35951(tick, () -> {
            if (Mirror.INSTANCE.phase(actor) == MirrorPhase.GAZING) gazed[0]++;
        });
        h.method_35951(150, () -> {
            h.method_46226(Mirror.INSTANCE.isActive(actor) && gazed[0] > 42,
                "Partner left the water edge too quickly");
            h.method_46226(FieldChecks.order(trainer, "come") == 1,
                "Trainer come order was rejected while gazing at water");
        });

        // A trainer order must cancel the mirror stay immediately.
        h.method_35951(155, () -> {
            h.method_46226(!Mirror.INSTANCE.isActive(actor),
                "Mirror stay did not yield to the trainer's order");
            actor.getPokemon().recall();
            h.method_36036();
        });
    }
}
