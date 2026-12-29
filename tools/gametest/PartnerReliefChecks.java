package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.life.PartnerRelief;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public final class PartnerReliefChecks {
    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 20, 12);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity partner(class_4516 h, class_3222 p) {
        var mon = PokemonProperties.Companion.parse("eevee level=30 nature=jolly").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(2.6, 0, 5.4), null,
            e -> kotlin.Unit.INSTANCE);
    }

    private static void onStart(class_4516 h, class_3222 p, PokemonEntity a, Runnable then) {
        boolean[] started = {false};
        PartnerRelief.INSTANCE.saved(p);
        for (int tick = 1; tick <= 90; tick++) h.method_35951(tick, () -> {
            if (started[0] || !PartnerRelief.INSTANCE.active(a)) return;
            started[0] = true;
            then.run();
        });
        h.method_35951(91, () -> h.method_46226(started[0], "totem relief did not start"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 280)
    public void partnerRunsToTrainerAndEndsTheComfort(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p);
        double[] end = {-1};
        onStart(h, p, a, () -> {});
        for (int tick = 2; tick < 250; tick++) h.method_35951(tick, () -> {
            if (PartnerRelief.INSTANCE.active(a)) end[0] = a.method_5858(p);
        });
        h.method_35951(250, () -> {
            h.method_46226(!PartnerRelief.INSTANCE.active(a), "comfort did not end after reaching the trainer");
            h.method_46226(end[0] >= 0 && end[0] <= 5.0, "partner did not come close to the trainer: " + end[0]);
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 130)
    public void trainerOrderTakesOverComfortRun(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p);
        onStart(h, p, a, () -> h.method_46226(FieldChecks.order(p, "vem") == 1, "trainer's come order failed"));
        h.method_35951(96, () -> {
            h.method_46226(!PartnerRelief.INSTANCE.active(a), "comfort kept control after an order");
            a.getPokemon().recall();
            h.method_36036();
        });
    }
}
