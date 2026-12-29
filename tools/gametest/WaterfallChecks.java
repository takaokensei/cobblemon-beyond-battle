package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.Defense;
import dev.companions.Session;
import dev.companions.action.MoveCatalog;
import dev.companions.action.SafetyPolicy;
import dev.companions.action.VanillaProtectionHook;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class WaterfallChecks {

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 12, 16);
        for (int x = 0; x < 12; x++) {
            for (int y = 2; y <= 10; y++) {
                for (int z = 0; z < 16; z++) {
                    h.method_35946(x, y, z, class_2246.field_10124); // AIR
                }
            }
        }
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215); // SURVIVAL
        var o = h.method_36052(new class_2338(2, 2, 4));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, -60f, 0f);
        return p;
    }

    private static PokemonEntity spawnGyarados(class_4516 h, class_3222 p) {
        var mon = PokemonProperties.Companion.parse("gyarados level=40").create();
        mon.getMoveSet().setMove(0, Moves.INSTANCE.getByName("waterfall").create());
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        var spawn = h.method_36052(new class_2338(5, 2, 3));
        var actor = mon.sendOut(
            h.method_35943(),
            new class_243(spawn.method_10263() + 0.5, spawn.method_10264(), spawn.method_10260() + 0.5),
            null,
            e -> kotlin.Unit.INSTANCE
        );
        h.method_46226(actor != null, "gyarados missing");
        return actor;
    }

    private static void shadeZombie(class_4516 h, int x, int z) {
        // High enough (y=14) that tall Gyarados keeps a clear eye-to-zombie line of sight.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                h.method_35946(x + dx, 14, z + dz, class_2246.field_10340);
            }
        }
    }

    private static void allowDefense(class_4516 h, class_3222 p, boolean allowed) {
        Defense.INSTANCE.allow(p, allowed);
        Defense.INSTANCE.choose(p, allowed);
    }

    @class_6302(method_35933 = "waterfall_hit", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 170)
    public void waterfallDamagesExtinguishesAndLiftsHostileMonsterAtTwentyEightTicks(class_4516 h) {
        var p = trainer(h);
        var actor = spawnGyarados(h, p);
        var w = h.method_35943();
        shadeZombie(h, 5, 9);
        var at = h.method_36052(new class_2338(5, 2, 9));
        var zombie = new class_1642(class_1299.field_6051, w);
        zombie.method_5808(at.method_10263() + 0.5, at.method_10264(), at.method_10260() + 0.5, 180f, 0f);
        zombie.method_5977(true);
        w.method_8649(zombie);
        float startHp = zombie.method_6032();
        var sessionRef = new Session[1];
        var hitAt = new int[] { -1 };
        var startEmit = new int[] { -1 };
        var maxVy = new double[] { 0.0 };
        var wasLitAtHit = new boolean[] { false };
        var stillLitAfterHit = new boolean[] { true };

        var startRay = new String[] { "none" };
        h.method_35951(25, () -> {
            allowDefense(h, p, true);
            actor.method_5636(0f); // Face +Z directly toward zombie.
            actor.method_5847(0f);
            actor.method_36456(0f);
            zombie.method_5639(15.0f); // Ignite for 15 s so Waterfall extinguishes it cleanly at contact.
            var spec = MoveCatalog.INSTANCE.getWATERFALL();
            var ray = dev.companions.TargetingKt.clipBlock(actor, actor.method_33571(), zombie.method_5829().method_1005());
            startRay[0] = ray.method_17783() + "(" + w.method_8320(ray.method_17777()) + ")@" + ray.method_17777().method_23854()
                + " d=" + actor.method_33571().method_1022(zombie.method_5829().method_1005());
            var session = new Session(
                p, actor, 0, null, zombie, w.method_8510(), spec,
                new SafetyPolicy(true, false, false, false, false, false, false, false),
                VanillaProtectionHook.INSTANCE
            );
            sessionRef[0] = session;
            session.begin();
        });
        for (int t = 26; t <= 140; t++) {
            final int tick = t;
            h.method_35951(tick, () -> {
                var s = sessionRef[0];
                if (s == null) return;
                boolean litBefore = zombie.method_5809();
                double vyBefore = zombie.method_18798().field_1351;
                if (!s.getState().getStopped()) {
                    s.advance(w.method_8510(), () -> {
                        startEmit[0] = tick;
                        return kotlin.Unit.INSTANCE;
                    });
                }
                double vyAfter = zombie.method_18798().field_1351;
                if (vyAfter > maxVy[0]) {
                    maxVy[0] = vyAfter;
                }
                if (hitAt[0] < 0 && vyAfter >= 0.40 && vyBefore < 0.40) {
                    hitAt[0] = tick;
                    wasLitAtHit[0] = litBefore;
                    stillLitAfterHit[0] = zombie.method_5809();
                }
            });
        }
        h.method_35951(145, () -> {
            var s = sessionRef[0];
            String diag = s == null ? "null" : ("phase=" + s.getState().getPhase() + " stopped=" + s.getState().getStopped()
                + " canceled=" + s.getCanceled() + " ray=" + startRay[0] + " actorEye=" + actor.method_33571() + " zPos=" + zombie.method_19538());
            h.method_46226(zombie.method_6032() < startHp, "waterfall did not damage hostile zombie (hp=" + zombie.method_6032() + " " + diag + ")");
            h.method_46226(hitAt[0] > 0, "waterfall contact lift never fired (startEmit=" + startEmit[0] + " maxVy=" + maxVy[0] + " " + diag + ")");
            h.method_46226(wasLitAtHit[0] && !stillLitAfterHit[0],
                "waterfall should extinguish fire on monster (litBefore=" + wasLitAtHit[0] + " litAfter=" + stillLitAfterHit[0] + ")");
            h.method_46226(!zombie.method_5809(), "shaded zombie should stay extinguished after hit");
            h.method_46226(maxVy[0] >= 0.40, "waterfall should lift monster upward, maxVy=" + maxVy[0]);
            var stone = h.method_36052(new class_2338(5, 1, 9));
            h.method_46226(w.method_8320(stone).method_27852(class_2246.field_10340),
                "waterfall must not alter terrain blocks");
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "waterfall_cancel", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 90)
    public void cancelBeforeContactDealsNoDamage(class_4516 h) {
        var p = trainer(h);
        var actor = spawnGyarados(h, p);
        var w = h.method_35943();
        shadeZombie(h, 5, 9);
        var at = h.method_36052(new class_2338(5, 2, 9));
        var zombie = new class_1642(class_1299.field_6051, w);
        zombie.method_5808(at.method_10263() + 0.5, at.method_10264(), at.method_10260() + 0.5, 180f, 0f);
        zombie.method_5977(true);
        w.method_8649(zombie);
        float startHp = zombie.method_6032();
        var sessionRef = new Session[1];

        h.method_35951(25, () -> {
            allowDefense(h, p, true);
            var spec = MoveCatalog.INSTANCE.getWATERFALL();
            var session = new Session(
                p, actor, 0, null, zombie, w.method_8510(), spec,
                new SafetyPolicy(true, false, false, false, false, false, false, false),
                VanillaProtectionHook.INSTANCE
            );
            sessionRef[0] = session;
            session.begin();
        });
        for (int t = 26; t <= 34; t++) {
            h.method_35951(t, () -> {
                var s = sessionRef[0];
                if (s != null && !s.getState().getStopped()) {
                    s.advance(w.method_8510(), () -> kotlin.Unit.INSTANCE);
                }
            });
        }
        h.method_35951(35, () -> {
            var s = sessionRef[0];
            if (s != null) s.stop(w.method_8510(), Session.STOP_CANCELED);
            h.method_46226(s != null && s.getCanceled(), "session should be marked canceled");
            h.method_46226(zombie.method_6032() == startHp, "canceled waterfall must deal no damage (hp=" + zombie.method_6032() + ")");
            h.method_36036();
        });
    }
}
