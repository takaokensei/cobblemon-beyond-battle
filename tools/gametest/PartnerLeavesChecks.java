package dev.companions.check;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.life.PartnerLeaves;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

public final class PartnerLeavesChecks {
    private record Scene(class_4516 h, class_3222 trainer, PokemonEntity actor) {}

    private static Scene scene(class_4516 h) {
        FieldChecks.floor(h, 12, 10);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(3, 2, 1));
        trainer.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        var actor = FieldChecks.spawnPartner(h, trainer, FieldChecks.at(h, 3.0, 2, 3.7),
            "eevee level=20", List.of("tackle"));
        FieldChecks.fill(h, 2, 2, 4, 7, 2, 4, FieldChecks.block("oak_leaves"));
        return new Scene(h, trainer, actor);
    }

    private static int command(class_4516 h, String command) {
        try {
            var server = h.method_35943().method_8503();
            return server.method_3734().method_9235().execute(command, server.method_3739().method_9217());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(command, e);
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 130)
    public void walkingThroughLeavesDropsFlecksOneByOne(class_4516 h) {
        var s = scene(h);
        h.method_35951(59, () -> {
            FieldChecks.settle(s.actor());
            var leaves = FieldChecks.at(h, 3.0, 2, 3.7); // It may have wandered off.
            s.actor().method_5859(leaves.field_1352, leaves.field_1351, leaves.field_1350);
        });
        for (int tick = 60; tick <= 90; tick++) {
            double push = tick / 5 % 2 == 0 ? 0.10 : -0.10;
            h.method_35951(tick, () -> s.actor().method_18799(new class_243(push, 0, 0)));
        }
        h.method_35951(115, () -> {
            h.method_46226(PartnerLeaves.INSTANCE.coolingDown(s.actor()), "leaf contact did not start a fleck response" + FieldChecks.why(s.trainer(), s.actor()));
            h.method_46226(!PartnerLeaves.INSTANCE.hasPendingDrops(s.actor()), "leaf flecks did not fall one by one and finish");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 60)
    public void leavesDoNotInterruptAnOrder(class_4516 h) {
        var s = scene(h);
        h.method_46226(FieldChecks.order(s.trainer(), "stay") == 1, "stay order was rejected");
        for (int tick = 1; tick <= 20; tick += 3) {
            h.method_35951(tick, () -> s.actor().method_18799(new class_243(0.10, 0, 0)));
        }
        h.method_35951(30, () -> {
            h.method_46226(!PartnerLeaves.INSTANCE.coolingDown(s.actor()), "leaf reaction started during an order");
            h.method_36036();
        });
    }
}
