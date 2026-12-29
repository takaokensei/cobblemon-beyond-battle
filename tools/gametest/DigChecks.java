package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.action.VanillaProtectionHook;
import dev.companions.work.DigTreasure;
import dev.companions.work.FieldSwitch;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class DigChecks {

    private static class_3222 trainer(class_4516 h, boolean grassFloor) {
        FieldChecks.floor(h, 12, 12);
        if (grassFloor) {
            for (int x = 0; x < 12; x++) {
                for (int z = 0; z < 12; z++) {
                    h.method_35946(x, 1, z, class_2246.field_10219); // GRASS_BLOCK
                }
            }
        }
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215); // SURVIVAL
        var o = h.method_36052(new class_2338(5, 2, 5));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity spawn(class_4516 h, class_3222 p, String spec) {
        var mon = PokemonProperties.Companion.parse(spec).create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(1.5, 0, 1.0), null, e -> kotlin.Unit.INSTANCE);
    }

    private static void allowField(class_4516 h, class_3222 p, boolean allowed) {
        try {
            h.method_35943().method_8503().method_3734().method_9235().execute(
                "gamerule companionsFieldWork " + allowed,
                h.method_35943().method_8503().method_3739().method_9217()
            );
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        FieldSwitch.INSTANCE.choose(p, allowed);
    }

    private static int countInventoryItems(class_3222 p) {
        int total = 0;
        var inv = p.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            var stack = inv.method_5438(i);
            if (!stack.method_7960()) total += stack.method_7947();
        }
        return total;
    }

    @class_6302(method_35933 = "dig_success", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 260)
    public void groundPartnerDigsOncePerDayAndDeliversFind(class_4516 h) {
        var p = trainer(h, true);
        spawn(h, p, "sandshrew level=25");
        var sampleSpot = h.method_36052(new class_2338(2, 1, 2));
        h.method_35951(15, () -> {
            allowField(h, p, true);
            h.method_46226(DigTreasure.INSTANCE.start(p, null) == 1, "sandshrew should start digging");
            h.method_46226(DigTreasure.INSTANCE.hasActive(p), "dig should be active after start");
        });
        h.method_35951(220, () -> {
            int count = countInventoryItems(p);
            h.method_46226(!DigTreasure.INSTANCE.hasActive(p), "dig should have finished by tick 220");
            h.method_46226(count >= 1 && count <= 2, "expected 1-2 treasure items delivered, got " + count);
            h.method_46226(h.method_35943().method_8320(sampleSpot).method_27852(class_2246.field_10219),
                "digging must not alter terrain blocks");
            h.method_46226(DigTreasure.INSTANCE.start(p, null) == 0,
                "partner must refuse a second dig on the same Minecraft day");
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "dig_protected", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void protectedGroundRefusesDig(class_4516 h) {
        var p = trainer(h, true);
        spawn(h, p, "sandshrew level=25");
        h.method_35951(15, () -> {
            allowField(h, p, true);
            var prev = DigTreasure.protection;
            DigTreasure.protection = (world, owner, pos, mutates) -> !mutates;
            try {
                h.method_46226(DigTreasure.INSTANCE.start(p, null) == 0,
                    "dig must be refused on protected ground");
                h.method_46226(!DigTreasure.INSTANCE.hasActive(p), "no dig should start on protected ground");
                h.method_46226(countInventoryItems(p) == 0, "no item should be created on protected ground");
            } finally {
                DigTreasure.protection = prev != null ? prev : VanillaProtectionHook.INSTANCE;
            }
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "dig_cancel", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void cancelBeforeFindPreservesDailyQuota(class_4516 h) {
        var p = trainer(h, true);
        spawn(h, p, "sandshrew level=25");
        h.method_35951(15, () -> {
            allowField(h, p, true);
            h.method_46226(DigTreasure.INSTANCE.start(p, null) == 1, "initial start failed");
        });
        h.method_35951(25, () -> {
            h.method_46226(DigTreasure.INSTANCE.cancel(p, true) == 1, "cancel should stop active dig");
            h.method_46226(!DigTreasure.INSTANCE.hasActive(p), "dig should not remain active after cancel");
            h.method_46226(countInventoryItems(p) == 0, "cancel before find must not deliver items");
            h.method_46226(DigTreasure.INSTANCE.start(p, null) == 1,
                "cancel before find must preserve the daily quota");
            DigTreasure.INSTANCE.cancel(p, false);
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "dig_refused", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void ineligiblePartnerIsRefused(class_4516 h) {
        var p = trainer(h, true);
        spawn(h, p, "pikachu level=25 ability=static moves=thunderbolt");
        h.method_35951(15, () -> {
            allowField(h, p, true);
            h.method_46226(DigTreasure.INSTANCE.start(p, null) == 0,
                "ineligible non-ground partner without dig/good nose must be refused");
            h.method_46226(countInventoryItems(p) == 0, "no item should be created on refusal");
            h.method_36036();
        });
    }
}
