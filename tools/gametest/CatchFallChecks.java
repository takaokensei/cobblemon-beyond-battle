package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.life.CatchFall;
import dev.companions.life.CatchFallPolicy;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class CatchFallChecks {
    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 12, 12);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(5, 2, 5));
        p.method_5808(o.method_10263() + 0.5, o.method_10264() + 8.0, o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity summon(class_4516 h, class_3222 p, String species, double dx, double dy, double dz) {
        var mon = PokemonProperties.Companion.parse(species + " level=35").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(dx, dy, dz), null, e -> kotlin.Unit.INSTANCE);
    }

    @class_6302(method_35933 = "catch_fall_1", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void flyerSlowsDeadlyFallAndEnforcesCooldown(class_4516 h) {
        var p = trainer(h);
        var bird = summon(h, p, "pidgeot", 2.0, 2.0, 0.0);
        h.method_35951(25, () -> {
            CatchFall.INSTANCE.clearForTest(p);
            Cobblemon.INSTANCE.getStorage().getParty(p).set(0, bird.getPokemon());
            p.method_7336(class_1934.field_9215);
            p.method_31549().field_7477 = false;
            long now = h.method_35943().method_8510();
            p.method_24830(false);
            p.field_6017 = 8.0f;
            p.method_18800(0.0, -0.75, 0.0);
            bird.method_5875(false);
            try {
                h.method_46226(CatchFall.INSTANCE.tryRescue(p, now),
                    "flyer did not rescue falling trainer: ready=" + dev.companions.PartnerOrder.Companion.ready(p, bird)
                        + " canFly=" + bird.canFly()
                        + " dist=" + bird.method_5739(p)
                        + " alive=" + p.method_5805()
                        + " spec=" + p.method_7325()
                        + " creative=" + p.method_7337()
                        + " slot0=" + Cobblemon.INSTANCE.getStorage().getParty(p).get(0));
                h.method_46226(CatchFall.INSTANCE.isRescuing(p), "rescue did not become active");
                h.method_46226(bird.method_5740(), "diving bird did not enable NoGravity");
                h.method_46226(p.method_18798().field_1351 >= CatchFallPolicy.SLOW_FALL_VY - 1e-4,
                    "trainer fall speed was not slowed");
                h.method_46226(p.field_6017 == 0.0f, "trainer fallDistance was not reset");
                h.method_46226(CatchFall.INSTANCE.coolingDown(p, now + 10), "cooldown did not start");
                h.method_46226(!CatchFall.INSTANCE.tryRescue(p, now + 10), "rescue fired twice during cooldown");
            } finally {
                CatchFall.INSTANCE.clearForTest(p);
            }
            h.method_46226(!bird.method_5740(), "bird NoGravity was not restored on finish");
            bird.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "catch_fall_2", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void nonRescuerLeavesFallAlone(class_4516 h) {
        var p = trainer(h);
        var eevee = summon(h, p, "eevee", 1.5, 0.0, 0.0);
        h.method_35951(25, () -> {
            CatchFall.INSTANCE.clearForTest(p);
            long now = h.method_35943().method_8510();
            p.method_24830(false);
            p.field_6017 = 8.0f;
            p.method_18800(0.0, -0.75, 0.0);
            h.method_46226(!CatchFall.INSTANCE.tryRescue(p, now), "non-flying non-psychic Eevee should not catch fall");
            h.method_46226(!CatchFall.INSTANCE.isRescuing(p), "rescue should stay inactive");
            eevee.getPokemon().recall();
            h.method_36036();
        });
    }
}
