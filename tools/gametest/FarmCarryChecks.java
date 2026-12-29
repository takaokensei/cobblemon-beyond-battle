package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.CarriedDrop;
import dev.companions.CarryVisual;
import dev.companions.work.FarmRole;
import dev.companions.work.FarmTeam;
import dev.companions.work.Farmhand;
import dev.companions.work.FieldSwitch;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class FarmCarryChecks {

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity spawn(class_4516 h, class_3222 p, int slot, String species, double dx, double dz) {
        var mon = PokemonProperties.Companion.parse(species + " level=35").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(slot, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(dx, 0, dz), null, e -> kotlin.Unit.INSTANCE);
    }

    private static class_1542 dropAt(class_4516 h, class_3222 p, class_2338 pos, class_1792 item, int count) {
        var drop = new class_1542(h.method_35943(), pos.method_10263() + 0.5, pos.method_10264() + 0.1, pos.method_10260() + 0.5,
            new class_1799(item, count), 0, 0, 0);
        drop.method_6981(p);
        h.method_46226(h.method_35943().method_8649(drop), "failed to spawn harvest drop");
        return drop;
    }

    private static int countItem(class_2595 chest, class_1792 target) {
        int total = 0;
        for (int i = 0; i < chest.method_5439(); i++) {
            var stack = chest.method_5438(i);
            if (!stack.method_7960() && stack.method_7909() == target) total += stack.method_7947();
        }
        return total;
    }

    @class_6302(method_35933 = "farm_carry_deliver", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 220)
    public void freeHandedCarrierAttachesVisualAndStoresMultipleDrops(class_4516 h) {
        var p = trainer(h);
        var bulbasaur = spawn(h, p, 0, "bulbasaur", -1.5, 2.0);
        var dragonair = spawn(h, p, 1, "dragonair", 1.5, 2.0);
        var machamp = spawn(h, p, 2, "machamp", 0.0, 2.5);
        var centerPos = h.method_36052(new class_2338(4, 2, 5));
        var chestPos = h.method_36052(new class_2338(6, 2, 5));
        h.method_35946(4, 1, 5, class_2246.field_10362); // farmland
        h.method_35946(6, 2, 5, class_2246.field_10034); // chest
        var wheat = dropAt(h, p, centerPos, class_1802.field_8861, 4);
        var seeds = dropAt(h, p, centerPos.method_10069(-1, 0, 0), class_1802.field_8317, 3);
        FieldSwitch.INSTANCE.allow(p, true);
        FieldSwitch.INSTANCE.choose(p, true);

        boolean[] sawCarryVisual = {false};
        FarmTeam[] holder = {null};
        h.method_35951(25, () -> {
            var team = FarmTeam.Companion.create(p, List.of(bulbasaur, dragonair, machamp),
                class_243.method_24953(centerPos), chestPos);
            holder[0] = team;
            h.method_46226(team.getMembers().get(0).getRole() == FarmRole.HARVEST, "bulbasaur should harvest");
            h.method_46226(team.getMembers().get(2).getRole() == FarmRole.CARRY,
                "machamp (free hands) should be picked as carrier before dragonair");
            var carrierFarm = team.getMembers().get(2).getHelper().getFarm();
            h.method_46226(carrierFarm != null && carrierFarm.tryStore(h.method_35943().method_8510()),
                "carrier should claim and head for the first harvest drop");
        });
        for (int t = 26; t < 200; t++) {
            h.method_35951(t, () -> {
                var team = holder[0];
                if (team == null) return;
                var carrierFarm = team.getMembers().get(2).getHelper().getFarm();
                if (carrierFarm != null) carrierFarm.tick(h.method_35943().method_8510());
                if (CarryVisual.get(wheat) != null && CarryVisual.get(wheat).carrier() == machamp.method_5628()) {
                    sawCarryVisual[0] = true;
                }
                if (CarryVisual.get(seeds) != null && CarryVisual.get(seeds).carrier() == machamp.method_5628()) {
                    sawCarryVisual[0] = true;
                }
            });
        }
        h.method_35951(205, () -> {
            var chest = (class_2595) h.method_35943().method_8321(chestPos);
            h.method_46226(sawCarryVisual[0], "expected CarryVisual attached with carrier entity id while hauling");
            h.method_46226(countItem(chest, class_1802.field_8861) == 4, "expected 4 wheat stored in chest");
            h.method_46226(countItem(chest, class_1802.field_8317) == 3, "expected 3 wheat seeds chained and stored in chest");
            holder[0].stop();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "farm_carry_full", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void fullChestKeepsOverflowDropSafe(class_4516 h) {
        var p = trainer(h);
        var machamp = spawn(h, p, 0, "machamp", 0.0, 2.5);
        var centerPos = h.method_36052(new class_2338(4, 2, 5));
        var chestPos = h.method_36052(new class_2338(5, 2, 5));
        h.method_35946(5, 2, 5, class_2246.field_10034);
        var chest = (class_2595) h.method_35943().method_8321(chestPos);
        for (int i = 0; i < chest.method_5439(); i++) {
            chest.method_5447(i, new class_1799(class_1802.field_20412, 64)); // cobblestone filling every slot
        }
        var wheat = dropAt(h, p, centerPos, class_1802.field_8861, 5);
        FieldSwitch.INSTANCE.allow(p, true);
        FieldSwitch.INSTANCE.choose(p, true);

        Farmhand[] holder = {null};
        h.method_35951(25, () -> {
            var farm = new Farmhand(p, machamp, class_243.method_24953(centerPos), chestPos, FarmRole.CARRY);
            holder[0] = farm;
            h.method_46226(farm.tryStore(h.method_35943().method_8510()), "carrier should pick up wheat even before checking full chest");
        });
        for (int t = 26; t < 140; t++) {
            h.method_35951(t, () -> {
                if (holder[0] != null) holder[0].tick(h.method_35943().method_8510());
            });
        }
        h.method_35951(145, () -> {
            h.method_46226(wheat.method_5805() && wheat.method_6983().method_7947() == 5,
                "full chest must not lose or duplicate the harvest stack");
            h.method_46226(!((CarriedDrop) wheat).companionsCarried(), "carry lease must be cleared after full chest refusal");
            h.method_46226(CarryVisual.get(wheat) == null, "CarryVisual must be cleared after releasing overflow");
            holder[0].stop();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "farm_carry_cancel", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void cancelReleasesCarriedDropCleanly(class_4516 h) {
        var p = trainer(h);
        var machamp = spawn(h, p, 0, "machamp", 0.0, 2.5);
        var centerPos = h.method_36052(new class_2338(4, 2, 5));
        var chestPos = h.method_36052(new class_2338(6, 2, 5));
        h.method_35946(6, 2, 5, class_2246.field_10034);
        var wheat = dropAt(h, p, machamp.method_24515(), class_1802.field_8861, 3);
        FieldSwitch.INSTANCE.allow(p, true);
        FieldSwitch.INSTANCE.choose(p, true);

        Farmhand[] holder = {null};
        h.method_35951(25, () -> {
            var farm = new Farmhand(p, machamp, class_243.method_24953(centerPos), chestPos, FarmRole.CARRY);
            holder[0] = farm;
            h.method_46226(farm.tryStore(h.method_35943().method_8510()), "carrier should target wheat");
        });
        h.method_35951(30, () -> {
            holder[0].tick(h.method_35943().method_8510());
            holder[0].stop();
            h.method_46226(!((CarriedDrop) wheat).companionsCarried(), "stop did not release carry lease");
            h.method_46226(CarryVisual.get(wheat) == null, "stop did not clear CarryVisual");
            h.method_46226(wheat.method_5805() && wheat.method_6983().method_7947() == 3, "stop lost items");
            h.method_36036();
        });
    }
}
