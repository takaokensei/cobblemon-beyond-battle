package dev.companions.check;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.PoseType;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.*;
import dev.companions.action.*;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.*;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Isolated GameTest suite for Companions M2 (intermediary namespace, MC 1.21.1 + Cobblemon 1.8.4).
 * Verifies server-authoritative behavior ONLY; never claims visual or audible evaluation.
 */
public class FieldChecks {
    static void floor(class_4516 h, int maxX, int maxZ) {
        for (int i = 0; i < maxX; i++)
            for (int k = 0; k < maxZ; k++)
                h.method_35946(i, 1, k, class_2246.field_10340);
    }

    /** Like the fill command, with the test's own coordinates. */
    static void fill(class_4516 h, int x1, int y1, int z1, int x2, int y2, int z2, net.minecraft.class_2248 block) {
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++)
            h.method_35946(x, y, z, block);
    }

    static net.minecraft.class_2248 block(String id) {
        return net.minecraft.class_7923.field_41175.method_10223(net.minecraft.class_2960.method_60654(id));
    }

    /** Ends whatever the idle mind was doing and keeps it quiet for 50 ticks. */
    static void settle(PokemonEntity a) {
        dev.companions.PartnerMind.INSTANCE.yieldToOrder(a);
        dev.companions.Turn.INSTANCE.forget(a);
    }

    /** What keeps an idle partner from reacting. For failure messages. */
    static String why(class_3222 p, PokemonEntity a) {
        var mind = dev.companions.PartnerMind.INSTANCE;
        return " [ready " + PartnerOrder.Companion.ready(p, a) + ", busy " + a.isBusy() + ", beam " + a.getBeamMode() +
            ", activity " + mind.activity(a) + ", mood " + mind.mood(a) + ", free " + dev.companions.Turn.INSTANCE.free(a) +
            ", walk " + a.method_18868().method_18896(net.minecraft.class_4140.field_18445) + ", ground " + a.method_24828() + ", still " + a.method_5942().method_6357() + ", at " + a.method_19538().method_1020(p.method_19538()) + "]";
    }

    static class_243 at(class_4516 h, double x, double y, double z) {
        var corner = h.method_36052(class_2338.field_10980);
        return new class_243(corner.method_10263() + x, corner.method_10264() + y, corner.method_10260() + z);
    }

    static PokemonEntity spawnPartner(class_4516 h, class_3222 owner, class_243 pos, String spec, List<String> moves) {
        var props = PokemonProperties.Companion.parse(spec);
        props.setMoves(moves);
        var mon = props.create();
        // Some species, such as Eevee, get their moves in a random order. The tests look at the first slot.
        mon.getMoveSet().setMove(0, com.cobblemon.mod.common.api.moves.Moves.INSTANCE.getByName(moves.get(0)).create());
        Cobblemon.INSTANCE.getStorage().getParty(owner).set(0, mon);
        var actor = mon.sendOut(h.method_35943(), pos, null, e -> kotlin.Unit.INSTANCE);
        h.method_46226(actor != null && mon.getEntity() == actor, "partner missing");
        return actor;
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void surfStepsBreaksAndOnlySweepsMonsters(class_4516 h) {
        floor(h, 10, 14);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var origin = h.method_36052(new class_2338(4, 2, 1));
        var start = new class_243(origin.method_10263() + 0.5, origin.method_10264(), origin.method_10260() + 0.5);
        owner.method_5808(start.field_1352 - 1, start.field_1351, start.field_1350 + 2, 0f, 0f);
        var actor = spawnPartner(h, owner, start, "blastoise level=10", List.of("surf"));
        var zombie = h.method_36007(class_1299.field_6051, 4, 2, 3);
        var cow = h.method_36007(class_1299.field_6085, 5, 2, 3);
        var behind = h.method_36007(class_1299.field_6051, 4, 2, 7);
        var health = zombie.method_6032();
        var cowHealth = cow.method_6032();
        var cowSpeed = cow.method_18798();
        var trainerSpeed = owner.method_18798();
        zombie.method_5639(5f);
        h.method_35946(4, 2, 4, class_2246.field_10340);
        for (int y = 2; y <= 4; y++) h.method_35946(4, y, 6, class_2246.field_10340);
        var wave = new SurfRun(actor, start.method_1031(0, 0, 10), 1f);
        boolean climbed = false, descended = false;
        int breaks = 0;
        for (int age = 0; age < 20; age++) {
            if (wave.advance(owner, 0, Defense.INSTANCE.policy(owner), age)) breaks++;
            if (wave.getFront().field_1351 > start.field_1351 + 0.9) climbed = true;
            if (climbed && wave.getFront().field_1351 < start.field_1351 + 0.1) descended = true;
        }
        h.method_46226(climbed && descended && breaks == 1, "wave missed step or broke twice: climbed " + climbed + ", descended " + descended + ", breaks " + breaks + ", front " + wave.getFront().method_1020(start) + ", next " + h.method_35980(new class_2338(4, 1, 8)) + h.method_35980(new class_2338(4, 2, 8)) + h.method_35980(new class_2338(4, 3, 8)));
        h.method_46226(wave.getFront().field_1350 < start.field_1350 + 4.6, "wave crossed wall");
        h.method_46226(zombie.method_6032() < health && !zombie.method_5809() && zombie.method_18798().field_1350 > 0,
            "the wave did not hit, extinguish and push the zombie");
        h.method_46226(behind.method_6032() == health, "hit through wall");
        h.method_46226(cow.method_6032() == cowHealth && cowSpeed.equals(cow.method_18798()) &&
            trainerSpeed.equals(owner.method_18798()), "wave moved a bystander");
        actor.getPokemon().recall();
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void wallBeforeTargetAndAllyObstruct(class_4516 h) {
        var actor = h.method_36007(class_1299.field_6085, 1, 2, 1);
        var start = actor.method_33571();
        var end = start.method_1031(6, 0, 0);
        h.method_35946(6, 3, 1, class_2246.field_10340);
        var target = h.method_36052(new class_2338(6, 3, 1));
        h.method_46226(TargetingKt.clip(actor, start, end).method_17777().equals(target), "Expected marked block");
        h.method_35946(4, 3, 1, class_2246.field_10340);
        var wall = h.method_36052(new class_2338(4, 3, 1));
        h.method_46226(TargetingKt.clip(actor, start, end).method_17777().equals(wall), "Wall must occlude block");
        var blocker = h.method_36007(class_1299.field_6085, 3, 2, 1);
        h.method_46226(TargetingKt.firstBody(actor, start, end, java.util.Set.of()) == blocker, "Blocker expected");
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void orderedPlaybackAndV3Codecs(class_4516 h) {
        var actor = h.method_36007(class_1299.field_6085, 2, 2, 2);
        var buf = new class_9129(io.netty.buffer.Unpooled.buffer(), actor.method_56673());
        try {
            var order = new DirectOrder(12L, OrderPacketKind.TEXT_OR_VOICE_ORDER, "usa lança-chamas", 0.88f, true);
            var orderCodec = DirectOrder.Companion.getCODEC();
            orderCodec.encode(buf, order);
            var decOrder = orderCodec.decode(buf);
            h.method_46226(decOrder.equals(order) && buf.readableBytes() == 0, "order_v4 codec");

            var codec = CastFrame.Companion.getCODEC();
            var action = UUID.randomUUID();
            var primary = new Playback();
            var late = new Playback();
            int flashes = 0;
            Object[][] seq = {
                {Phase.CHARGE, 0, 10, false, false},
                {Phase.FIRE, 0, 18, false, false},
                {Phase.FIRE, 4, 22, true, false},
                {Phase.FIRE, 4, 22, true, false},
                {Phase.FIRE, 2, 20, true, false},
                {Phase.REST, 0, 42, false, false},
                {Phase.DONE, 0, 50, false, true},
                {Phase.FIRE, 5, 51, true, false},
            };
            for (var row : seq) {
                var ph = (Phase) row[0];
                int pa = (int) row[1], ta = (int) row[2];
                boolean ct = (boolean) row[3], stop = (boolean) row[4];
                var sent = new CastFrame(action, 7, actor.method_5667(), "flamethrower", ph, pa, ta, actor.method_33571(), new class_243(0, 0, -1), ct, stop, ct ? 0.75f : 0f);
                codec.encode(buf, sent);
                var msg = codec.decode(buf);
                h.method_46226(sent.equals(msg) && buf.readableBytes() == 0, "cast_v4 codec");
                if (primary.update(msg.getPhase(), msg.getPhaseAge(), msg.getTotalAge(), msg.getCanceled(), msg.getContact())) flashes++;
                if (ta >= 22) h.method_46226(!late.update(msg.getPhase(), msg.getPhaseAge(), msg.getTotalAge(), msg.getCanceled(), msg.getContact()), "late replay");
            }
            h.method_46226(flashes == 1 && primary.getEnded() && late.getEnded(), "expected 1 flash");
            h.method_36036();
        } finally {
            buf.release();
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void offAxis180TurnWithRealAI(class_4516 h) {
        floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215); // SURVIVAL!
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        for (int dy = 2; dy <= 5; dy++) h.method_35946(2, dy, 7, class_2246.field_10340);
        owner.method_5808(x + 2.5, y, z + 1.5, 0f, 0f);
        var actor = spawnPartner(h, owner, new class_243(x + 0.5, y, z + 1.0), "charmeleon level=40", List.of("flamethrower"));
        // Facing 180 deg away from wall with real AI active (NoAI=false).
        actor.method_36456(180f);
        actor.method_5847(180f);
        actor.method_5636(180f);
        var target = TargetingKt.clipBlock(actor, actor.method_33571(), actor.method_33571().method_1031(0, 0, 6.0));
        var level = h.method_35943();
        var wallPos = target.method_17777();
        var wallBefore = level.method_8320(wallPos);
        var hp = actor.method_6032();
        var ownerHp = owner.method_6032();
        int pp = actor.getPokemon().getMoveSet().get(0).getCurrentPp();
        var s = new Session(owner, actor, 0, target, null, 0L, MoveCatalog.INSTANCE.getFLAMETHROWER(), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
        h.method_46226(s.invalid() == null, "unexpected reject: " + s.invalid());
        var emits = new AtomicInteger();
        var fireAligned = new java.util.concurrent.atomic.AtomicBoolean(false);
        s.begin();
        for (int i = 1; i <= 110; i++) {
            final int t = i;
            h.method_35951(t, () -> {
                if (!s.getState().getStopped()) {
                    s.beforeEntityTick();
                    s.advance(t, () -> { emits.incrementAndGet(); return kotlin.Unit.INSTANCE; });
                    if (s.getState().getPhase() == Phase.FIRE) {
                        float yawErr = Math.abs(AimGeometry.INSTANCE.angleDiff(actor.method_5791(), 0f));
                        float bodyErr = Math.abs(AimGeometry.INSTANCE.angleDiff(actor.field_6283, 0f));
                        if (yawErr <= 20f && bodyErr <= 25f) fireAligned.set(true);
                    }
                }
                h.method_46226(level.method_8320(wallPos) == wallBefore, "block changed");
                h.method_46226(!actor.method_5809() && !owner.method_5809(), "fire detected");
                h.method_46226(actor.method_6032() == hp && owner.method_6032() == ownerHp, "health changed");
                h.method_46226(actor.getPokemon().getMoveSet().get(0).getCurrentPp() == pp, "PP changed");
                if (t == 105) {
                    h.method_46226(s.getState().getStopped(), "did not finish by tick 105, phase=" + s.getState().getPhase());
                    h.method_46226(s.getState().getAttempted() && emits.get() == 1, "180-deg turn did not fire cleanly: attempted=" + s.getState().getAttempted() + " emits=" + emits.get());
                    h.method_46226(fireAligned.get(), "head/body were not aligned toward wall during FIRE");
                    h.method_36036();
                }
            });
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 180)
    public void partnerBehindTrainerApproaches(class_4516 h) {
        floor(h, 14, 14);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        for (int dx = 0; dx <= 6; dx++) for (int dy = 2; dy <= 5; dy++) h.method_35946(dx, dy, 10, class_2246.field_10340);
        // Trainer directly between partner and target wall!
        owner.method_5808(x + 0.5, y, z + 3.0, 0f, 0f);
        var actor = spawnPartner(h, owner, new class_243(x + 0.5, y, z + 0.0), "charmeleon level=40", List.of("flamethrower"));
        var wallHit = TargetingKt.clipBlock(owner, owner.method_33571(), owner.method_33571().method_1031(0, 0, 7.5));
        var s = new Session(owner, actor, 0, wallHit, null, 0L, MoveCatalog.INSTANCE.getFLAMETHROWER(), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
        h.method_46226(s.invalid() == null, "behind trainer rejected immediately: " + s.invalid());
        s.begin();
        h.method_46226(s.getState().getPhase() == Phase.APPROACH, "expected APPROACH when trainer blocks line, got " + s.getState().getPhase());
        // Simulate trainer stepping out slightly later OR partner sidestepping with real ticks.
        var emits = new AtomicInteger();
        for (int i = 1; i <= 140; i++) {
            final int t = i;
            h.method_35951(t, () -> {
                if (!s.getState().getStopped()) {
                    s.beforeEntityTick();
                    s.advance(t, () -> { emits.incrementAndGet(); return kotlin.Unit.INSTANCE; });
                }
                if (t == 130) {
                    h.method_46226(s.getState().getStopped() && s.getState().getAttempted() && emits.get() == 1,
                        "approach flow failed: stopped=" + s.getState().getStopped() + " phase=" + s.getState().getPhase() + " attempted=" + s.getState().getAttempted());
                    h.method_36036();
                }
            });
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void parallaxSameBlockFaceAccepted(class_4516 h) {
        floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        for (int dy = 2; dy <= 5; dy++) h.method_35946(4, dy, 7, class_2246.field_10340);
        owner.method_5808(x + 0.5, y, z + 1.5, 0f, 0f);
        var actor = spawnPartner(h, owner, new class_243(x + 4.5, y, z + 1.5), "charmeleon level=40", List.of("flamethrower"));
        var ownerHit = TargetingKt.clipBlock(owner, owner.method_33571(), new class_243(x + 2.5, y + 1.5, z + 6.0));
        var s = new Session(owner, actor, 0, ownerHit, null, 0L, MoveCatalog.INSTANCE.getFLAMETHROWER(), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
        h.method_46226(s.invalid() == null, "parallax rejected: " + s.invalid());
        s.begin();
        h.method_46226(s.getState().getPhase() == Phase.AIM, "expected AIM for unobstructed parallax face");
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void outOfRangeRejected(class_4516 h) {
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        owner.method_5808(x + 0.5, y, z + 10.0, 0f, 0f);
        var actor = spawnPartner(h, owner, new class_243(x + 0.5, y, z + 0.0), "charmeleon level=40", List.of("flamethrower"));
        h.method_35946(2, 3, 21, class_2246.field_10340);
        var farPos = h.method_36052(new class_2338(2, 3, 21));
        var hit = new class_3965(new class_243(farPos.method_10263() + 0.5, farPos.method_10264() + 0.5, farPos.method_10260()), class_2350.field_11043, farPos, false);
        var s = new Session(owner, actor, 0, hit, null, 0L, MoveCatalog.INSTANCE.getFLAMETHROWER(), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
        h.method_46226(s.invalid() != null, "expected rejection beyond approachMaxRange=18");
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void cancelDuringEveryPhase(class_4516 h) {
        floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        for (int dy = 2; dy <= 5; dy++) h.method_35946(2, dy, 7, class_2246.field_10340);
        owner.method_5808(x + 2.5, y, z + 1.5, 0f, 0f);
        var actor = spawnPartner(h, owner, new class_243(x + 0.5, y, z + 1.0), "charmeleon level=40", List.of("flamethrower"));
        actor.method_36456(0f); actor.method_5847(0f); actor.method_5636(0f);
        var target = TargetingKt.clipBlock(actor, actor.method_33571(), actor.method_33571().method_1031(0, 0, 6.0));
        // Cancel during AIM, CHARGE, FIRE(before contact), and FIRE(after contact).
        for (int stopTick : new int[]{1, 6, 10, 20}) {
            var s = new Session(owner, actor, 0, target, null, 0L, MoveCatalog.INSTANCE.getFLAMETHROWER(), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
            s.begin();
            for (long t = 1; t <= stopTick; t++) s.advance(t, () -> kotlin.Unit.INSTANCE);
            s.stop(stopTick, "cancelado");
            h.method_46226(s.getState().getStopped(), "not stopped at " + stopTick);
            if (stopTick < 15) h.method_46226(!s.getState().getAttempted(), "contact happened before cancel at " + stopTick);
        }
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void entitySurvivalDryRunAndGuards(class_4516 h) {
        floor(h, 12, 12);
        var owner = h.method_51891();
        var otherPlayer = h.method_51891();
        owner.method_7336(class_1934.field_9215); // SURVIVAL!
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        owner.method_5808(x + 2.5, y, z + 1.5, 0f, 0f);
        var actor = spawnPartner(h, owner, new class_243(x + 0.5, y, z + 1.0), "charmeleon level=40", List.of("flamethrower"));
        var otherMon = spawnPartner(h, otherPlayer, new class_243(x + 5.0, y, z + 3.0), "charmeleon level=40", List.of("flamethrower"));
        // Verify PvP and other-player-pet guards.
        h.method_46226(Targeting.INSTANCE.checkEntitySafety(owner, actor, otherPlayer, SafetyPolicy.Companion.getSAFE_DEFAULT()) == EntityCheckResult.DENY_PVP_DISABLED, "PvP guard missing");
        h.method_46226(Targeting.INSTANCE.checkEntitySafety(owner, actor, otherMon, SafetyPolicy.Companion.getSAFE_DEFAULT()) == EntityCheckResult.DENY_OTHER_PLAYER_PET, "other pet guard missing");
        otherMon.getPokemon().recall();

        // Now dry-run against a Zombie in Survival.
        var zombie = h.method_36007(class_1299.field_6051, 2, 2, 6);
        zombie.method_5977(true);
        var zHp = zombie.method_6032();
        var actorHp = actor.method_6032();
        int pp = actor.getPokemon().getMoveSet().get(0).getCurrentPp();
        var s = new Session(owner, actor, 0, null, zombie, 0L, MoveCatalog.INSTANCE.getFLAMETHROWER(), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
        s.begin();
        for (long t = 1; t <= 80; t++) {
            if (!s.getState().getStopped()) {
                s.beforeEntityTick();
                s.advance(t, () -> kotlin.Unit.INSTANCE);
            }
        }
        h.method_46226(s.getState().getStopped() && s.getState().getAttempted(), "entity dry-run did not complete");
        h.method_46226(zombie.method_6032() == zHp && !zombie.method_5809(), "zombie took damage or fire");
        h.method_46226(actor.method_6032() == actorHp && actor.getPokemon().getMoveSet().get(0).getCurrentPp() == pp, "partner HP/PP changed");
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void hyperBeamHitsOnlyTheMonsterAtTick32(class_4516 h) {
        floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(3, 2, 2));
        var origin = new class_243(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5);
        owner.method_5808(origin.field_1352 + 3, origin.field_1351, origin.field_1350, 0f, 0f);
        var actor = spawnPartner(h, owner, origin, "dragonite level=55", List.of("hyperbeam"));
        var zombie = h.method_36007(class_1299.field_6051, 3, 2, 7);
        zombie.method_5977(true);
        var cow = h.method_36007(class_1299.field_6085, 6, 2, 6);
        var move = actor.getPokemon().getMoveSet().get(0);
        int pp = move.getCurrentPp();
        float hp = zombie.method_6032();
        var defense = Defense.INSTANCE;
        for (class_1309 protectedTarget : List.<class_1309>of(owner, actor, cow)) {
            float before = protectedTarget.method_6032();
            h.method_46226(defense.hit(owner, actor, 0, protectedTarget, 1f) == null &&
                protectedTarget.method_6032() == before, "Hyper Beam hurt a protected target");
        }
        var session = new Session(owner, actor, 0, null, zombie, 0L, MoveCatalog.INSTANCE.getHYPER_BEAM(), defense.policy(owner), VanillaProtectionHook.INSTANCE);
        session.begin();
        int contact = -1;
        for (int tick = 1; tick <= 110 && !session.getState().getStopped(); tick++) {
            session.beforeEntityTick();
            session.advance(tick, () -> kotlin.Unit.INSTANCE);
            if (contact < 0 && zombie.method_6032() < hp) contact = session.getState().castAge(tick);
        }
        h.method_46226(contact == 32 && session.getState().getStopped(), "Hyper Beam contact tick " + contact + ", " + session.getState().getPhase() + " stopped " + session.getState().getStopped() + ", " + session.invalid());
        h.method_46226(move.getCurrentPp() == pp && !zombie.method_5809(), "Hyper Beam consumed PP or lit a fire");
        actor.getPokemon().recall();
        h.method_36036();
    }

    /** A tap casts as before. A hold waits, grows to the limit and lets go by itself. Cancel works during the wait. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 40)
    public void holdingTheKeyChargesTheMove(class_4516 h) {
        floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        owner.method_5808(x + 2.5, y, z + 1.5, 0f, 0f);
        var actor = spawnPartner(h, owner, new class_243(x + 0.5, y, z + 1.0), "charmeleon level=40", List.of("flamethrower"));
        var zombie = h.method_36007(class_1299.field_6051, 2, 2, 6);
        zombie.method_5977(true);
        float[] power = new float[4];
        int[] start = new int[4];
        // Row 0 taps, 1 holds for 40 ticks, 2 never lets go and 3 cancels while it holds.
        for (int row = 0; row < 4; row++) {
            var s = new Session(owner, actor, 0, null, zombie, 0L, MoveCatalog.INSTANCE.getFLAMETHROWER(), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
            s.begin();
            if (row > 0) s.hold();
            for (int t = 1; t <= 260 && !s.getState().getStopped(); t++) {
                if (row == 1 && t == 60) s.release();
                if (row == 3 && t == 50) s.stop(t, "cancelado");
                s.beforeEntityTick();
                s.advance(t, () -> kotlin.Unit.INSTANCE);
                if (start[row] == 0 && s.getState().getPhase() == Phase.CHARGE) start[row] = t;
            }
            power[row] = s.getPower();
            h.method_46226(s.getState().getAttempted() == (row != 3), "wrong end of hold " + row);
            h.method_46226(s.getState().getStopped(), "hold " + row + " never ended");
        }
        h.method_46226(power[0] == 0f, "a tap charged " + power[0]);
        h.method_46226(power[1] > 0.3f && power[2] == 1f, "power " + power[1] + " " + power[2]);
        h.method_46226(start[1] >= 60 && start[2] > start[1] && start[2] <= 160 && start[3] == 0, "starts " + java.util.Arrays.toString(start));
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void gatherCutDryRunAndFireWoodDenied(class_4516 h) {
        floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        h.method_35946(2, 2, 5, class_2246.field_10431); // OAK_LOG
        var logPos = h.method_36052(new class_2338(2, 2, 5));
        var logBefore = h.method_35943().method_8320(logPos);
        // Fire must NEVER be approved for gathering wood.
        h.method_46226(
            SafetyPolicy.Companion.getSAFE_DEFAULT().isGatherAllowed(MoveCatalog.INSTANCE.getFLAMETHROWER(), ResourceKind.WOOD) == GatherCheckResult.DENY_FIRE_FOR_WOOD,
            "Flamethrower must be denied for wood gathering"
        );
        var actor = spawnPartner(h, owner, new class_243(x + 0.5, y, z + 2.5), "charmeleon level=40", List.of("slash"));
        var slashMove = com.cobblemon.mod.common.api.moves.Moves.INSTANCE.getByName("slash");
        if (slashMove != null) actor.getPokemon().getMoveSet().setMove(0, slashMove.create());
        int cutSlot = -1;
        for (int i = 0; i < 4; i++) {
            var m = actor.getPokemon().getMoveSet().get(i);
            if (m != null && MoveCatalog.INSTANCE.getCUT().getCobblemonMoveNames().contains(m.getName())) {
                cutSlot = i;
                break;
            }
        }
        h.method_46226(cutSlot >= 0, "slash move missing from partner moveset");
        owner.method_5808(x + 2.5, y, z + 2.5, 0f, 0f);
        var hit = new class_3965(new class_243(logPos.method_10263() + 0.5, logPos.method_10264() + 0.5, logPos.method_10260()), class_2350.field_11043, logPos, false);
        var s = new Session(owner, actor, cutSlot, hit, null, 0L, MoveCatalog.INSTANCE.getCUT(), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
        h.method_46226(s.invalid() == null, "cut dry-run rejected: " + s.invalid());
        s.begin();
        for (int i = 1; i <= 140; i++) {
            final int t = i;
            h.method_35951(t, () -> {
                if (!s.getState().getStopped()) {
                    s.beforeEntityTick();
                    s.advance(t, () -> kotlin.Unit.INSTANCE);
                }
                h.method_46226(h.method_35943().method_8320(logPos) == logBefore, "log block was mutated in safe mode");
                if (t == 135) {
                    h.method_46226(s.getState().getStopped() && s.getState().getAttempted(), "cut dry-run did not complete");
                    h.method_36036();
                }
            });
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void brigadierCommandsWorkInSurvival(class_4516 h) throws Exception {
        floor(h, 10, 10);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        for (int dy = 2; dy <= 5; dy++) h.method_35946(2, dy, 6, class_2246.field_10340);
        owner.method_5808(x + 0.5, y, z + 0.5, 0f, 0f);
        spawnPartner(h, owner, new class_243(x + 2.0, y, z + 1.0), "charmeleon level=40", List.of("flamethrower"));
        // Verify Brigadier parser accepts M2 commands cleanly.
        var dispatcher = h.method_35943().method_8503().method_3734().method_9235();
        var src = owner.method_5671();
        h.method_46226(dispatcher.execute("companions status", src) == 1, "status command");
        h.method_46226(dispatcher.execute("companions partner", src) == 1, "partner command");
        var names = new java.util.TreeSet<String>();
        for (var node : dispatcher.getRoot().getChild("companions").getChildren()) {
            names.add(node.getName());
            for (var option : node.getChildren()) names.add(node.getName() + " " + option.getName());
        }
        h.method_46226(names.equals(new java.util.TreeSet<>(java.util.List.of("debug", "debug range", "debug test",
            "defense", "defense allow", "defense deny", "defense off", "defense on", "dig", "dig cancel", "lift", "lift cancel", "order", "order phrase", "partner", "status", "stop",
            "work", "work allow", "work deny", "work off", "work on"))), "commands are only in English: " + names);
        h.method_46226(dispatcher.execute("companions order Charmeleon, não dispare lança-chamas", src) == 1, "negated move");
        h.method_46226(dispatcher.execute("companions order não colete madeira", src) == 1, "negated gathering");
        h.method_46226(dispatcher.execute("companions stop", src) == 1, "parar command");
        h.method_36036();
    }

    private record Kitchen(class_4516 h, class_3222 trainer, PokemonEntity cook, class_1542 beef) {
        dev.companions.work.FieldPlan plan() {
            return dev.companions.work.FieldPlan.Companion.make(trainer, List.of(cook), false);
        }

        void checkSteak(int nutrition) {
            var plan = plan();
            h.method_46226(plan instanceof dev.companions.work.FieldPlan.Ready ready
                && ready.getWork().apply() == 3, "expected three servings");
            var cooked = h.method_35943().method_8390(class_1542.class, beef.method_5829().method_1014(1),
                item -> item.method_6983().method_31574(class_1802.field_8176));
            h.method_46226(!beef.method_5805() && cooked.size() == 1, "expected one cooked stack and no raw beef");
            var stack = cooked.getFirst().method_6983();
            h.method_46226(stack.method_7947() == 3 && stack.method_57824(class_9334.field_50075).comp_2491() == nutrition,
                "wrong steak count or nutrition");
            h.method_36036();
        }
    }

    private static Kitchen kitchen(class_4516 h, String species) {
        floor(h, 9, 10);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215);
        var at = h.method_36052(new class_2338(4, 2, 1));
        trainer.method_5808(at.method_10263() + 0.5, at.method_10264(), at.method_10260() + 0.5, 0f, 15f);
        h.method_35946(4, 2, 6, class_2246.field_17350); // lit campfire
        var cook = spawnPartner(h, trainer, trainer.method_19538().method_1031(2, 0, 2), species, List.of("tackle"));
        var pos = trainer.method_19538().method_1031(1, 0.1, 5);
        var beef = new class_1542(h.method_35943(), pos.field_1352, pos.field_1351, pos.field_1350,
            new class_1799(class_1802.field_8046, 3), 0, 0, 0);
        h.method_46226(h.method_35943().method_8649(beef), "missing raw beef");
        return new Kitchen(h, trainer, cook, beef);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void normalCooksPlainSteak(class_4516 h) {
        kitchen(h, "eevee level=10").checkSteak(8);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void strongCookImprovesTheSameSteak(class_4516 h) {
        kitchen(h, "ursaring level=95").checkSteak(10);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void noMealWithoutHeatOrPermission(class_4516 h) {
        var k = kitchen(h, "eevee level=10");
        var plan = k.plan();
        h.method_46226(plan instanceof dev.companions.work.FieldPlan.Ready, "not ready at a lit fire");
        k.beef.method_48349(UUID.randomUUID());
        var work = ((dev.companions.work.FieldPlan.Ready) plan).getWork();
        h.method_46226(work.apply() == 0 && work.getDenied(), "cooked a reserved stack");
        k.beef.method_48349(k.trainer.method_5667());
        var cold = class_2246.field_17350.method_9564().method_11657(class_2741.field_12548, false);
        h.method_35943().method_8501(h.method_36052(new class_2338(4, 2, 6)), cold);
        h.method_46226(work.apply() == 0 && k.plan() instanceof dev.companions.work.FieldPlan.Refused,
            "cooked at an extinguished fire");
        h.method_46226(k.beef.method_5805() && k.beef.method_6983().method_7947() == 3, "lost ingredients");
        h.method_36036();
    }

    private enum Trip {
        HOME, FULL, SURVIVAL_FULL, PARTIAL, CREATIVE_PARTIAL, CANCEL, RECALL,
        DEATH, PARTNER_DEATH, DISCONNECT, TAKEN, RESTRICTED
    }

    static int order(class_3222 owner, String phrase) {
        try {
            return owner.method_51469().method_8503().method_3734().method_9235()
                .execute("companions order " + phrase, owner.method_5671());
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    private static class_1542 drop(class_4516 h, class_243 pos, int count) {
        var item = new class_1542(h.method_35943(), pos.field_1352, pos.field_1351, pos.field_1350,
            new class_1799(class_1802.field_8477, count), 0, 0, 0);
        item.method_6975();
        h.method_46226(h.method_35943().method_8649(item), "drop missing");
        return item;
    }

    private static int diamonds(class_3222 player) {
        return player.method_31548().method_18861(class_1802.field_8477);
    }

    /** A path that starts on the block of a trainer who stands still made the partner push against them until it gave up. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 200)
    public void fetchesWhileTouchingTheTrainer(class_4516 h) {
        floor(h, 10, 11);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        double x = o.method_10263() + 0.5, y = o.method_10264(), z = o.method_10260() + 0.5;
        p.method_5808(x, y, z, 0f, 15f);
        var actor = spawnPartner(h, p, new class_243(x + 1, y, z + 1), "bulbasaur level=80", List.of("tackle"));
        h.method_35951(30, () -> {
            actor.method_5808(x + 0.6, y, z, 0f, 0f);
            p.method_5808(x, y, z, 0f, 15f);
            drop(h, new class_243(x, y + 0.05, z + 6), 7);
            h.method_46226(order(p, "busca") == 1, "order refused");
        });
        h.method_36018(() -> h.method_46226(diamonds(p) == 7, "stuck against the trainer"));
    }

    private static void trip(class_4516 h, Trip scenario) {
        floor(h, 10, 11);
        var p = h.method_51891();
        boolean creative = scenario == Trip.FULL || scenario == Trip.CREATIVE_PARTIAL;
        boolean partial = scenario == Trip.PARTIAL || scenario == Trip.CREATIVE_PARTIAL;
        boolean noRoom = creative || partial || scenario == Trip.SURVIVAL_FULL;
        p.method_7336(creative ? class_1934.field_9220 : class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        double x = o.method_10263() + 0.5, y = o.method_10264(), z = o.method_10260() + 0.5;
        p.method_5808(x, y, z, 0f, 15f);
        var actor = spawnPartner(h, p, new class_243(x + 1, y, z + 1), "eevee level=20", List.of("tackle"));
        var other = scenario == Trip.TAKEN || scenario == Trip.RESTRICTED || scenario == Trip.HOME
            ? h.method_51891() : null;
        if (other != null) {
            other.method_7336(class_1934.field_9215);
            other.method_5808(x - 3, y, z, 0f, 0f);
        }
        var lane = new class_238(x - 3, y - 1, z - 1, x + 3, y + 5, z + 8);
        class State {
            class_1542 item, second;
            boolean seen, seenSecond;

            void checkTotal() {
                int ground = h.method_35943().method_18467(class_1542.class, lane).stream()
                    .filter(d -> !d.method_31481() && d.method_6983().method_7909() == class_1802.field_8477)
                    .mapToInt(d -> d.method_6983().method_7947()).sum();
                int total = ground + diamonds(p) + (other == null ? 0 : diamonds(other));
                int expected = (partial ? 62 : 0) + (scenario == Trip.HOME ? 10 : 7);
                h.method_46226(total == expected, scenario + " expected " + expected + " diamonds, got " + total);
            }
        }
        var state = new State();
        h.method_35951(30, () -> {
            boolean walkOut = scenario == Trip.HOME || scenario == Trip.TAKEN;
            actor.method_5808(x + 0.5, y, z + (walkOut ? 1 : 6), 0f, 0f);
            p.method_5808(x, y, z, 0f, 15f);
            var item = state.item = drop(h, new class_243(x, y + 0.05, z + 6), 7);
            state.second = scenario == Trip.HOME ? drop(h, new class_243(x + 2, y + 0.05, z + 6), 3) : null;
            if (scenario == Trip.RESTRICTED) item.method_48349(other.method_5667());
            if (scenario == Trip.HOME) item.method_48349(p.method_5667());
            if (noRoom) {
                for (int i = 0; i < 36; i++)
                    p.method_31548().method_5447(i, new class_1799(class_1802.field_20391, 64));
                if (partial)
                    p.method_31548().method_5447(0, new class_1799(class_1802.field_8477, 62));
            }
            int result = order(p, "busca");
            if (scenario == Trip.RESTRICTED) {
                state.checkTotal();
                h.method_46226(result == 0, "accepted another player's drop");
                item.method_5694(p);
                h.method_46226(!item.method_31481() && diamonds(p) == 0, "owner restriction lost");
                item.method_5694(other);
                h.method_46226(item.method_31481() && diamonds(other) == 7, "rightful owner cannot collect");
                state.checkTotal();
                h.method_36036();
                return;
            }
            h.method_46226(result == 1, "fetch rejected " + scenario);
            if (scenario == Trip.TAKEN) item.method_5694(other);
        });
        // Register up front. GameTestInfo iterates the schedule while running each callback.
        for (int i = 31; i <= 290; i++) {
            final int tick = i;
            h.method_35951(tick, () -> {
                state.checkTotal();
                var item = state.item;
                var cargo = (CarriedDrop) item;
                if (scenario == Trip.TAKEN && tick == 80) {
                    h.method_46226(item.method_31481() && diamonds(other) == 7 && diamonds(p) == 0,
                        "another player's pickup was replayed");
                    h.method_36036();
                    return;
                }
                if (cargo.companionsCarried() && !state.seen) {
                    state.seen = true;
                    h.method_46226(item.method_5740() && actor.method_5739(p) > 3 && item.method_23318() > actor.method_23318(),
                        "pickup did not happen above partner at the drop");
                    switch (scenario) {
                        case CANCEL -> order(p, "para");
                        case RECALL -> actor.getPokemon().recall();
                        case DEATH -> p.method_6033(0f);
                        case PARTNER_DEATH -> actor.method_6033(0f);
                        case DISCONNECT -> p.field_13987.method_10839(new class_9812(class_2561.method_43470("test")));
                        case HOME -> {
                            var data = item.method_5647(new class_2487());
                            h.method_46226(!data.method_10577("NoGravity") && data.method_10568("PickupDelay") == 0
                                && p.method_5667().equals(data.method_25926("Owner")), "saved temporary carry state");
                            item.method_5694(other);
                            h.method_46226(diamonds(other) == 0, "cargo stolen");
                        }
                        default -> {}
                    }
                }
                if (scenario == Trip.HOME && !state.seenSecond && ((CarriedDrop) state.second).companionsCarried()) {
                    state.seenSecond = true;
                    h.method_46226(state.seen && item.method_31481() && diamonds(p) == 7, "overlapping trips");
                    state.second.method_5694(other); // Even an unrestricted stack is protected in transit.
                    h.method_46226(diamonds(other) == 0, "second cargo stolen");
                }
                if (scenario == Trip.HOME && item.method_31481() && state.second.method_31481()) {
                    h.method_46226(state.seenSecond && diamonds(p) == 10 && actor.method_5739(p) < 3, "wrong delivery");
                    h.method_36036();
                    return;
                }
                if (scenario != Trip.HOME && state.seen && !cargo.companionsCarried()) {
                    if (creative) {
                        item.method_6975();
                        item.method_5694(p); // Creative must not consume the rejected stack on contact.
                    }
                    state.checkTotal();
                    int expected = partial ? 62 : 0;
                    h.method_46226(!item.method_5740() && !item.method_31481() && item.method_6983().method_7947() == 7 &&
                        diamonds(p) == expected, "lost or duplicated stack in " + scenario);
                    if (noRoom)
                        h.method_46226(actor.method_5739(p) < 3, "failed to return to full trainer");
                    h.method_36036();
                    return;
                }
                if (tick == 290) h.method_46226(false, scenario + " stuck, carried=" + state.seen
                    + " actor distance=" + actor.method_5739(p) + " received=" + diamonds(p));
            });
        }
    }

    private static int anchors(class_4516 h, class_243 near) {
        int found = 0;
        for (var e : h.method_35943().method_27909())
            if (e instanceof EffectAnchor && e.method_19538().method_1022(near) < 3) {
                h.method_46226(!e.method_31746(), "the hidden target would be saved with the world");
                found++;
            }
        return found;
    }

    /** Runs one official move against a wall. The hidden target must exist during the cast and never outlive it. */
    private static void official(class_4516 h, String species, String move, boolean cancel) {
        floor(h, 12, 12);
        var owner = h.method_51891();
        owner.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(2, 2, 1));
        int x = o.method_10263(), y = o.method_10264(), z = o.method_10260();
        for (int dy = 2; dy <= 5; dy++) h.method_35946(2, dy, 7, class_2246.field_10340);
        owner.method_5808(x + 3.5, y, z + 1.5, 0f, 0f);
        var actor = spawnPartner(h, owner, new class_243(x + 0.5, y, z + 1.0), species + " level=40", List.of(move));
        var target = TargetingKt.clipBlock(actor, actor.method_33571(), actor.method_33571().method_1031(0, 0, 6.0));
        var level = h.method_35943();
        var before = level.method_8320(target.method_17777());
        var hp = actor.method_6032();
        int pp = actor.getPokemon().getMoveSet().get(0).getCurrentPp();
        var s = new Session(owner, actor, 0, target, null, 0L, MoveCatalog.INSTANCE.get(move), SafetyPolicy.Companion.getSAFE_DEFAULT(), VanillaProtectionHook.INSTANCE);
        h.method_46226(s.invalid() == null, "rejected: " + s.invalid());
        s.begin();
        int[] charged = {-1}, most = {0};
        for (int i = 1; i <= 230; i++) {
            final int t = i;
            h.method_35951(t, () -> {
                if (!s.getState().getStopped()) {
                    s.beforeEntityTick();
                    s.advance(t, () -> kotlin.Unit.INSTANCE);
                }
                if (charged[0] < 0 && s.getState().getPhase() == Phase.CHARGE) charged[0] = t;
                if (charged[0] >= 0 && t == charged[0] + 5) {
                    h.method_46226(anchors(h, target.method_17784()) == 1, "hidden targets during the cast: " + anchors(h, target.method_17784()));
                    if (cancel) s.stop(t, "cancelado");
                }
                most[0] = Math.max(most[0], anchors(h, target.method_17784()));
                if (cancel && charged[0] >= 0 && t == charged[0] + 7)
                    h.method_46226(anchors(h, target.method_17784()) == 0, "hidden target survived the cancel");
                h.method_46226(level.method_8320(target.method_17777()) == before, "block changed");
                h.method_46226(actor.method_6032() == hp && actor.getPokemon().getMoveSet().get(0).getCurrentPp() == pp, "health or PP changed");
                if (t == 225) {
                    h.method_46226(charged[0] > 0 && s.getState().getStopped() && s.getState().getAttempted() == !cancel,
                        "cast ended wrong: charge=" + charged[0] + " phase=" + s.getState().getPhase());
                    h.method_46226(most[0] == 1 && anchors(h, target.method_17784()) == 0, "hidden target left behind");
                    h.method_36036();
                }
            });
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 240)
    public void officialMoveCleansUp(class_4516 h) { official(h, "pikachu", "thunderbolt", false); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 240)
    public void contactMoveWalksUpFirst(class_4516 h) { official(h, "eevee", "quickattack", false); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 240)
    public void officialMoveCancels(class_4516 h) { official(h, "gastly", "shadowball", true); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void everyOfficialMoveHasAnEffect(class_4516 h) {
        var owner = h.method_51891();
        var o = h.method_36052(new class_2338(2, 2, 1));
        var actor = spawnPartner(h, owner, class_243.method_24953(o), "eevee level=40", List.of("tackle"));
        var bad = new java.util.ArrayList<String>();
        for (var spec : OfficialMoveCatalog.INSTANCE.getSpecs()) {
            var effect = OfficialEffect.Companion.load(actor, null, spec);
            if (effect == null) { bad.add(spec.getId() + " missing"); continue; }
            var timed = effect.getSpec();
            System.out.println("OFFICIAL " + spec.getId() + " impact=" + timed.getChargeTicks() + " end=" + timed.getCastDurationTicks());
            if (timed.getChargeTicks() < 1 || timed.getChargeTicks() > 80 || timed.getCastDurationTicks() > 160)
                bad.add(spec.getId() + " impact=" + timed.getChargeTicks() + " end=" + timed.getCastDurationTicks());
        }
        h.method_46226(bad.isEmpty(), "bad effects: " + bad);
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchHome(class_4516 h) { trip(h, Trip.HOME); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchFull(class_4516 h) { trip(h, Trip.FULL); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchSurvivalFull(class_4516 h) { trip(h, Trip.SURVIVAL_FULL); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchPartial(class_4516 h) { trip(h, Trip.PARTIAL); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchCreativePartial(class_4516 h) { trip(h, Trip.CREATIVE_PARTIAL); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchCancel(class_4516 h) { trip(h, Trip.CANCEL); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchRecall(class_4516 h) { trip(h, Trip.RECALL); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchDeath(class_4516 h) { trip(h, Trip.DEATH); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchPartnerDeath(class_4516 h) { trip(h, Trip.PARTNER_DEATH); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchDisconnect(class_4516 h) { trip(h, Trip.DISCONNECT); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchTaken(class_4516 h) { trip(h, Trip.TAKEN); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 320)
    public void fetchRestricted(class_4516 h) { trip(h, Trip.RESTRICTED); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 445)
    public void stayComeAndFollow(class_4516 h) {
        floor(h, 10, 11);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(3, 2, 1));
        double x = o.method_10263() + 0.5, y = o.method_10264(), z = o.method_10260() + 0.5;
        p.method_5808(x, y, z, 0f, 0f);
        var a = spawnPartner(h, p, new class_243(x, y, z + 6), "eevee level=20", List.of("tackle"));
        h.method_35951(30, () -> {
            a.method_5808(x, y, z + 6, 0f, 0f);
            h.method_46226(order(p, "fica") == 1, "stay rejected");
        });
        h.method_35951(60, () -> {
            h.method_46226(a.method_5649(x, y, z + 6) < 2.25, "wandered during stay");
            h.method_46226(order(p, "vem") == 1, "come rejected");
        });
        h.method_35951(150, () -> {
            h.method_46226(a.method_5739(p) < 3, "did not come");
            h.method_46226(order(p, "segue") == 1, "follow rejected");
            p.method_5808(x, y, z + 7, 0f, 0f);
        });
        h.method_35951(250, () -> {
            h.method_46226(a.method_5739(p) < 3.5, "did not follow moving trainer");
            h.method_46226(order(p, "para") == 1, "stop rejected");
            // Keep both sight lines inside the eight-block test enclosure, clear of its barrier.
            p.method_5808(x, y, z + 3, -90f, 0f);
            p.method_5847(-90f); // pick() uses view yaw. A mock trainer has no client to sync it.
            a.method_5808(x, y, z + 4, 0f, 0f);
            h.method_46226(order(p, "segue") == 1, "follow at rest rejected");
        });
        h.method_35951(285, () -> {
            h.method_46226(Math.abs(AimGeometry.INSTANCE.angleDiff(a.method_5791(), -90f)) < 30, "ignored trainer gaze");
            h.method_46226(order(p, "para") == 1, "stop at rest rejected");
            h.method_46226(order(p, "fica") == 1, "stay after follow rejected");
            p.method_36456(90f);
            p.method_5847(90f);
        });
        h.method_35951(320, () -> {
            h.method_46226(Math.abs(AimGeometry.INSTANCE.angleDiff(a.method_5791(), 90f)) < 30, "stay ignored turn");
            h.method_46226(order(p, "para") == 1, "stop while looking rejected");
            h.method_46226(order(p, "fica") == 1, "second stay rejected");
        });
        // Wait past the visual nap. Neither the sleep status nor the server pose should change.
        h.method_35951(410, () -> {
            h.method_46226(!a.method_6113() && a.getCurrentPoseType() != PoseType.SLEEP, "server put partner to sleep");
            h.method_46226(order(p, "para") == 1, "could not cancel a resting partner");
            h.method_46226(order(p, "segue") == 1, "partner stayed asleep after cancel");
            h.method_46226(order(p, "para") == 1, "follow after nap did not stop");
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "hold_flying_1", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void airborneFlyerStaysUpWhileHoldingAndRestoresGravity(class_4516 h) {
        floor(h, 12, 12);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(3, 2, 1));
        double x = o.method_10263() + 0.5, y = o.method_10264(), z = o.method_10260() + 0.5;
        p.method_5808(x, y, z, 0f, 0f);
        var target = h.method_36052(new class_2338(3, 4, 8));
        h.method_35946(3, 4, 8, class_2246.field_10340);
        var bird = spawnPartner(h, p, new class_243(x, y + 3.0, z + 3.0), "moltres level=50", List.of("flamethrower"));
        h.method_35951(25, () -> {
            double startY = y + 3.0;
            bird.method_5808(x, startY, z + 3.0, 0f, 0f);
            bird.method_24830(false);
            bird.method_5875(false);
            bird.method_18800(0.0, 0.0, 0.0);
            var hit = new class_3965(class_243.method_24953(target), class_2350.field_11043, target, false);
            var session = new dev.companions.Session(
                p, bird, 0, hit, null, h.method_35943().method_8510(),
                dev.companions.action.MoveCatalog.INSTANCE.getFLAMETHROWER(),
                dev.companions.action.SafetyPolicy.Companion.getSAFE_DEFAULT(),
                dev.companions.action.VanillaProtectionHook.INSTANCE);
            session.begin();
            session.hold();
            session.beforeEntityTick();
            h.method_46226(bird.method_5740(), "airborne Moltres did not enable NoGravity while holding");
            h.method_46226(bird.method_23318() >= startY - 0.1, "airborne Moltres dropped before charging");
            session.stop(h.method_35943().method_8510() + 1, dev.companions.Session.STOP_CANCELED);
            h.method_46226(!bird.method_5740(), "NoGravity was not restored after stop");
            bird.getPokemon().recall();
            h.method_36036();
        });
    }
}
