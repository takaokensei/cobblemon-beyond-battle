package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.PartnerGroup;
import dev.companions.PartnerGroupPolicy;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public class ManyPartnersChecks {

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 16, 16);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(8, 2, 8));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static List<PokemonEntity> spawnSix(class_4516 h, class_3222 p, double ox, double oz) {
        String[] species = {"pikachu", "eevee", "bulbasaur", "charmander", "squirtle", "vulpix"};
        var list = new ArrayList<PokemonEntity>(6);
        for (int i = 0; i < 6; i++) {
            var mon = PokemonProperties.Companion.parse(species[i] + " level=25").create();
            Cobblemon.INSTANCE.getStorage().getParty(p).set(i, mon);
            var pos = p.method_19538().method_1031(ox, 0, oz);
            list.add(mon.sendOut(h.method_35943(), pos, null, e -> kotlin.Unit.INSTANCE));
        }
        return list;
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void sixPartnersDoNotPushTrainer(class_4516 h) {
        var p = trainer(h);
        var partners = spawnSix(h, p, 0.25, 0.25);

        h.method_35951(30, () -> {
            p.method_18800(0.0, 0.0, 0.0);
            for (var partner : partners) {
                partner.method_5697(p);
                p.method_5697(partner);
            }
            var vel = p.method_18798();
            double horizSqr = vel.field_1352 * vel.field_1352 + vel.field_1350 * vel.field_1350;
            h.method_46226(horizSqr < 1e-9, "owned partners pushed their trainer: vel=" + vel);
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void sixPartnersSpreadIntoLooseGroupAndClearDoorway(class_4516 h) {
        var p = trainer(h);
        // Place an oak door right behind the trainer where a partner would normally stand.
        h.method_35946(8, 2, 6, class_2246.field_10149);
        var partners = spawnSix(h, p, 0.0, -2.0);

        h.method_35951(35, () -> {
            var world = h.method_35943();
            var slots = PartnerGroup.INSTANCE.arrange(p, partners);
            h.method_46226(slots.size() == 6, "expected 6 assigned slots, got " + slots.size());

            var blocks = new HashSet<class_2338>();
            var points = new ArrayList<class_243>(slots.values());
            for (var pt : points) {
                var bp = class_2338.method_49638(pt);
                h.method_46226(blocks.add(bp), "two partners stacked on the same block: " + bp);
                h.method_46226(!PartnerGroup.INSTANCE.isDoorway(world, bp), "partner slot blocks doorway: " + bp);
                h.method_46226(
                    PartnerGroupPolicy.INSTANCE.horizontalDistance(pt, p.method_19538()) >= PartnerGroupPolicy.TRAINER_BUFFER - 1e-6,
                    "partner slot crowds trainer: " + pt
                );
            }
            for (int i = 0; i < points.size(); i++) {
                for (int j = i + 1; j < points.size(); j++) {
                    double d = PartnerGroupPolicy.INSTANCE.horizontalDistance(points.get(i), points.get(j));
                    h.method_46226(d >= PartnerGroupPolicy.MIN_PARTNER_SPACING - 1e-6, "partners too close: " + d);
                }
            }
            PartnerGroup.INSTANCE.clear();
            h.method_36036();
        });
    }
}
