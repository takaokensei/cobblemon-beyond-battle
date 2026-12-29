package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.LifeThunder;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class LifeThunderChecks {
    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 11, 11);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var pos = h.method_36052(new class_2338(2, 2, 1));
        p.method_5808(pos.method_10263() + 0.5, pos.method_10264(), pos.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity partner(class_4516 h, class_3222 p, int slot, String species, double x, double z) {
        var mon = PokemonProperties.Companion.parse(species + " level=20").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(slot, mon);
        return mon.sendOut(h.method_35943(), new class_243(x, p.method_23318(), z), null, e -> kotlin.Unit.INSTANCE);
    }

    private static void strike(class_4516 h, PokemonEntity at) {
        var bolt = new class_1538(class_1299.field_6112, h.method_35943());
        bolt.method_5814(at.method_23317(), at.method_23318(), at.method_23321());
        bolt.method_29498(true);
        h.method_35943().method_8649(bolt);
    }

    @class_6302(method_35933 = "thunder_1", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 140)
    public void closeStrikeReactsThenCoolsDown(class_4516 h) {
        var p = trainer(h);
        double x = p.method_23317(), z = p.method_23321();
        var small = partner(h, p, 0, "eevee", x - 1.2, z + 5);
        var electric = partner(h, p, 1, "pikachu", x + 1.2, z + 5);
        h.method_35951(25, () -> {
            for (var actor : new PokemonEntity[]{small, electric}) {
                actor.method_5942().method_6340();
                actor.method_18800(0.0, actor.method_18798().field_1351, 0.0);
                actor.method_18868().method_18875(class_4140.field_18445);
                dev.companions.Turn.INSTANCE.forget(actor);
            }
            strike(h, small);
            h.method_46226(LifeThunder.INSTANCE.coolingDown(small), "small partner did not react to a strike");
            h.method_46226(LifeThunder.INSTANCE.coolingDown(electric), "Electric partner did not react to a strike");
        });
        h.method_35951(125, () -> {
            h.method_46226(!LifeThunder.INSTANCE.coolingDown(small), "small partner cooldown did not end");
            h.method_46226(!LifeThunder.INSTANCE.coolingDown(electric), "Electric partner cooldown did not end");
            small.getPokemon().recall();
            electric.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "thunder_2", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void stayOrderWinsOverStrike(class_4516 h) {
        var p = trainer(h);
        var small = partner(h, p, 0, "eevee", p.method_23317(), p.method_23321() + 5);
        h.method_35951(25, () -> {
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order was rejected");
            strike(h, small);
            h.method_46226(!LifeThunder.INSTANCE.coolingDown(small), "lightning interrupted an active order");
            h.method_36036();
        });
    }
}
