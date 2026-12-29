package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.life.TwoFriends;
import net.minecraft.*;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

public class TwoFriendsGameTest {
    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var origin = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(origin.method_10263() + 0.5, origin.method_10264(), origin.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity partner(class_4516 h, class_3222 p, int slot, double dx) {
        var mon = PokemonProperties.Companion.parse("pikachu level=30 nature=hardy").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(slot, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(dx, 0, 3.4), null, e -> kotlin.Unit.INSTANCE);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 190)
    public void chaseAndRest(class_4516 h) {
        var p = trainer(h);
        var first = partner(h, p, 0, -2.8);
        var second = partner(h, p, 1, 2.8);
        TwoFriends.INSTANCE.playSoon(first, second);
        boolean[] seen = new boolean[3];
        for (int tick = 1; tick < 180; tick++) h.method_35951(tick, () -> {
            var phase = TwoFriends.INSTANCE.phase(first, second);
            if (phase == TwoFriends.Phase.CHASE) seen[0] = true;
            if (seen[0] && phase == TwoFriends.Phase.REST) seen[1] = true;
            if (seen[1] && phase == null) seen[2] = true;
        });
        h.method_35951(180, () -> {
            h.method_46226(seen[0], "partners did not start their play" + FieldChecks.why(p, first) + FieldChecks.why(p, second));
            h.method_46226(seen[1], "partners did not settle together");
            h.method_46226(seen[2], "play did not end");
            first.getPokemon().recall();
            second.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 150)
    public void followOrderInterruptsTheChase(class_4516 h) {
        var p = trainer(h);
        var first = partner(h, p, 0, -2.8);
        var second = partner(h, p, 1, 2.8);
        TwoFriends.INSTANCE.playSoon(first, second);
        int[] state = {0};
        for (int tick = 1; tick < 140; tick++) h.method_35951(tick, () -> {
            var phase = TwoFriends.INSTANCE.phase(first, second);
            if (state[0] == 0 && phase == TwoFriends.Phase.CHASE) {
                h.method_46226(FieldChecks.order(p, "follow me") == 1, "follow order was refused");
                state[0] = 1;
            } else if (state[0] > 0 && ++state[0] == 12) {
                h.method_46226(phase == null, "play overrode the follow order");
            }
        });
        h.method_35951(140, () -> {
            h.method_46226(state[0] > 12, "partners did not start chasing before the order");
            first.getPokemon().recall();
            second.getPokemon().recall();
            h.method_36036();
        });
    }
}
