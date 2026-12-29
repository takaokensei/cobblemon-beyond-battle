package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.HideBehind;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class HideChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 90)
    public void shyPartnerRetreatYieldsToOrder(class_4516 h) {
        FieldChecks.floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var spot = h.method_36052(new class_2338(5, 2, 5));
        owner.method_5808(spot.method_10263() + 0.5, spot.method_10264(), spot.method_10260() + 0.5, 0f, 0f);
        var mon = PokemonProperties.Companion.parse("pikachu level=30 nature=timid").create();
        Cobblemon.INSTANCE.getStorage().getParty(owner).set(0, mon);
        PokemonEntity actor = mon.sendOut(h.method_35943(), owner.method_19538().method_1031(2.0, 0, 0), null, e -> kotlin.Unit.INSTANCE);
        h.method_35951(40, () -> {
            var threat = owner.method_19538().method_1031(5.0, 0, 0);
            h.method_46226(HideBehind.INSTANCE.retreat(owner, actor, threat, 40L), "timid partner did not start hiding");
            h.method_46226(HideBehind.INSTANCE.isHiding(actor), "retreat state missing");
            HideBehind.INSTANCE.yieldToOrder(actor);
            h.method_46226(!HideBehind.INSTANCE.isHiding(actor), "trainer order did not stop retreat");
            h.method_36036();
        });
    }
}
