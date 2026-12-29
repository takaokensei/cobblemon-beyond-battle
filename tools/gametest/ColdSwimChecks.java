package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.ColdSwim;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class ColdSwimChecks {
    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void shiversAndGivesWayToRecall(class_4516 h) {
        var p = trainer(h);
        var mon = PokemonProperties.Companion.parse("charmander level=20").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        PokemonEntity a = mon.sendOut(h.method_35943(), p.method_19538().method_1031(0, 0, 3.4), null,
            e -> kotlin.Unit.INSTANCE);
        h.method_46226(ColdSwim.INSTANCE.begin(p, a), "fire partner did not react to cold water");
        h.method_46226(ColdSwim.INSTANCE.tick(p, a), "reaction did not stay active or approach the trainer");
        mon.recall();
        h.method_46226(!ColdSwim.INSTANCE.tick(p, a), "reaction outlived recall");
        h.method_36036();
    }
}
