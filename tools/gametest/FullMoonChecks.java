package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.check.FieldChecks;
import dev.companions.FullMoonGestures;
import dev.companions.FullMoonReaction;
import dev.companions.Turn;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class FullMoonChecks {
    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var pos = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(pos.method_10263() + 0.5, pos.method_10264(), pos.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity partner(class_4516 h, class_3222 p, int slot, String species, double dx) {
        var mon = PokemonProperties.Companion.parse(species + " level=20").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(slot, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(dx, 0, 3.5), null, e -> kotlin.Unit.INSTANCE);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 95)
    public void howlAndSpinUseOneTurnAndFinish(class_4516 h) {
        var p = trainer(h);
        var wolf = partner(h, p, 0, "growlithe", 1.1);
        var fairy = partner(h, p, 1, "clefairy", -1.1);
        h.method_35951(20, () -> {
            FieldChecks.settle(wolf);
            FieldChecks.settle(fairy);
            h.method_46226(FullMoonGestures.INSTANCE.perform(p, wolf, 0L, FullMoonReaction.HOWL), "wolf missed its howl");
            h.method_46226(FullMoonGestures.INSTANCE.perform(p, fairy, 0L, FullMoonReaction.SPIN), "Fairy missed its spin");
            h.method_46226(FullMoonGestures.INSTANCE.isSpinning(fairy), "Fairy did not start spinning");
            h.method_46226(!Turn.INSTANCE.free(wolf), "howl did not hold the partner's turn");
        });
        h.method_35951(84, () -> {
            h.method_46226(!FullMoonGestures.INSTANCE.isSpinning(fairy), "Fairy spin did not end");
            h.method_46226(Turn.INSTANCE.free(wolf) && Turn.INSTANCE.free(fairy), "gesture did not give the turn back");
            h.method_46226(!FullMoonGestures.INSTANCE.perform(p, wolf, 0L, FullMoonReaction.HOWL), "wolf reacted twice in one moon");
            wolf.getPokemon().recall();
            fairy.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 50)
    public void stayOrderWinsOverFullMoonGesture(class_4516 h) {
        var p = trainer(h);
        var wolf = partner(h, p, 0, "houndour", 0);
        h.method_35951(20, () -> {
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order was refused");
            h.method_46226(!FullMoonGestures.INSTANCE.perform(p, wolf, 0L, FullMoonReaction.HOWL),
                "gesture interrupted the order");
            wolf.getPokemon().recall();
            h.method_36036();
        });
    }
}
