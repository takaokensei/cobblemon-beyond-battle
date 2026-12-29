package dev.companions.check;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.LifeStatic;
import dev.companions.Turn;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

public final class LifeStaticChecks {
    private record Scene(class_3222 trainer, PokemonEntity actor, int x, int y, int z) {}

    private static Scene scene(class_4516 h) {
        FieldChecks.floor(h, 10, 10);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215); // Survival
        var spot = h.method_36052(new class_2338(4, 2, 2));
        trainer.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        var actor = FieldChecks.spawnPartner(h, trainer,
            new class_243(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 2.5),
            "pikachu level=20", List.of("tackle"));
        int x = (int) Math.floor(actor.method_23317()) + 1;
        int y = (int) Math.floor(actor.method_23318());
        int z = (int) Math.floor(actor.method_23321());
        command(h, "setblock " + x + " " + y + " " + z + " iron_block");
        return new Scene(trainer, actor, x, y, z);
    }

    private static int command(class_4516 h, String command) {
        try {
            var server = h.method_35943().method_8503();
            return server.method_3734().method_9235().execute(command, server.method_3739().method_9217());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(command, e);
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void sparksOnceBesideIronAndLeavesTheBlockAlone(class_4516 h) {
        var s = scene(h);
        h.method_35951(60, () -> {
            h.method_46226(LifeStatic.INSTANCE.coolingDown(s.actor()), "ready Electric partner did not spark");
            h.method_46226(command(h, "execute if block " + s.x() + " " + s.y() + " " + s.z() + " minecraft:iron_block") == 1,
                "static changed its conductor block");
        });
        boolean[] ended = {false};
        for (int tick = 61; tick < 85; tick++) h.method_35951(tick, () -> ended[0] |= Turn.INSTANCE.free(s.actor()));
        h.method_35951(85, () -> {
            h.method_46226(ended[0], "short spark turn did not end");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 90)
    public void trainerOrderWinsOverStatic(class_4516 h) {
        var s = scene(h);
        h.method_46226(FieldChecks.order(s.trainer(), "stay") == 1, "stay order was rejected");
        h.method_35951(55, () -> {
            h.method_46226(!LifeStatic.INSTANCE.coolingDown(s.actor()), "static interrupted a trainer order");
            h.method_36036();
        });
    }
}
