package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.fight.BossMood;
import dev.companions.fight.BossReaction;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class BossReactionChecks {

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 12, 12);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(5, 2, 5));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity spawn(class_4516 h, class_3222 p, int slot, String spec, double dx) {
        var mon = PokemonProperties.Companion.parse(spec).create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(slot, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(dx, 0, 1.5), null, e -> kotlin.Unit.INSTANCE);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void wardenTriggersFearOrAngerByNatureAndYieldsToOrder(class_4516 h) {
        var p = trainer(h);
        var timid = spawn(h, p, 0, "pikachu level=30 nature=timid", -1.5);
        var brave = spawn(h, p, 1, "eevee level=30 nature=brave", 1.5);

        h.method_35951(40, () -> {
            var zombie = h.method_36007(class_1299.field_6051, 5, 2, 9);
            zombie.method_5977(true);
            var warden = h.method_36007(class_1299.field_38095, 5, 2, 10);
            warden.method_5977(true);

            long now = h.method_35943().method_8510();
            h.method_46226(BossReaction.INSTANCE.react(p, timid, zombie, now) == null, "normal zombie must not trigger boss reaction");
            h.method_46226(BossReaction.INSTANCE.react(p, timid, warden, now) == BossMood.FEAR, "timid partner must react with FEAR to Warden");
            h.method_46226(BossReaction.INSTANCE.currentMood(timid) == BossMood.FEAR, "timid mood state missing");
            h.method_46226(BossReaction.INSTANCE.react(p, brave, warden, now) == BossMood.ANGER, "brave partner must react with ANGER to Warden");
            h.method_46226(BossReaction.INSTANCE.currentMood(brave) == BossMood.ANGER, "brave mood state missing");

            BossReaction.INSTANCE.yieldToOrder(timid);
            h.method_46226(!BossReaction.INSTANCE.isReacting(timid), "trainer order must cancel boss reaction");

            zombie.method_31472();
            warden.method_31472();
            BossReaction.INSTANCE.clear();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void witherTriggersReactionByNature(class_4516 h) {
        var p = trainer(h);
        var brave = spawn(h, p, 0, "pikachu level=30 nature=brave", 1.5);

        h.method_35951(40, () -> {
            var wither = h.method_36007(class_1299.field_6119, 5, 3, 10);
            wither.method_5977(true);

            long now = h.method_35943().method_8510();
            h.method_46226(BossReaction.INSTANCE.react(p, brave, wither, now) == BossMood.ANGER, "brave partner must react with ANGER to Wither");
            h.method_46226(BossReaction.INSTANCE.isReacting(brave), "wither reaction state missing");

            wither.method_31472();
            BossReaction.INSTANCE.clear();
            h.method_36036();
        });
    }
}
