package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.LifeJumpers;
import dev.companions.Turn;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

public final class LifeJumpersGameTest {
    private record Scene(class_3222 trainer, PokemonEntity actor, int x, int y, int z) {}

    private static Scene scene(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(4, 2, 2));
        trainer.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        var actor = FieldChecks.spawnPartner(h, trainer,
            new class_243(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 2.5),
            "pikachu level=20", List.of("tackle"));
        int x = (int) Math.floor(actor.method_23317()) + 2;
        int y = (int) Math.floor(actor.method_23318());
        int z = (int) Math.floor(actor.method_23321());
        command(h, "summon minecraft:frog " + x + ".5 " + y + " " + z + ".5" +
            " {Motion:[0.0d,0.5d,0.0d]}");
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

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 90)
    public void nearbyFrogStartsTheSharedBounceAndTurnEnds(class_4516 h) {
        var s = scene(h);
        h.method_35951(35, () -> {
            h.method_46226(LifeJumpers.INSTANCE.coolingDown(s.actor()), "nearby frog did not trigger the bounce cooldown");
            h.method_46226(!Turn.INSTANCE.free(s.actor()), "bounce did not take the partner's turn");
        });
        h.method_35951(55, () -> {
            h.method_46226(Turn.INSTANCE.free(s.actor()), "bounce turn did not end");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 60)
    public void trainerOrderWinsOverTheNearbyFrog(class_4516 h) {
        var s = scene(h);
        h.method_46226(FieldChecks.order(s.trainer(), "stay") == 1, "stay order was rejected");
        h.method_35951(35, () -> {
            h.method_46226(!LifeJumpers.INSTANCE.coolingDown(s.actor()), "nearby frog interrupted the trainer's order");
            h.method_36036();
        });
    }
}
