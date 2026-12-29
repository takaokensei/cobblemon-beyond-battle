package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.CarriedDrop;
import dev.companions.work.FieldSwitch;
import dev.companions.work.Telekinesis;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

import java.util.List;

public class TelekinesisChecks {

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 12);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity spawn(class_4516 h, class_3222 p, String species) {
        var mon = PokemonProperties.Companion.parse(species + " level=40").create();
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

    private static int countDiamonds(class_3222 p) {
        int total = 0;
        var inv = p.method_31548();
        for (int i = 0; i < inv.method_5439(); i++) {
            var stack = inv.method_5438(i);
            if (stack.method_31574(class_1802.field_8477)) total += stack.method_7947();
        }
        return total;
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void psychicLiftsDropAcrossGap(class_4516 h) {
        var p = trainer(h);
        spawn(h, p, "espeon");
        var world = h.method_35943();
        var dropPos = p.method_19538().method_1031(0.0, 0.2, 6.0);
        var item = new class_1542(world, dropPos.field_1352, dropPos.field_1351, dropPos.field_1350,
            new class_1799(class_1802.field_8477, 1));
        item.method_6988();
        world.method_8649(item);
        h.method_35951(15, () -> {
            allowField(h, p, true);
            h.method_46226(Telekinesis.INSTANCE.start(p) == 1, "espeon refused to lift diamond");
            h.method_46226(item.method_5740(), "item gravity was not disabled during lift");
        });
        h.method_35951(140, () -> {
            h.method_46226(countDiamonds(p) == 1, "expected exactly 1 diamond delivered, got " + countDiamonds(p));
            h.method_46226(item.method_31481(), "original item entity should be removed on pickup");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void nonPsychicRefusedTelekinesis(class_4516 h) {
        var p = trainer(h);
        spawn(h, p, "pikachu");
        var world = h.method_35943();
        var dropPos = p.method_19538().method_1031(0.0, 0.2, 5.0);
        var item = new class_1542(world, dropPos.field_1352, dropPos.field_1351, dropPos.field_1350,
            new class_1799(class_1802.field_8477, 1));
        item.method_6988();
        world.method_8649(item);
        h.method_35951(15, () -> {
            allowField(h, p, true);
            h.method_46226(Telekinesis.INSTANCE.start(p) == 0, "non-psychic partner should not lift");
            h.method_46226(countDiamonds(p) == 0, "diamond should stay on ground");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void cancelTelekinesisRestoresGravity(class_4516 h) {
        var p = trainer(h);
        spawn(h, p, "espeon");
        var world = h.method_35943();
        var dropPos = p.method_19538().method_1031(0.0, 0.2, 8.0);
        var item = new class_1542(world, dropPos.field_1352, dropPos.field_1351, dropPos.field_1350,
            new class_1799(class_1802.field_8477, 1));
        item.method_6988();
        world.method_8649(item);
        h.method_35951(15, () -> {
            allowField(h, p, true);
            h.method_46226(Telekinesis.INSTANCE.start(p) == 1, "start failed");
        });
        h.method_35951(25, () -> {
            h.method_46226(Telekinesis.INSTANCE.cancel(p) == 1, "cancel failed");
            h.method_46226(!item.method_5740(), "gravity was not restored on cancel");
            h.method_46226(!((CarriedDrop) item).companionsCarried(), "carried flag was not cleared on cancel");
            h.method_46226(countDiamonds(p) == 0, "item should not be delivered after cancel");
            h.method_36036();
        });
    }
}
