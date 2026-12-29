package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.Defense;
import dev.companions.fight.DuoTurnCoordinator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class DuoChecks {

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity spawn(class_4516 h, class_3222 p, int slot, String species, String moveId, double dx) {
        var mon = PokemonProperties.Companion.parse(species + " level=35").create();
        mon.getMoveSet().setMove(0, Moves.INSTANCE.getByNameOrDummy(moveId).create());
        Cobblemon.INSTANCE.getStorage().getParty(p).set(slot, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(dx, 0, 2.0), null, e -> kotlin.Unit.INSTANCE);
    }

    private static class_1642 strongZombie(class_4516 h, int x, int y, int z, float hp) {
        var zombie = h.method_36007(class_1299.field_6051, x, y, z);
        zombie.method_5977(true);
        var maxHp = zombie.method_5996(class_5134.field_23716);
        if (maxHp != null) maxHp.method_6192(hp);
        zombie.method_6033(hp);
        return zombie;
    }

    @class_6302(method_35933 = "duo_strong", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 240)
    public void twoPartnersAlternateOnStrongMonster(class_4516 h) {
        Set<UUID> hitters = new HashSet<>();
        float[] prevHp = {80f};
        var p = trainer(h);
        var first = spawn(h, p, 0, "pikachu", "thunderbolt", -1.5);
        var second = spawn(h, p, 1, "eevee", "quickattack", 1.5);
        var zombie = strongZombie(h, 4, 2, 6, 80f);

        h.method_35951(10, () -> {
            Defense.INSTANCE.allow(p, true);
            Defense.INSTANCE.choose(p, true);
        });
        for (int t = 15; t < 220; t++) {
            h.method_35951(t, () -> {
                float cur = zombie.method_6032();
                if (cur < prevHp[0]) {
                    prevHp[0] = cur;
                    var attacker = zombie.method_6065();
                    if (attacker instanceof PokemonEntity pe) {
                        hitters.add(pe.getPokemon().getUuid());
                    } else if (zombie.method_6081() != null && zombie.method_6081().method_5529() instanceof PokemonEntity pe) {
                        hitters.add(pe.getPokemon().getUuid());
                    }
                }
            });
        }
        h.method_35951(25, () -> {
            var s = DuoTurnCoordinator.Companion.stateFor(p.method_5667());
            h.method_46226(s != null, "expected duo turn state to start on 80 HP zombie");
            h.method_46226(!s.getActiveId().equals(s.getWaitingId()), "active and waiting must differ");
            var aId = first.getPokemon().getUuid();
            var bId = second.getPokemon().getUuid();
            h.method_46226((s.getActiveId().equals(aId) && s.getWaitingId().equals(bId))
                || (s.getActiveId().equals(bId) && s.getWaitingId().equals(aId)), "unexpected partner UUIDs");
        });
        h.method_35951(220, () -> {
            var aId = first.getPokemon().getUuid();
            var bId = second.getPokemon().getUuid();
            var s = DuoTurnCoordinator.Companion.stateFor(p.method_5667());
            h.method_46226(hitters.contains(aId), "Pikachu never dealt real damage in duo fight (hitters=" + hitters.size() + ", hp=" + zombie.method_6032() + ")");
            h.method_46226(hitters.contains(bId), "Eevee never dealt real damage in duo fight (hitters=" + hitters.size() + ", hp=" + zombie.method_6032() + ")");
            h.method_46226(zombie.method_6032() < 80f, "monster health did not drop");
            h.method_46226(s == null || s.getSwaps() >= 1, "expected turn swap after hit");
            zombie.method_31472();
            DuoTurnCoordinator.Companion.clear();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "duo_ordinary", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void ordinaryZombieDoesNotStartDuoTurns(class_4516 h) {
        var p = trainer(h);
        spawn(h, p, 0, "pikachu", "thunderbolt", -1.5);
        spawn(h, p, 1, "eevee", "quickattack", 1.5);
        var zombie = h.method_36007(class_1299.field_6051, 4, 2, 6);
        zombie.method_5977(true);
        h.method_35951(10, () -> {
            Defense.INSTANCE.allow(p, true);
            Defense.INSTANCE.choose(p, true);
        });
        h.method_35951(40, () -> {
            var s = DuoTurnCoordinator.Companion.stateFor(p.method_5667());
            h.method_46226(s == null,
                "ordinary 20 HP unarmored zombie must not start duo turns (target=" + (s == null ? "null" : s.getTargetId())
                    + ", zombie=" + zombie.method_5667() + ", hp=" + zombie.method_6063() + ")");
            zombie.method_31472();
            DuoTurnCoordinator.Companion.clear();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "duo_order", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void trainerOrderWinsOverDuoTurns(class_4516 h) {
        var p = trainer(h);
        spawn(h, p, 0, "pikachu", "thunderbolt", -1.5);
        spawn(h, p, 1, "eevee", "quickattack", 1.5);
        var zombie = strongZombie(h, 4, 2, 6, 80f);
        h.method_35951(10, () -> {
            Defense.INSTANCE.allow(p, true);
            Defense.INSTANCE.choose(p, true);
        });
        h.method_35951(25, () -> {
            h.method_46226(DuoTurnCoordinator.Companion.stateFor(p.method_5667()) != null,
                "expected duo turn state before trainer order");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "expected stay order to succeed");
        });
        h.method_35951(40, () -> {
            h.method_46226(DuoTurnCoordinator.Companion.stateFor(p.method_5667()) == null,
                "trainer order did not cancel duo turns");
            zombie.method_31472();
            DuoTurnCoordinator.Companion.clear();
            h.method_36036();
        });
    }
}
