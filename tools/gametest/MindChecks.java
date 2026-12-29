package dev.companions.check;

import dev.companions.life.DeepDark;
import dev.companions.life.PartnerSharedFind;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.CobblemonActivities;
import com.cobblemon.mod.common.CobblemonMemories;
import com.cobblemon.mod.common.api.pokemon.status.Statuses;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.*;
import dev.companions.work.FieldSwitch;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class MindChecks {
    private static final PartnerMind mind = PartnerMind.INSTANCE;

    private static class_3222 trainer(class_4516 h) {
        FieldChecks.floor(h, 9, 10);
        var p = h.method_51891();
        p.method_7336(class_1934.field_9215);
        var o = h.method_36052(new class_2338(4, 2, 1));
        p.method_5808(o.method_10263() + 0.5, o.method_10264(), o.method_10260() + 0.5, 0f, 0f);
        return p;
    }

    private static PokemonEntity partner(class_4516 h, class_3222 p, int slot, String nature, double dx) {
        var mon = PokemonProperties.Companion.parse("pikachu level=30 nature=" + nature).create();
        mon.setFriendship(70, false);
        Cobblemon.INSTANCE.getStorage().getParty(p).set(slot, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(dx, 0, 3.4), null, e -> kotlin.Unit.INSTANCE);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 130)
    public void sculkPauseEndsAndRestoresPartner(class_4516 h) {
        var p = trainer(h);
        FieldChecks.fill(h, 3, 1, 3, 6, 1, 6, FieldChecks.block("sculk"));
        var a = partner(h, p, 0, "hardy", 0);
        boolean[] started = {false};
        for (int tick = 1; tick <= 110; tick++) {
            h.method_35951(tick, () -> {
                if (DeepDark.INSTANCE.isActive(a)) started[0] = true;
            });
        }
        h.method_35951(120, () -> {
            h.method_46226(started[0], "idle partner never reacted to sculk");
            h.method_46226(!DeepDark.INSTANCE.isActive(a), "sculk pause did not end");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void sculkPauseYieldsToTrainerOrder(class_4516 h) {
        var p = trainer(h);
        FieldChecks.fill(h, 3, 1, 3, 6, 1, 6, FieldChecks.block("sculk"));
        var a = partner(h, p, 0, "hardy", 0);
        boolean[] ordered = {false};
        for (int tick = 1; tick <= 80; tick++) {
            h.method_35951(tick, () -> {
                if (!ordered[0] && DeepDark.INSTANCE.isActive(a)) {
                    ordered[0] = true;
                    h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order was refused during sculk pause");
                    h.method_46226(!DeepDark.INSTANCE.isActive(a), "sculk pause ignored the trainer order");
                }
            });
        }
        h.method_35951(90, () -> {
            h.method_46226(ordered[0], "idle partner never reacted to sculk");
            h.method_46226(FieldChecks.order(p, "para") == 1, "stop order was refused");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 90)
    public void partnerNoticesLongDropAndObeysOrder(class_4516 h) {
        var p = trainer(h);
        for (int x = 3; x <= 5; x++) for (int z = 3; z <= 4; z++)
            h.method_35946(x, 5, z, class_2246.field_10340);
        var mon = PokemonProperties.Companion.parse("pikachu level=30 nature=hardy").create();
        mon.setFriendship(70, false);
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        var startZ = p.method_23321() + 3.4;
        var a = mon.sendOut(h.method_35943(), p.method_19538().method_1031(0, 4, 3.4), null,
            e -> kotlin.Unit.INSTANCE);
        h.method_35951(35, () -> {
            h.method_46226(EdgeAwareness.INSTANCE.isReacting(a), "partner ignored a four-block drop");
            h.method_46226(a.method_23321() < startZ - 0.05, "partner did not step away from the ledge");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order was refused");
        });
        h.method_35951(70, () -> {
            h.method_46226(!EdgeAwareness.INSTANCE.isReacting(a), "edge gesture did not end");
            h.method_46226(FieldChecks.order(p, "para") == 1, "stop order was refused");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 115)
    public void nearbyPartnersTakeDifferentTurns(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "naive", 1.65);
        var b = partner(h, p, 1, "relaxed", -1.65);
        var turns = Turn.INSTANCE;
        h.method_46226(turns.take(a, 10, Gesture.CURIOUS), "first gesture rejected");
        h.method_46226(!turns.take(b, 10, Gesture.CURIOUS), "simultaneous echo");
        h.method_46226(turns.take(b, 10, Gesture.HAPPY), "unrelated gesture suppressed");
        h.method_35951(15, () -> {
            h.method_46226(turns.free(a) && !turns.take(a, 10, Gesture.SHAKE), "missing quiet period");
            turns.hold(a, 5);
            h.method_46226(!turns.free(a), "urgent response waited");
            h.method_46226(FieldChecks.order(p, "stay") == 1, "quiet period blocked an order");
        });
        h.method_35951(25, h::method_36036);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void oneFlowerTwoNatures(class_4516 h) {
        var p = trainer(h);
        h.method_35946(4, 1, 4, class_2246.field_10219);
        h.method_35946(4, 2, 4, class_2246.field_10449);
        var curious = partner(h, p, 0, "naive", 1.65);
        var sleepy = partner(h, p, 1, "relaxed", -1.65);
        h.method_35951(68, () -> {
            h.method_46226(mind.activity(curious) == Pastime.SNIFF, "Naive chose " + mind.activity(curious));
            h.method_46226(mind.activity(sleepy) == Pastime.NAP, "Relaxed chose " + mind.activity(sleepy));
            sleepy.getPokemon().recall();
            h.method_46226(mind.activity(sleepy) == null, "nap outlived recall");
            h.method_46226(FieldChecks.order(p, "fica") == 1 && mind.activity(curious) == null, "stay lost to sniff");
        });
        h.method_35951(140, () -> {
            h.method_46226(mind.activity(curious) == null, "idle interrupted stay");
            h.method_46226(FieldChecks.order(p, "para") == 1, "stop refused");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 170)
    public void boredGameEndsOnItsOwn(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "jolly", 0);
        h.method_35951(68, () -> {
            h.method_46226(mind.activity(a) == Pastime.PLAY, "bored partner did not start a game");
            h.method_46226(!Turn.INSTANCE.free(a), "bored gesture did not take the partner's turn");
        });
        boolean[] ended = {false};
        for (int tick = 69; tick < 135; tick++) h.method_35951(tick, () -> {
            if (mind.activity(a) == null && Turn.INSTANCE.free(a)) ended[0] = true;
        });
        h.method_35951(135, () -> {
            h.method_46226(ended[0], "bored game never gave the partner back" + FieldChecks.why(p, a));
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 90)
    public void trainerOrderInterruptsBoredGame(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "jolly", 0);
        h.method_35951(68, () -> {
            h.method_46226(mind.activity(a) == Pastime.PLAY, "bored partner did not start a game");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order was refused");
            h.method_46226(mind.activity(a) == null, "bored gesture overrode the trainer's order");
            h.method_35951(70, () -> {
                h.method_46226(FieldChecks.order(p, "para") == 1, "stop order was refused");
                a.getPokemon().recall();
                h.method_36036();
            });
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 40)
    public void habitsBelongToTheirSpecies(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "relaxed", 0);
        Integer ticks = Habits.INSTANCE.play(p, a);
        h.method_46226(ticks != null && ticks >= 30 && ticks <= 100, "Pikachu's habit lasts " + ticks);
        h.method_46226(Habits.INSTANCE.of("missingno") == null, "found a habit for a species without one");
        a.getPokemon().recall();
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 420)
    public void aNapLasts(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "relaxed", 0);
        h.method_35951(68, () -> h.method_46226(mind.activity(a) == Pastime.NAP, "expected a natural nap"));
        // Cobblemon's own strolls and glances must not end it.
        h.method_35951(220, () -> h.method_46226(mind.activity(a) == Pastime.NAP, "woke up after eight seconds"));
        h.method_35951(400, () -> {
            h.method_46226(mind.activity(a) == Pastime.NAP, "woke up after seventeen seconds");
            mind.pet(p, a);
            h.method_46226(mind.activity(a) == null, "petting did not wake it");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 175)
    public void napToWatchToComfort(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "relaxed", 0);
        h.method_35951(68, () -> {
            h.method_46226(mind.activity(a) == Pastime.NAP, "expected a natural nap");
            var husk = h.method_36007(class_1299.field_6071, 6, 2, 4);
            husk.method_5977(true);
            float hp = husk.method_6032();
            h.method_35951(89, () -> {
                h.method_46226(mind.mood(a) == PartnerMood.ANGRY && mind.activity(a) == null, "slept through danger");
                h.method_46226(Math.abs(AimGeometry.INSTANCE.angleDiff(a.method_5791(), -90f)) < 35, "did not turn to watch");
                h.method_46226(husk.method_6032() == hp, "watching hurt the monster");
                husk.method_5648(true);
                a.getPokemon().setCurrentHealth(5);
            });
            h.method_35951(122, () -> {
                h.method_46226(mind.mood(a) == PartnerMood.SAD, "still tracked an invisible monster");
                h.method_46226(a.method_5739(p) < 2.7, "did not come within reach");
                int health = a.getPokemon().getCurrentHealth();
                net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
                    .interact(p, h.method_35943(), class_1268.field_5808, a, null);
                h.method_46226(a.getPokemon().getCurrentHealth() == health, "comfort healed HP");
            });
            h.method_35951(138, () -> {
                h.method_46226(mind.mood(a) == PartnerMood.CALM, "petting did not soothe the partner");
                husk.method_5648(false);
            });
            h.method_35951(152, () -> {
                h.method_46226(mind.mood(a) == PartnerMood.ANGRY, "comfort hid a new threat");
                h.method_46226(FieldChecks.order(p, "fica") == 1 && mind.mood(a) == null, "idle kept control during stay");
                h.method_46226(FieldChecks.order(p, "para") == 1, "cancel refused");
                a.getPokemon().recall();
                h.method_46226(mind.mood(a) == null, "attention outlived recall");
                h.method_36036();
            });
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 220)
    public void praisedReturn(class_4516 h) { fetch(h, false); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 220)
    public void cancelPraisedReturn(class_4516 h) { fetch(h, true); }

    private void fetch(class_4516 h, boolean cancel) {
        var p = trainer(h);
        var a = partner(h, p, 0, "hardy", 0);
        var server = h.method_35943().method_8503();
        server.method_3734().method_44252(server.method_3739(), "gamerule companionsFieldWork true");
        var item = new class_1542(h.method_35943(), p.method_23317(), p.method_23318(), p.method_23321() + 3.5,
            new class_1799(class_1802.field_8477, 1), 0, 0, 0);
        item.method_6975();
        item.method_6981(p);
        h.method_46226(h.method_35943().method_8649(item), "drop missing");
        h.method_35951(25, () -> {
            mind.completed(p, a, PartnerCommand.FETCH);
            mind.pet(p, a);
        });
        h.method_35951(90, () -> {
            h.method_46226(item.method_5805() && !((CarriedDrop) item).companionsCarried(), "fetched with work off");
            h.method_46226(FieldSwitch.INSTANCE.choose(p, true) == 1, "work not enabled");
        });
        boolean[] carried = {false};
        for (int i = 91; i <= 200; i++) {
            h.method_35951(i, () -> {
                var cargo = (CarriedDrop) item;
                if (!cargo.companionsCarried()) return;
                carried[0] = true;
                if (cancel) {
                    FieldChecks.order(p, "para");
                    h.method_46226(!cargo.companionsCarried() && item.method_5805(), "cancel lost the drop");
                    FieldSwitch.INSTANCE.choose(p, false);
                }
            });
        }
        h.method_35951(205, () -> {
            h.method_46226(carried[0], "never carried a praised throw, activity " + mind.activity(a));
            int count = p.method_31548().method_18861(class_1802.field_8477);
            h.method_46226(count == (cancel ? 0 : 1) && item.method_5805() == cancel, "wrong delivery count " + count);
            h.method_36036();
        });
    }

    // Isolate both live monsters from nearby partners in the field-work batch.
    @class_6302(method_35933 = "protective_gaze", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 170)
    public void hurtComfortProtectAndObey(class_4516 h) {
        var p = trainer(h);
        p.method_5780("companions.no_defense");
        var a = partner(h, p, 0, "relaxed", 0);
        h.method_35951(60, () -> a.getPokemon().setCurrentHealth(a.getPokemon().getMaxHealth() - 1));
        h.method_35951(76, () -> {
            h.method_46226(mind.mood(a) == PartnerMood.SAD, "missed a small wound");
            mind.pet(p, a);
            h.method_46226(mind.mood(a) == PartnerMood.CALM, "pet did not cheer the partner");
            var other = h.method_36007(class_1299.field_6071, 3, 2, 3);
            var attacker = h.method_36007(class_1299.field_6071, 6, 2, 4);
            other.method_5977(true);
            attacker.method_5977(true);
            h.method_46226(a.method_6057(attacker) && a.method_6057(other), "both monsters must be visible");
            h.method_46226(other.method_5739(p) < attacker.method_5739(p), "bystander must be nearer");
            h.method_46226(p.method_5643(h.method_35943().method_48963().method_48812(attacker), 1f), "hit missed");
        });
        h.method_35951(102, () -> {
            h.method_46226(mind.mood(a) == PartnerMood.ANGRY, "missed the trainer's attacker");
            h.method_46226(Math.abs(AimGeometry.INSTANCE.angleDiff(a.method_5791(), -90f)) < 45, "watched the bystander");
            mind.pet(p, a);
        });
        h.method_35951(116, () -> {
            h.method_46226(mind.mood(a) == PartnerMood.CALM, "grew angry again after praise");
            h.method_46226(FieldChecks.order(p, "vem") == 1, "come refused");
            h.method_46226(FieldChecks.order(p, "para") == 1, "stop refused");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 170)
    public void worryPersistsUntilRecoveryAndYieldsToOrder(class_4516 h) {
        var p = trainer(h);
        p.method_6033(5f);
        var a = partner(h, p, 0, "relaxed", 0);
        h.method_35951(60, () -> p.field_6235 = 10);
        h.method_35951(70, () -> {
            h.method_46226(mind.mood(a) == PartnerMood.SAD, "did not worry about an injured trainer");
        });
        h.method_35951(135, () -> {
            h.method_46226(mind.mood(a) == PartnerMood.SAD, "stopped worrying before trainer recovered");
            p.method_6033(p.method_6063());
            p.field_6235 = 0;
            a.getPokemon().setCurrentHealth(a.getPokemon().getMaxHealth());
        });
        h.method_35951(150, () -> {
            h.method_46226(mind.mood(a) == PartnerMood.CALM, "did not settle after trainer recovered");
            h.method_46226(FieldChecks.order(p, "fica") == 1 && mind.mood(a) == null,
                "worry took priority over the trainer's order");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void sustainedEyeContactGetsAnAnswer(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "hardy", 0);
        var presence = new PartnerPresence(p, a);
        for (int tick = 1; tick <= 55; tick++) {
            h.method_35951(tick, () -> {
                p.method_5702(class_2183.class_2184.field_9851, a.method_33571()); // Keep looking at its face.
                presence.besideTrainer();
            });
        }
        h.method_35951(58, () -> {
            h.method_46226(presence.getAnsweredEyeContact(), "two seconds of eye contact got no response");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order was refused after eye contact");
            presence.release();
            h.method_46226(!presence.getAnsweredEyeContact(), "eye contact outlived its attention span");
            h.method_46226(FieldChecks.order(p, "para") == 1, "stop order was refused");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 110)
    public void settlesNearALitCampfire(class_4516 h) {
        var p = trainer(h);
        h.method_35946(6, 2, 5, class_2246.field_17350); // lit campfire
        var a = partner(h, p, 0, "calm", 0);
        h.method_35951(68, () -> {
            h.method_46226(mind.activity(a) == Pastime.WARM, "partner did not settle near the fire: " + mind.activity(a));
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order was refused");
            h.method_46226(mind.activity(a) == null, "campfire rest overrode the trainer's order");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 115)
    public void warnsAboutThreatBehindTrainerAndYieldsToOrder(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "hardy", 0);
        h.method_35951(68, () -> {
            h.method_46226(mind.mood(a) == PartnerMood.CALM, "expected an idle partner before danger");
            var bystander = h.method_36007(class_1299.field_6071, 4, 2, 2);
            var behind = h.method_36007(class_1299.field_6071, 3, 2, 0);
            bystander.method_5977(true);
            behind.method_5977(true);
            h.method_46226(bystander.method_5739(p) < behind.method_5739(p), "front bystander should be closer");
            h.method_46226(a.method_6057(bystander) && a.method_6057(behind), "both threats must be visible");
        });
        h.method_35951(89, () -> {
            h.method_46226(mind.mood(a) == PartnerMood.ANGRY, "missed the rear threat");
            h.method_46226(Math.abs(AimGeometry.INSTANCE.angleDiff(a.method_5791(), 180f)) < 40,
                "partner watched the closer threat ahead instead of the one behind");
            h.method_46226(FieldChecks.order(p, "fica") == 1 && mind.mood(a) == null,
                "trainer order did not interrupt the warning");
            a.getPokemon().recall();
            h.method_46226(mind.mood(a) == null, "warning outlived recall");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void sharedFindLooksBackAndCallsOnce(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "hardy", 0);
        h.method_35946(6, 2, 6, class_2246.field_10034); // chest
        h.method_35951(70, () -> {
            h.method_46226(PartnerSharedFind.INSTANCE.noticedCount(a) == 1, "visible chest did not get one response");
            h.method_46226(!PartnerSharedFind.INSTANCE.isNoticing(a), "notice did not end after the call");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void sharedFindYieldsToOrder(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "hardy", 0);
        h.method_35946(6, 2, 6, class_2246.field_10034); // chest
        boolean[] started = {false};
        boolean[] ordered = {false};
        for (int tick = 5; tick <= 45; tick++) {
            h.method_35951(tick, () -> {
                if (PartnerSharedFind.INSTANCE.isNoticing(a) && !ordered[0]) {
                    started[0] = true;
                    ordered[0] = FieldChecks.order(p, "fica") == 1;
                }
            });
        }
        h.method_35951(55, () -> {
            h.method_46226(started[0] && ordered[0], "order did not interrupt the noticed find");
            h.method_46226(!PartnerSharedFind.INSTANCE.isNoticing(a), "find kept attention after the order");
            h.method_46226(PartnerSharedFind.INSTANCE.noticedCount(a) == 0, "order did not cancel the response");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void sharedFindCannotSeeAChestThroughStone(class_4516 h) {
        trainer(h);
        FieldChecks.floor(h, 16, 12);
        var p = h.method_51891();
        var a = partner(h, p, 0, "hardy", 5.5);
        h.method_35946(6, 2, 6, class_2246.field_10034); // chest
        FieldChecks.fill(h, 9, 2, 5, 9, 3, 5, class_2246.field_10340);
        h.method_35951(65, () -> {
            h.method_46226(PartnerSharedFind.INSTANCE.noticedCount(a) == 0, "saw a chest behind stone");
            h.method_46226(!PartnerSharedFind.INSTANCE.isNoticing(a), "started a hidden find");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 155)
    public void openedChestDrawsPartnerCloserAndOrderWins(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "naive", 0);
        h.method_35946(7, 2, 5, class_2246.field_10034); // chest
        h.method_35951(72, () -> {
            h.method_46226(ChestCuriosity.INSTANCE.notice(p, a, h.method_36052(new class_2338(7, 2, 5))),
                "curious partner could not start approaching the chest" + FieldChecks.why(p, a));
            h.method_46226(ChestCuriosity.INSTANCE.isReacting(a), "chest approach did not start");
        });
        h.method_35951(120, () -> {
            h.method_46226(ChestCuriosity.INSTANCE.isPeeking(a), "partner did not reach the chest and peer inside");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order refused");
            h.method_46226(!ChestCuriosity.INSTANCE.isReacting(a), "trainer order did not end chest curiosity");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    private static void command(class_4516 h, String text) {
        var server = h.method_35943().method_8503();
        try {
            server.method_3734().method_9235().execute(text, server.method_3739().method_9217());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(text, e);
        }
    }

    // Isolate both live monsters from nearby partners in the field-work batch.

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 240)
    public void smallFlyerPerchesAndObeys(class_4516 h) {
        var p = trainer(h);
        var base = h.method_36052(new class_2338(4, 2, 1));
        int x = base.method_10263(), y = base.method_10264(), z = base.method_10260();
        try {
            var server = h.method_35943().method_8503();
            server.method_3734().method_9235().execute("setblock " + (x + 1) + " " + y + " " + (z + 4) + " minecraft:oak_fence", server.method_3739().method_9217());
        } catch (Exception failure) { throw new AssertionError(failure); }
        var mon = PokemonProperties.Companion.parse("pidgey level=20 nature=hardy").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        var actor = mon.sendOut(h.method_35943(), p.method_19538().method_1031(0, 0, 3.4), null, e -> kotlin.Unit.INSTANCE);
        h.method_46226(actor != null && actor.canFly(), "small flyer missing or cannot fly");
        h.method_35951(190, () -> {
            h.method_46226(Perch.INSTANCE.isPerching(actor), "did not perch; idle activity is " + mind.activity(actor));
            h.method_46226(actor.method_23318() > y + 1.1, "did not rise onto the fence");
            h.method_46226(FieldChecks.order(p, "fica") == 1 && mind.activity(actor) == null, "order did not interrupt perch");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 100)
    public void briskTraceEndsAtRestAndOrdersStillWin(class_4516 h) {
        var p = trainer(h);
        partner(h, p, 0, "hardy", 0);
        h.method_35951(1, () -> {
            h.method_46226(TraceDust.INSTANCE.kind(0.22, false, true, true) == TraceDust.Kind.SPARKS,
                "a brisk Electric stride should spark");
            h.method_46226(TraceDust.INSTANCE.kind(0.0, false, true, true) == null,
                "a resting partner should leave no trace");
            h.method_46226(FieldChecks.order(p, "fica") == 1,
                "a trace must not consume the trainer's order");
        });
        h.method_35951(45, () -> {
            h.method_46226(TraceDust.INSTANCE.kind(0.0, false, true, true) == null,
                "the trace rule should stay quiet while the order holds the partner");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 70)
    public void curiousPartnerLooksAtMapAndYieldsToOrder(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "naive", 0);
        h.method_35951(15, () -> {
            h.method_46226(mind.mapOpened(p), "nearby curious partner ignored the map");
            h.method_46226(!mind.mapOpened(p), "map reaction skipped its cooldown");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order refused");
            h.method_46226(!mind.mapOpened(p), "map reaction kept control during an order");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 40)
    public void aCalmRecallLooksBackAndDoesNotBlockOrders(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "relaxed", 0);
        a.method_36456(0f);
        a.method_5847(0f);
        a.method_5636(0f);
        float away = Math.abs(AimGeometry.INSTANCE.angleDiff(a.method_5791(), 180f));
        h.method_46226(dev.companions.life.PartnerRecallGoodbye.INSTANCE.beforeRecall(a),
            "visible calm partner skipped its goodbye");
        float toward = Math.abs(AimGeometry.INSTANCE.angleDiff(a.method_5791(), 180f));
        h.method_46226(toward < away, "goodbye did not turn toward the trainer");
        h.method_46226(FieldChecks.order(p, "fica") == 1, "order did not take priority after goodbye");
        a.getPokemon().recall();
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void quadrupedRunsWithHorseRiderAndYieldsToOrder(class_4516 h) {
        var p = trainer(h);
        var mon = PokemonProperties.Companion.parse("arcanine level=30 nature=hardy").create();
        mon.setFriendship(70, false);
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        var a = mon.sendOut(h.method_35943(), p.method_19538().method_1031(0, 0, 8), null, e -> kotlin.Unit.INSTANCE);
        var horse = h.method_36007(class_1299.field_6139, 4, 2, 2);
        horse.method_5977(true);
        double initialDistance = a.method_5739(p);
        h.method_46226(p.method_5873(horse, true), "trainer could not mount the horse");
        h.method_35951(60, () -> {
            var follow = PartnerHorseRide.INSTANCE.current(p);
            h.method_46226(follow != null && follow.getCommand() == PartnerCommand.FOLLOW, "mounted follow did not start");
            h.method_46226(a.method_5739(p) < initialDistance - 0.2, "partner did not run toward the rider");
        });
        h.method_35951(64, p::method_5848);
        h.method_35951(68, () -> h.method_46226(PartnerHorseRide.INSTANCE.current(p) == null, "dismount did not end mounted follow"));
        h.method_35951(72, () -> h.method_46226(p.method_5873(horse, true), "trainer could not remount"));
        h.method_35951(84, () -> {
            h.method_46226(PartnerHorseRide.INSTANCE.current(p) != null, "mounted follow did not resume");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "explicit stay order was refused");
        });
        h.method_35951(88, () -> {
            h.method_46226(PartnerHorseRide.INSTANCE.current(p) == null, "automatic follow overrode the trainer order");
            h.method_46226(FieldChecks.order(p, "para") == 1, "stop order was refused");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void surfUsesTheDriverSeatAndStopsOnDismount(class_4516 h) {
        var p = trainer(h);
        var lapras = FieldChecks.spawnPartner(h, p, p.method_19538().method_1031(0, 0, 3),
            "lapras level=40", java.util.List.of("surf"));
        var ride = new SurfRide(p, lapras);
        h.method_46226(!ride.ready(), "Surf should not mount a trainer who is on foot");
        h.method_35951(30, () -> {
            h.method_46226(p.method_5873(lapras, true), "could not take the Lapras seat");
            h.method_46226(SurfRide.Companion.mount(p) == lapras, "Surf chose a different partner");
        });
        h.method_35951(34, () -> {
            lapras.method_24830(false); // Horizontal travel can clear this flag on a level floor.
            h.method_46226(ride.tick(), "mounted Surf did not begin on flat ground");
            p.method_5848();
            h.method_46226(!ride.tick(), "Surf continued after dismount");
            ride.stop();
            lapras.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void newBiomeWonderYieldsImmediatelyToOrder(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "naive", 0);
        h.method_35951(15, () -> {
            h.method_46226(!NewBiomeWonder.INSTANCE.observeCurrent(p, a), "starting biome should only seed memory");
            var next = class_2960.method_60655("companions", "game_test_new_place");
            h.method_46226(NewBiomeWonder.INSTANCE.observe(p, a, next), "new biome did not start a reaction");
            h.method_46226(NewBiomeWonder.INSTANCE.isReacting(a), "reaction did not stay active");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order refused");
            h.method_46226(!NewBiomeWonder.INSTANCE.isReacting(a), "order did not stop the reaction immediately");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 150)
    public void cookingSniffEndsAndYieldsToStay(class_4516 h) {
        var p = trainer(h);
        var stove = h.method_36052(new class_2338(6, 2, 4));
        String at = "setblock " + stove.method_10263() + " " + stove.method_10264() + " " + stove.method_10260();
        String food = "[lit=true]{BurnTime:1600s,Items:[{Slot:0b,id:potato,count:4}]}";
        command(h, at + " furnace" + food);
        var first = partner(h, p, 0, "naive", 0);
        boolean[] started = {false};
        for (int tick = 1; tick <= 60; tick++) {
            h.method_35951(tick, () -> {
                if (KitchenSniff.INSTANCE.isReacting(first)) started[0] = true;
            });
        }
        h.method_35951(70, () -> {
            h.method_46226(started[0], "partner ignored the baking potatoes");
            h.method_46226(!KitchenSniff.INSTANCE.isReacting(first), "sniff did not finish");
            first.getPokemon().recall();
            command(h, at + " smoker" + food);
            var second = partner(h, p, 1, "naive", 0);
            boolean[] ordered = {false};
            for (int tick = 71; tick <= 130; tick++) {
                h.method_35951(tick, () -> {
                    if (ordered[0] || !KitchenSniff.INSTANCE.isReacting(second)) return;
                    ordered[0] = true;
                    h.method_46226(FieldChecks.order(p, "stay") == 1, "stay was refused");
                    h.method_46226(!KitchenSniff.INSTANCE.isReacting(second), "stay did not interrupt the sniff");
                });
            }
            h.method_35951(135, () -> {
                h.method_46226(ordered[0], "partner ignored the smoker");
                second.getPokemon().recall();
                h.method_36036();
            });
        });
    }

    private static void magmaBeside(class_4516 h, PokemonEntity actor) {
        int x = (int) Math.floor(actor.method_23317()) + 1;
        int y = (int) Math.floor(actor.method_23318()) - 1;
        int z = (int) Math.floor(actor.method_23321());
        command(h, "setblock " + x + " " + y + " " + z + " magma_block");
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void hotBlockMakesPartnerRetreatAndOrderWins(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "naive", 0);
        h.method_35951(22, () -> {
            magmaBeside(h, a);
            h.method_46226(HotFloorRest.INSTANCE.notice(p, a), "partner did not notice nearby magma");
            h.method_46226(HotFloorRest.INSTANCE.isReacting(a), "retreat did not start");
            h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order refused");
            h.method_46226(!HotFloorRest.INSTANCE.isReacting(a), "order did not end the retreat");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "magma_rest_1", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 125)
    public void firePartnerRestsNearMagmaThenWakes(class_4516 h) {
        var p = trainer(h);
        var mon = PokemonProperties.Companion.parse("charmander level=30 nature=relaxed").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        var a = mon.sendOut(h.method_35943(), p.method_19538().method_1031(0, 0, 3.4), null, e -> kotlin.Unit.INSTANCE);
        h.method_35951(22, () -> {
            a.method_5942().method_6340();
            a.method_18800(0.0, a.method_18798().field_1351, 0.0);
            a.method_18868().method_18875(class_4140.field_18445);
            Turn.INSTANCE.forget(a);
            magmaBeside(h, a);
            h.method_46226(HotFloorRest.INSTANCE.notice(p, a),
                "fire partner ignored magma: ready=" + PartnerOrder.Companion.ready(p, a)
                    + " mood=" + mind.mood(a)
                    + " activity=" + mind.activity(a)
                    + " turnFree=" + Turn.INSTANCE.free(a)
                    + " reacting=" + HotFloorRest.INSTANCE.isReacting(a));
        });
        h.method_35951(50, () -> h.method_46226(HotFloorRest.INSTANCE.isReacting(a), "fire rest ended too soon"));
        h.method_35951(120, () -> {
            h.method_46226(!HotFloorRest.INSTANCE.isReacting(a), "fire rest never ended");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    private static void portal(class_4516 h) {
        var o = h.method_36052(new class_2338(0, 0, 0));
        String at = "execute positioned " + o.method_10263() + " " + o.method_10264() + " " + o.method_10260() + " run fill ";
        command(h, at + "~4 ~2 ~7 ~7 ~6 ~7 obsidian");
        command(h, at + "~5 ~3 ~7 ~6 ~5 ~7 minecraft:nether_portal");
    }

    private static PokemonEntity portalPartner(class_4516 h, class_3222 p, String species) {
        var mon = PokemonProperties.Companion.parse(species + " level=30 nature=hardy").create();
        Cobblemon.INSTANCE.getStorage().getParty(p).set(0, mon);
        return mon.sendOut(h.method_35943(), p.method_19538().method_1031(0, 0, 3.4), null,
            e -> kotlin.Unit.INSTANCE);
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 115)
    public void portalAttentionEndsOnItsOwn(class_4516 h) {
        var p = trainer(h);
        portal(h);
        var a = portalPartner(h, p, "eevee");
        boolean[] started = {false};
        boolean[] ended = {false};
        for (int tick = 1; tick <= 100; tick++) {
            h.method_35951(tick, () -> {
                if (PortalUnease.INSTANCE.isReacting(a)) started[0] = true;
                else if (started[0]) ended[0] = true;
            });
        }
        h.method_35951(108, () -> {
            h.method_46226(started[0] && ended[0], "portal hesitation did not start and end");
            h.method_46226(!PortalUnease.INSTANCE.isReacting(a), "portal attention outlived its pause");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 75)
    public void portalAttentionYieldsToOrder(class_4516 h) {
        var p = trainer(h);
        portal(h);
        var a = portalPartner(h, p, "charmander");
        boolean[] ordered = {false};
        boolean[] interrupted = {false};
        for (int tick = 1; tick <= 60; tick++) {
            h.method_35951(tick, () -> {
                if (ordered[0] || !PortalUnease.INSTANCE.isReacting(a)) return;
                ordered[0] = true;
                h.method_46226(PortalUnease.INSTANCE.isDrawn(a), "Fire partner was not drawn to the portal");
                h.method_46226(FieldChecks.order(p, "fica") == 1, "stay order was refused");
                interrupted[0] = !PortalUnease.INSTANCE.isReacting(a);
            });
        }
        h.method_35951(68, () -> {
            h.method_46226(ordered[0] && interrupted[0], "order did not interrupt portal attention");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void pettingSpotsAreDistinctAndRespectTurn(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "modest", 0);
        h.method_35951(15, () -> {
            var base = a.method_19538();
            var head = Petting.INSTANCE.perform(p, a, Petting.Place.HEAD, base.method_1031(0, a.method_17682(), 0));
            h.method_46226(!Turn.INSTANCE.free(a), "head pat did not take Turn");
            Turn.INSTANCE.forget(a);
            var back = Petting.INSTANCE.perform(p, a, Petting.Place.BACK, base.method_1031(0, a.method_17682() * 0.5, 0));
            h.method_46226(!Turn.INSTANCE.free(a), "back scratch did not take Turn");
            Turn.INSTANCE.forget(a);
            var chin = Petting.INSTANCE.perform(p, a, Petting.Place.CHIN, base.method_1031(0, a.method_17682() * 0.25, 0));
            h.method_46226(!head.getGesture().equals(back.getGesture())
                && !head.getGesture().equals(chin.getGesture())
                && !back.getGesture().equals(chin.getGesture()), "petting gestures must all differ");
            h.method_46226(head.getAccent() != back.getAccent()
                && head.getAccent() != chin.getAccent()
                && back.getAccent() != chin.getAccent(), "petting accent particles must all differ");
            h.method_46226(chin.getPreferred() && !head.getPreferred() && !back.getPreferred(),
                "modest nature should prefer CHIN");
            h.method_46226(chin.getPlayNote() && !head.getPlayNote() && !back.getPlayNote(),
                "only preferred spot should play note");
            a.getPokemon().recall();
            h.method_36036();
        });
    }

    private static void nap(PokemonEntity actor) {
        var brain = actor.method_18868();
        brain.method_18878(CobblemonMemories.POKEMON_DROWSY, true);
        brain.method_24531(java.util.List.of(CobblemonActivities.POKEMON_SLEEPING_ACTIVITY));
        brain.method_18878(CobblemonMemories.POKEMON_SLEEPING, true);
    }

    @class_6302(method_35933 = "order_wake", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 115)
    public void naturalSleepYieldsOnceThenPartnerComes(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "relaxed", 0);
        h.method_35951(30, () -> {
            nap(a);
            h.method_46226(FieldChecks.order(p, "vem") == 1, "come refused during a nap");
            h.method_46226(!a.method_18868().method_18896(CobblemonMemories.POKEMON_SLEEPING), "still asleep");
            h.method_46226(!a.method_18868().method_18896(CobblemonMemories.POKEMON_DROWSY), "still drowsy");
            h.method_46226(OrderWake.INSTANCE.waiting(a), "no wake interval");
        });
        h.method_35951(36, () -> {
            h.method_46226(OrderWake.INSTANCE.waiting(a), "wake ended too soon");
            FieldChecks.order(p, "vem");
        });
        h.method_35951(42, () -> h.method_46226(!OrderWake.INSTANCE.waiting(a), "second call restarted wake"));
        h.method_35951(90, () -> {
            h.method_46226(a.method_5739(p) < 2.6, "come never ran after waking");
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "order_wake", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 70)
    public void battleSleepIsNotANap(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "relaxed", 0);
        h.method_35951(30, () -> {
            a.getPokemon().setStatus(new com.cobblemon.mod.common.pokemon.status.PersistentStatusContainer(Statuses.SLEEP, 200));
            nap(a);
            h.method_46226(FieldChecks.order(p, "vem") == 0, "battle sleep accepted an order");
            h.method_46226(a.getPokemon().getStatus().getStatus() == Statuses.SLEEP, "sleep status was cured");
            h.method_46226(a.method_18868().method_18896(CobblemonMemories.POKEMON_SLEEPING), "sleep interrupted");
            h.method_46226(!OrderWake.INSTANCE.waiting(a), "battle sleep started a shake");
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "order_wake", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 80)
    public void cancelDuringWakeDropsOrder(class_4516 h) {
        var p = trainer(h);
        var a = partner(h, p, 0, "relaxed", 0);
        h.method_35951(30, () -> {
            nap(a);
            a.method_18403(a.method_24515());
            h.method_46226(FieldChecks.order(p, "fica") == 1 && !a.method_6113(), "did not leave bed sleep");
            h.method_46226(OrderWake.INSTANCE.waiting(a), "not waking");
        });
        h.method_35951(34, () -> {
            FieldChecks.order(p, "para");
            h.method_46226(!Turn.INSTANCE.getOrdered().invoke(a), "order survived cancel");
        });
        h.method_35951(48, () -> {
            h.method_46226(!Turn.INSTANCE.getOrdered().invoke(a) && Turn.INSTANCE.free(a), "stay restarted after cancel");
            h.method_46226(FieldChecks.order(p, "segue") == 1, "follow stuck after cancel");
            FieldChecks.order(p, "para");
            h.method_36036();
        });
    }
}
