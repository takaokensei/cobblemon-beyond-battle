package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.life.PartnerWelcome;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class WelcomeBackGameTest {
    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 20, 12);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity partner(class_4516 h, class_3222 p, double dx) {
        var mon = PokemonProperties.Companion.parse("pikachu level=30 nature=jolly").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(dx, 0, 3.4), null, e -> kotlin.Unit.INSTANCE);
    }

    /** Another gesture may hold the partner's turn first, so wait for the welcome instead of a fixed tick. */
    private static void onStart(class_4516 h, PokemonEntity a, Runnable then) {
        boolean[] started = {false};
        for (int tick = 1; tick <= 90; tick++) h.method_35951(tick, () -> {
            if (started[0] || !PartnerWelcome.INSTANCE.active(a)) return;
            started[0] = true;
            then.run();
        });
        h.method_35951(91, () -> h.method_46226(started[0], "welcome did not start"));
    }

    @class_6302(method_35933 = "welcome_1", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 130)
    public void welcomeRunsAndJumps(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 10.0);
        boolean[] jumped = {false};
        PartnerWelcome.INSTANCE.joined(p);
        onStart(h, a, () -> {
            a.method_5808(p.method_23317() + 1.0, p.method_23318(), p.method_23321() + 1.0, 0f, 0f);
            a.method_18800(0.0, 0.0, 0.0);
            a.method_24830(true);
        });
        for (int tick = 1; tick <= 100; tick++) h.method_35951(tick, () -> {
            if (!PartnerWelcome.INSTANCE.active(a) && a.method_5858(p) < 9
                && (!a.method_24828() || a.method_18798().field_1351 > 0.05)) jumped[0] = true;
        });
        h.method_35951(105, () -> {
            h.method_46226(!PartnerWelcome.INSTANCE.active(a), "welcome did not end at the trainer");
            h.method_46226(jumped[0], "welcome did not jump");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 130)
    public void orderTakesOverTheWelcome(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 10.0);
        PartnerWelcome.INSTANCE.joined(p);
        onStart(h, a, () -> h.method_46226(FieldChecks.order(p, "vem") == 1, "trainer's come order failed"));
        h.method_35951(96, () -> {
            h.method_46226(!PartnerWelcome.INSTANCE.active(a), "welcome kept control after an order");
            a.getPokemon().recall();
            h.method_36036();
        });
    }
}
