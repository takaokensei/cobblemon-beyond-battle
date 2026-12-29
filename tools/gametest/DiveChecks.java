package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.DiveEscort;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class DiveChecks {

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 9);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        return p;
    }

    private static PokemonEntity spawn(class_4516 h, class_3222 p, int slot, String species, class_243 at) {
        var mon = PokemonProperties.Companion.parse(species + " level=30").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(slot, mon);
        return mon.sendOut(h.method_35943(), at, null, e -> kotlin.Unit.INSTANCE);
    }

    private static void pool(class_4516 h) {
        // 7x4x7 water pool above a stone floor so both trainer and Water partner can submerge safely.
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                for (int y = 2; y <= 5; y++) {
                    h.method_35946(x, y, z, class_2246.field_10382);
                }
            }
        }
    }

    @class_6302(method_35933 = "dive_escort", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void waterPartnerEscortsReplenishesAirAndPullsUpWhenLow(class_4516 h) {
        var p = trainer(h);
        pool(h);
        var center = h.method_36052(new class_2338(4, 2, 4));
        p.method_5808(center.method_10263() + 0.5, center.method_10264(), center.method_10260() + 0.5, 0f, 0f);
        var squirtle = spawn(h, p, 0, "squirtle", p.method_19538().method_1031(0.0, 0.0, 1.5));

        double[] maxVy = {-1.0};
        boolean[] sawLift = {false};
        h.method_35951(15, () -> {
            h.method_46226(FieldChecks.order(p, "dive") == 1, "dive order should start for Water partner in water");
            h.method_46226(DiveEscort.isEscorting(p), "expected DiveEscort active for trainer");
            h.method_46226(DiveEscort.isEscorting(squirtle), "expected DiveEscort active for squirtle");
            p.method_5855(60); // Simulate low air (2 bubbles left).
        });
        for (int t = 16; t < 75; t++) {
            h.method_35951(t, () -> {
                double vy = p.method_18798().field_1351;
                if (vy > maxVy[0]) maxVy[0] = vy;
                if (vy >= 0.20) sawLift[0] = true;
            });
        }
        h.method_35951(80, () -> {
            h.method_46226(sawLift[0], "expected upward rescue lift when air dropped below threshold (maxVy="
                + maxVy[0] + ", air=" + p.method_5669() + ", eyeWater=" + p.method_5777(class_3486.field_15517) + ")");
            h.method_46226(p.method_5669() > 60, "expected bubble replenishment to raise air supply (air=" + p.method_5669() + ")");
            // Cancel leaves nothing stuck and modifies zero water blocks.
            h.method_46226(FieldChecks.order(p, "stop") == 1, "stop order should cancel dive escort");
            h.method_46226(!DiveEscort.isEscorting(p) && !DiveEscort.isEscorting(squirtle), "dive escort still active after cancel");
            h.method_46226(h.method_35943().method_8320(center).method_27852(class_2246.field_10382), "water block changed unexpectedly");
            DiveEscort.clear();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "dive_refusals", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void diveRefusesNonWaterPartnerAndDryLand(class_4516 h) {
        var p = trainer(h);
        var dry = h.method_36052(new class_2338(4, 2, 4));
        p.method_5808(dry.method_10263() + 0.5, dry.method_10264(), dry.method_10260() + 0.5, 0f, 0f);
        spawn(h, p, 0, "pikachu", p.method_19538().method_1031(0.0, 0.0, 1.5));

        h.method_35951(15, () -> {
            h.method_46226(FieldChecks.order(p, "dive") == 0, "non-Water partner must be refused dive");
            h.method_46226(!DiveEscort.isEscorting(p), "escort started for non-Water partner");
        });
        h.method_35951(25, () -> {
            spawn(h, p, 1, "squirtle", p.method_19538().method_1031(1.5, 0.0, 1.0));
        });
        h.method_35951(40, () -> {
            h.method_46226(FieldChecks.order(p, "dive") == 0, "dry land without nearby water must be refused");
            h.method_46226(!DiveEscort.isEscorting(p), "escort started without water nearby");
            // Portuguese phrase should also parse cleanly.
            h.method_46226(FieldChecks.order(p, "mergulha") == 0, "PT dive order parsed and refused on dry land");
            DiveEscort.clear();
            h.method_36036();
        });
    }
}
