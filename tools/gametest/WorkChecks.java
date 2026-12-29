package dev.companions.check;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import dev.companions.CastFrame;
import dev.companions.work.FieldSwitch;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.server.ServerNetworkingImpl;
import net.minecraft.*;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Field work through the real command, session and world. The scenes are written as vanilla commands, with
 * {x y z} counted from the trainer: +z is where the trainer looks.
 */
public class WorkChecks {
    private static final int LIMIT = 340;

    /** Stands in for a claim mod. */
    private static final Set<class_2338> CLAIMED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    static { PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> !CLAIMED.contains(pos)); }

    private static class Scene {
        final class_4516 h;
        final class_3222 trainer;
        final class_2338 at;
        final com.cobblemon.mod.common.entity.pokemon.PokemonEntity partner;

        Scene(class_4516 h, String species, String... setup) {
            this.h = h;
            FieldChecks.floor(h, 9, 11);
            trainer = h.method_51891();
            trainer.method_7336(class_1934.field_9215); // Survival
            at = h.method_36052(new class_2338(4, 2, 1));
            trainer.method_5808(at.method_10263() + 0.5, at.method_10264(), at.method_10260() + 0.5, 0f, 0f);
            pretendModInstalled(trainer);
            partner = FieldChecks.spawnPartner(h, trainer, new class_243(at.method_10263() + 2.5, at.method_10264(), at.method_10260() + 1.5), species, List.of("tackle"));
            run("gamerule companionsFieldWork true");
            for (var line : setup) run(line);
        }

        int run(String line) {
            var full = Pattern.compile("\\{(-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)}").matcher(line).replaceAll(m -> {
                boolean exact = m.group().contains(".");
                double x = at.method_10263() + Double.parseDouble(m.group(1)), y = at.method_10264() + Double.parseDouble(m.group(2)),
                    z = at.method_10260() + Double.parseDouble(m.group(3));
                return exact ? String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f", x, y, z) : (int) x + " " + (int) y + " " + (int) z;
            }).replace("@me", trainer.method_5845());
            try {
                var server = h.method_35943().method_8503();
                return server.method_3734().method_9235().execute(full, server.method_3739().method_9217());
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException no) {
                if (line.startsWith("execute if") || line.startsWith("setblock") || line.startsWith("fill")) return 0; // False, or already so.
                throw new IllegalStateException(full, no);
            }
        }

        boolean is(String test) { return run("execute if " + test) > 0; }

        int has(String item) { return run("execute if items entity @me container.* " + item); }

        void aim(double x, double y, double z) {
            var to = new class_243(at.method_10263() + x, at.method_10264() + y, at.method_10260() + z).method_1020(trainer.method_33571());
            trainer.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
            trainer.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
        }

        int order(String phrase) { return FieldChecks.order(trainer, phrase); }

        /** What lies around when a delivery did not come. */
        void leftovers(int tick) {
            h.method_35951(tick, () -> h.method_35943().method_8390(class_1542.class, new class_238(at).method_1014(12), item -> true).forEach(item ->
                System.out.println("WORK left " + item.method_6983() + " at " + item.method_19538().method_1020(class_243.method_24954(at)) + " ground=" + item.method_24828()
                    + " delay=" + item.method_6977() + " age=" + item.method_6985() + " carried=" + ((dev.companions.CarriedDrop) item).companionsCarried()
                    + " partner=" + partner.method_19538().method_1020(class_243.method_24954(at)) + " wheat=" + has("minecraft:wheat") + " beans=" + has("minecraft:cocoa_beans"))));
        }

        /** Gives the order at tick 25, then waits for the result. */
        void expect(java.util.function.BooleanSupplier done, Runnable always) {
            h.method_35951(25, () -> h.method_46226(order("trabalha") == 1, "order refused"));
            boolean[] over = {false};
            for (int i = 26; i <= LIMIT; i++) {
                boolean last = i == LIMIT;
                h.method_35951(i, () -> {
                    if (over[0]) return;
                    always.run();
                    if (done.getAsBoolean()) {
                        over[0] = true;
                        h.method_36036();
                    } else h.method_46226(!last, "nothing happened");
                });
            }
        }
    }

    /** The mock client has no mods. Say it can receive our packets, like a real one does when it joins. */
    @SuppressWarnings("unchecked")
    private static void pretendModInstalled(class_3222 player) {
        try {
            var channels = Class.forName("net.fabricmc.fabric.impl.networking.AbstractChanneledNetworkAddon").getDeclaredField("sendableChannels");
            channels.setAccessible(true);
            ((Set<class_2960>) channels.get(ServerNetworkingImpl.getAddon(player.field_13987))).add(CastFrame.Companion.getTYPE().comp_2242());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Only the partner that was called uses the move, even when another one nearby knows it. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void namedPartnerUsesTheMove(class_4516 h) {
        var s = new Scene(h, "eevee level=30", "fill {-1 0 7} {1 3 7} stone");
        var mon = PokemonProperties.Companion.parse("pikachu level=30").create();
        mon.getMoveSet().setMove(0, com.cobblemon.mod.common.api.moves.Moves.INSTANCE.getByName("thunderbolt").create());
        com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(s.trainer).set(1, mon);
        mon.sendOut(h.method_35943(), new class_243(s.at.method_10263() - 1.5, s.at.method_10264(), s.at.method_10260() + 1.5),
            null, e -> kotlin.Unit.INSTANCE);
        s.aim(0.5, 1.5, 7);
        h.method_35951(25, () -> {
            h.method_46226(s.order("Eevee, usa choque do trovão") == 0, "another partner answered to Eevee");
            h.method_46226(s.order("Pikachu, usa choque do trovão") == 1, "Pikachu did not answer to its name");
            s.order("parar");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void fireCooksAndBrings(class_4516 h) {
        var s = new Scene(h, "charmander level=30");
        h.method_35951(20, () -> s.run("summon item {0.5 0.1 5.5} {Item:{id:\"minecraft:beef\",count:5}}"));
        s.aim(0.5, 0, 5.5);
        int[] most = {0};
        s.expect(() -> s.has("minecraft:cooked_beef") == 5, () -> {
            most[0] = Math.max(most[0], s.has("minecraft:cooked_beef"));
            h.method_46226(most[0] <= 5 && s.has("minecraft:beef") == 0, "items appeared from nothing");
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void fireLightsCampfire(class_4516 h) {
        var s = new Scene(h, "charmander level=20", "setblock {0 0 5} campfire[lit=false]");
        s.aim(0.5, 0.2, 5.5);
        s.expect(() -> s.is("block {0 0 5} campfire[lit=true]"), () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void fireMeltsIce(class_4516 h) {
        // The buried block is connected, but no side of it is open.
        var s = new Scene(h, "charizard level=90", "fill {-1 0 6} {2 2 8} stone", "setblock {0 1 6} packed_ice", "setblock {0 1 7} packed_ice");
        s.aim(0.5, 1.5, 6);
        s.expect(() -> s.is("block {0 1 6} ice"), () -> h.method_46226(s.is("block {0 1 7} packed_ice"), "changed a hidden block"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void waterHydratesFarmland(class_4516 h) {
        var s = new Scene(h, "blastoise level=60", "fill {-1 -1 4} {1 -1 6} farmland[moisture=1]", "setblock {0 0 5} wheat[age=6]");
        s.aim(0.5, 0.4, 5.5); // At the crop, as a player would.
        s.expect(() -> s.is("block {0 -1 5} farmland[moisture=7]") && s.is("block {1 -1 6} farmland[moisture=7]"), () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void waterFillsBottles(class_4516 h) {
        var s = new Scene(h, "squirtle level=30");
        h.method_35951(20, () -> s.run("summon item {0.5 0.1 5.5} {Item:{id:\"minecraft:glass_bottle\",count:3}}"));
        s.aim(0.5, 0, 5.5);
        s.expect(() -> s.has("minecraft:potion[potion_contents={potion:\"minecraft:water\"}]") == 3, () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void waterPutsOutFire(class_4516 h) {
        var s = new Scene(h, "squirtle level=30", "setblock {0 -1 5} netherrack", "setblock {0 0 5} fire");
        s.aim(0.5, 0.03, 5.5);
        s.expect(() -> s.is("block {0 0 5} air"), () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void grassHarvestsAndReplants(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=30", "setblock {0 -1 5} farmland[moisture=7]", "setblock {0 0 5} wheat[age=7]");
        s.aim(0.5, 0.5, 5.5);
        s.expect(() -> s.is("block {0 0 5} wheat[age=0]") && s.has("minecraft:wheat") == 1,
            () -> h.method_46226(s.is("block {0 0 5} wheat") && s.has("minecraft:wheat") <= 1, "crop lost or duplicated"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void secondTypeActsWhenTheFirstCannot(class_4516 h) {
        // Lotad is Water first, and Water has nothing to do with a ripe crop on wet soil.
        var s = new Scene(h, "lotad level=30", "setblock {0 -1 5} farmland[moisture=7]", "setblock {0 0 5} carrots[age=7]");
        s.aim(0.5, 0.4, 5.5);
        s.expect(() -> s.is("block {0 0 5} carrots[age=0]"), () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void electricSwitchesTheLamp(class_4516 h) {
        var s = new Scene(h, "pikachu level=30", "setblock {0 1 6} copper_bulb");
        s.aim(0.5, 1.5, 6);
        s.expect(() -> s.is("block {0 1 6} copper_bulb[lit=true]"), () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void electricCallsHarmlessLightning(class_4516 h) {
        var s = new Scene(h, "pikachu level=30", "setblock {0 0 5} oxidized_copper", "setblock {0 1 5} lightning_rod[facing=up]");
        float hp = s.trainer.method_6032();
        s.aim(0.5, 1.5, 5.5);
        s.expect(() -> s.is("block {0 1 5} lightning_rod[powered=true]"), () ->
            h.method_46226(s.trainer.method_6032() == hp && s.is("block {0 0 5} oxidized_copper"), "lightning touched something else"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void electricKeepsTheRest(class_4516 h) {
        var s = new Scene(h, "pikachu level=50");
        h.method_35951(20, () -> s.run("summon item {0.5 0.1 5.5} {Item:{id:\"minecraft:sand\",count:9}}"));
        s.aim(0.5, 0, 5.5);
        s.expect(() -> s.has("minecraft:redstone") == 2 && s.has("minecraft:sand") == 1, () -> h.method_46226(s.has("minecraft:redstone") <= 2, "too much redstone"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 200)
    public void protectedPlaceStays(class_4516 h) {
        var s = new Scene(h, "charmander level=20", "setblock {0 0 5} campfire[lit=false]");
        s.trainer.method_7336(class_1934.field_9216); // Adventure
        s.aim(0.5, 0.2, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("trabalha") == 0, "worked in adventure mode"));
        h.method_35951(190, () -> {
            h.method_46226(s.is("block {0 0 5} campfire[lit=false]"), "block changed");
            h.method_36036();
        });
    }

    private static void interrupted(class_4516 h, java.util.function.Consumer<Scene> stop) {
        var s = new Scene(h, "charmander level=20", "setblock {0 0 5} campfire[lit=false]");
        s.aim(0.5, 0.2, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("trabalha") == 1, "order refused"));
        h.method_35951(29, () -> stop.accept(s));
        h.method_35951(190, () -> {
            h.method_46226(s.is("block {0 0 5} campfire[lit=false]"), "a stopped order still changed the block");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 200)
    public void cancelBeforeContactChangesNothing(class_4516 h) { interrupted(h, s -> s.order("para")); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 200)
    public void turningItOffStopsTheOrder(class_4516 h) { interrupted(h, s -> s.order("desliga o trabalho")); }

    /** The sapling is free, but the tree would reach a claimed place. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 200)
    public void aTreeNeverEntersAClaim(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=20", "setblock {0 -1 5} dirt", "setblock {0 0 5} oak_sapling[stage=1]");
        CLAIMED.add(s.at.method_10069(0, 3, 5));
        s.aim(0.5, 0.3, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("trabalha") == 1, "order refused"));
        h.method_35951(190, () -> {
            h.method_46226(s.is("block {0 0 5} oak_sapling") && s.is("block {0 -1 5} dirt"), "sapling gone");
            for (int y = 1; y < 7; y++) h.method_46226(s.is("block {0 " + y + " 5} air"), "part of the tree stayed");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 200)
    public void recallTurnsItOff(class_4516 h) {
        interrupted(h, s -> {
            h.method_46226(FieldSwitch.INSTANCE.isOn(s.trainer), "expected field work on");
            s.partner.getPokemon().recall();
        });
        // The recall animation takes a moment. Without any partner out, the switch goes back to off.
        h.method_35951(180, () -> h.method_46226(!((class_3218) h.method_35943()).method_18456().stream()
            .anyMatch(p -> p.method_5707(class_243.method_24953(h.method_36052(new class_2338(4, 2, 1)))) < 2 && FieldSwitch.INSTANCE.isOn(p)), "still on without a partner"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void aCropMayGrowDuringTheOrder(class_4516 h) {
        var s = new Scene(h, "squirtle level=30", "setblock {0 -1 5} farmland[moisture=0]", "setblock {0 0 5} wheat[age=1]");
        s.aim(0.5, 0.1, 5.5);
        h.method_35951(29, () -> s.run("setblock {0 0 5} wheat[age=2]"));
        s.expect(() -> s.is("block {0 -1 5} farmland[moisture=7]"), () -> {});
    }

    /** A whole field, not one block. It stays wet through many random ticks without water near. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void waterReachesTheFieldAndLasts(class_4516 h) {
        var s = new Scene(h, "squirtle level=5", "fill {-3 -1 2} {3 -1 7} farmland[moisture=0]", "fill {-3 0 2} {3 0 7} wheat[age=1]");
        s.aim(0.5, 0.1, 5.5);
        s.expect(() -> {
            if (!s.is("block {3 -1 7} farmland[moisture=7]") || !s.is("block {-3 -1 3} farmland[moisture=7]")) return false;
            h.method_46226(s.is("block {3 0 7} wheat[age=2]"), "the crop did not grow");
            var world = (class_3218) h.method_35943();
            var soil = s.at.method_10069(3, -1, 7);
            for (int i = 0; i < 40; i++) world.method_8320(soil).method_26199(world, soil, world.method_8409());
            h.method_46226(s.is("block {3 -1 7} farmland[moisture=7]"), "the soil dried up");
            return true;
        }, () -> {});
    }

    /** Any species. The trainer looks away, so the partner finds the tree by itself, and a log house stays. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void woodIsCutAndDelivered(class_4516 h) {
        var s = new Scene(h, "squirtle level=30", "fill {0 0 6} {0 4 6} oak_log", "fill {-1 4 5} {1 5 7} oak_leaves keep", "fill {-3 0 2} {-3 2 2} birch_log");
        s.aim(0, 1.6, -5);
        h.method_35951(25, () -> h.method_46226(s.order("pega madeira pra mim") == 1, "order refused"));
        boolean[] over = {false};
        for (int i = 26; i <= LIMIT; i++) {
            boolean last = i == LIMIT;
            h.method_35951(i, () -> {
                if (over[0]) return;
                int wood = s.has("minecraft:oak_log");
                h.method_46226(wood <= 5 && s.is("block {-3 0 2} birch_log"), "wood from nothing, or the house was cut");
                if (wood == 5 && s.is("block {0 0 6} air")) { over[0] = true; h.method_36036(); }
                else h.method_46226(!last, "wood delivered: " + wood);
            });
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 125)
    public void housesAndClaimsAreNotCut(class_4516 h) {
        var s = new Scene(h, "charmander level=30", "fill {0 0 5} {0 3 5} oak_log");
        s.aim(0.5, 1, 5);
        h.method_46226(s.order("corta essa árvore") == 0, "cut a log without a tree");
        s.run("fill {-1 4 4} {1 4 6} oak_leaves");
        for (int y = 0; y < 4; y++) CLAIMED.add(s.at.method_10069(0, y, 5));
        s.order("corta essa árvore"); // The claim only answers when the first log is about to break.
        h.method_35951(120, () -> {
            h.method_46226(s.is("block {0 3 5} oak_log") && s.is("block {0 0 5} oak_log"), "cut inside a claim");
            h.method_36036();
        });
    }

    private static net.minecraft.class_1308 mob(Scene s, String type, double x, double z, boolean moves) {
        s.run("summon " + type + String.format(java.util.Locale.ROOT, " {%.1f 0.1 %.1f} {" + (moves ? "" : "NoAI:1b,") + "Silent:1b,PersistenceRequired:1b,Tags:[\"foe\"]}", x, z));
        var at = new class_243(s.at.method_10263() + x, s.at.method_10264(), s.at.method_10260() + z);
        return s.h.method_35943().method_8390(net.minecraft.class_1308.class, class_238.method_30048(at, 2, 3, 2), m -> m.method_5752().contains("foe")).get(0);
    }

    private static Scene fighter(class_4516 h) {
        var s = new Scene(h, "charmeleon level=30");
        s.partner.getPokemon().getMoveSet().setMove(0, com.cobblemon.mod.common.api.moves.Moves.INSTANCE.getByName("flamethrower").create());
        return s;
    }

    private static void combo(class_4516 h, boolean cancel, boolean protectedGround) {
        var s = fighter(h);
        var foe = mob(s, "husk", 0.5, 3.0, false);
        float[] afterTrainer = {0};
        h.method_35951(40, () -> {
            var dealt = dev.companions.Defense.INSTANCE.hit(s.trainer, s.partner, 0, foe, 0f);
            h.method_46226(dealt != null && dealt > 0 && foe.method_5805(), "partner did not open the combo");
        });
        h.method_35951(54, () -> {
            h.method_46226(foe.method_5643(h.method_35943().method_48963().method_48802(s.trainer), 2f), "trainer missed");
            afterTrainer[0] = foe.method_6032();
        });
        var soil = s.at.method_10069(0, -1, 3);
        h.method_35951(58, () -> {
            if (cancel) s.order("stop");
            if (protectedGround) CLAIMED.add(soil);
        });
        h.method_35951(64, () -> h.method_46226(foe.method_6032() == afterTrainer[0], "bypassed damage immunity"));
        h.method_35951(69, () -> {
            CLAIMED.remove(soil);
            var hp = foe.method_6032();
            h.method_46226(cancel || protectedGround ? hp == afterTrainer[0] : hp < afterTrainer[0],
                "wrong follow-up damage after trainer hit: " + afterTrainer[0] + " -> " + hp);
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 95)
    public void trainerComboLands(class_4516 h) { combo(h, false, false); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 95)
    public void trainerComboStops(class_4516 h) { combo(h, true, false); }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 95)
    public void trainerComboRechecksGround(class_4516 h) { combo(h, false, true); }

    /** A monster hits the trainer once. The partner answers alone, again and again, until it is gone. */
    @class_6302(method_35933 = "defense_batch", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 605)
    public void partnerDefendsItsTrainer(class_4516 h) {
        var s = fighter(h);
        net.minecraft.class_1308[] foe = {null, null};
        h.method_35951(70, () -> {
            foe[0] = mob(s, "husk", 0.5, 5.5, true);
            foe[1] = mob(s, "cow", 3.5, 5.5, false);
            h.method_46226(s.trainer.method_5643(h.method_35943().method_48963().method_48812(foe[0]), 1f), "the blow did not land");
        });
        boolean[] over = {false};
        for (int i = 71; i <= 600; i++) {
            boolean last = i == 600;
            h.method_35951(i, () -> {
                if (over[0]) return;
                h.method_46226(foe[1].method_6032() == foe[1].method_6063(), "the cow was hurt");
                h.method_46226(!foe[0].method_5809(), "the monster burns");
                if (!foe[0].method_5805()) {
                    h.method_46226(foe[0].method_6124() == s.trainer, "Cobblemon's own melee did all the work: " + foe[0].method_6124());
                    over[0] = true; h.method_36036(); }
                else h.method_46226(!last, "the monster still has " + foe[0].method_6032());
            });
        }
    }

    /** With the defense off, or for an animal that hit back, the partner stays calm. An order still works. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 345)
    public void onlyMonstersAndOnlyWhenWanted(class_4516 h) {
        var s = fighter(h);
        net.minecraft.class_1308[] foe = {null, null};
        h.method_35951(70, () -> {
            foe[0] = mob(s, "husk", 0.5, 5.5, false);
            foe[1] = mob(s, "cow", 3.0, 4.5, false);
            h.method_46226(s.order("não me defende") == 1, "could not turn the defense off");
            h.method_46226(s.trainer.method_5643(h.method_35943().method_48963().method_48812(foe[0]), 1f), "the blow did not land");
        });
        h.method_35951(170, () -> {
            h.method_46226(foe[0].method_6032() == foe[0].method_6063(), "answered with the defense off");
            s.aim(3.0, 0.7, 4.5);
            h.method_46226(s.order("usa lança-chamas") == 1, "move refused");
        });
        h.method_35951(255, () -> {
            h.method_46226(foe[1].method_6032() == foe[1].method_6063(), "the cow was hurt");
            s.aim(0.5, 1.0, 5.5);
            h.method_46226(s.order("ataca o zumbi") == 1, "attack refused");
        });
        h.method_35951(340, () -> {
            h.method_46226(foe[0].method_6032() < foe[0].method_6063(), "the ordered move did nothing");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void bothSwitchesAreNeeded(class_4516 h) {
        var s = new Scene(h, "charmander level=20", "setblock {0 0 5} campfire[lit=false]");
        s.aim(0.5, 0.2, 5.5);
        h.method_46226(!FieldSwitch.INSTANCE.isOn(s.trainer), "on from the start");
        s.run("gamerule companionsFieldWork false"); // Other scenes run now too, so give it back in the same tick.
        int refused = s.order("trabalha") + s.order("liga o trabalho");
        s.run("gamerule companionsFieldWork true");
        h.method_46226(refused == 0 && !FieldSwitch.INSTANCE.isOn(s.trainer), "worked without the server's permission");
        h.method_46226(s.order("liga o trabalho") == 1 && FieldSwitch.INSTANCE.isOn(s.trainer), "did not turn on");
        h.method_46226(s.order("desliga o trabalho") == 1 && !FieldSwitch.INSTANCE.isOn(s.trainer), "did not turn off");
        h.method_36036();
    }

    /** Block at the target before and after, and how high to aim. Looking for work must never change the block. */
    private static void steps(class_4516 h, String species, String... rows) {
        var s = new Scene(h, species, "setblock {0 0 6} stone");
        h.method_35951(25, () -> {
            for (var row : rows) {
                var part = row.split(" -> ");
                boolean soil = part[0].startsWith("floor ");
                String cell = soil ? "{0 -1 5} " : "{0 0 5} ", from = part[0].replace("floor ", "");
                s.run("fill {-3 0 2} {3 6 5} air");
                if (!from.equals("air")) s.run("setblock " + cell + from);
                s.aim(0.5, soil ? -0.02 : from.contains("snow") ? 0.05 : from.equals("air") ? 0.5 : 0.3, from.equals("air") ? 6 : 5.5);
                var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
                h.method_46226(plan instanceof dev.companions.work.FieldPlan.Ready, row + ": no work found");
                h.method_46226(s.is("block " + cell + from), row + ": changed before the contact");
                var work = ((dev.companions.work.FieldPlan.Ready) plan).getWork();
                int done = work.apply();
                // A sapling picks a random shape, and a tall one may not fit in the test room.
                for (int again = 0; again < 9 && part[1].equals("oak_log") && !s.is("block " + cell + part[1]); again++) {
                    s.run("setblock " + cell + "air");
                    s.run("setblock " + cell + from);
                    done = work.apply();
                }
                h.method_46226(done > 0 && s.is("block " + cell + part[1]), row + ": " + work.getStep().getSays() + " gave " + h.method_35943().method_8320(s.at.method_10069(0, soil ? -1 : 0, 5)));
            }
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void everyFireStep(class_4516 h) {
        steps(h, "charmander level=20", "candle[lit=false] -> candle[lit=true]", "ice -> water", "snow[layers=2] -> air", "water -> air");
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void everyWaterStep(class_4516 h) {
        steps(h, "squirtle level=20", "soul_campfire[lit=true] -> soul_campfire[lit=false]", "candle[lit=true] -> candle[lit=false]",
            "cauldron -> water_cauldron[level=3]", "lava -> obsidian", "red_concrete_powder -> red_concrete", "floor dirt -> mud");
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void everyGrassStep(class_4516 h) {
        steps(h, "bulbasaur level=20", "floor dirt -> grass_block", "oak_sapling -> oak_log", "stone_brick_stairs[facing=east] -> mossy_stone_brick_stairs[facing=east]",
            "air -> vine[south=true]");
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void everyElectricStep(class_4516 h) {
        steps(h, "pikachu level=20", "oxidized_cut_copper -> weathered_cut_copper", "torch -> redstone_torch", "copper_bulb[lit=true] -> copper_bulb[lit=false]");
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void gustSweepsCocoaBackAndReplants(class_4516 h) {
        var s = new Scene(h, "noctowl level=90", "fill {-1 1 6} {1 1 6} jungle_log",
            "fill {-1 1 5} {1 1 5} cocoa[age=2,facing=south]");
        s.aim(0.5, 1.55, 5.5);
        s.leftovers(335);
        s.expect(() -> s.has("minecraft:cocoa_beans") == 6 && s.is("block {0 1 5} cocoa[facing=south]")
                && s.is("block {-1 1 5} cocoa[facing=south]") && s.is("block {1 1 5} cocoa[facing=south]"),
            () -> h.method_46226(s.has("minecraft:cocoa_beans") <= 6, "replanted beans also delivered"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void gustSkipsClaimsAndUnripeBushes(class_4516 h) {
        var s = new Scene(h, "pidgeotto level=95", "fill {-1 -1 5} {1 -1 5} dirt",
            "fill {-1 0 5} {0 0 5} sweet_berry_bush[age=3]", "setblock {1 0 5} sweet_berry_bush[age=1]");
        s.aim(0.5, 0.55, 5.5);
        var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
        var protectedBush = s.at.method_10069(-1, 0, 5);
        CLAIMED.add(protectedBush);
        try {
            h.method_46226(plan instanceof dev.companions.work.FieldPlan.Ready ready && ready.getWork().apply() == 1
                && ready.getWork().getDenied(), "expected one harvest and one claim veto");
            h.method_46226(s.is("block {-1 0 5} sweet_berry_bush[age=3]") && s.is("block {0 0 5} sweet_berry_bush[age=1]")
                && s.is("block {1 0 5} sweet_berry_bush[age=1]"), "wrong bushes picked");
            int berries = h.method_35943().method_8390(class_1542.class, new class_238(s.at).method_1014(7),
                item -> item.method_6983().method_31574(class_1802.field_16998)).stream()
                .mapToInt(item -> item.method_6983().method_7947()).sum();
            h.method_46226(berries == 2 || berries == 3, "wrong yield for one ripe bush");
            h.method_36036();
        } finally {
            CLAIMED.remove(protectedBush);
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void gustKeepsBothVineSegments(class_4516 h) {
        var s = new Scene(h, "pidgeotto level=95", "setblock {0 2 5} stone",
            "setblock {0 1 5} cave_vines[berries=true]", "setblock {0 0 5} cave_vines[berries=true]");
        s.aim(0.5, 1.5, 5.5);
        s.expect(() -> s.has("minecraft:glow_berries") == 2 && s.is("block {0 0 5} cave_vines[berries=false]")
            && s.is("block {0 1 5} cave_vines_plant[berries=false]"), () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void gustClearsWebAndLightPlants(class_4516 h) {
        var s = new Scene(h, "noctowl level=90", "fill {-1 -1 5} {1 -1 5} dirt",
            "setblock {0 0 5} cobweb", "setblock {-1 0 5} short_grass", "setblock {1 0 5} fern");
        s.aim(0.5, 0.55, 5.5);
        s.expect(() -> s.has("minecraft:string") == 1 && s.is("block {0 0 5} air")
            && s.is("block {-1 0 5} air") && s.is("block {1 0 5} air"), () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void gustShakesOnlyNaturalLeavesAndAlertsWildBug(class_4516 h) {
        var s = new Scene(h, "pidgeotto level=95", "fill {0 1 6} {1 1 6} oak_log",
            "setblock {0 1 5} oak_leaves[distance=1,persistent=false]",
            "setblock {1 1 5} oak_leaves[distance=1,persistent=true]");
        var bug = PokemonProperties.Companion.parse("caterpie level=8").create()
            .sendOut(h.method_35943(), new class_243(s.at.method_10263() - 1.5, s.at.method_10264(), s.at.method_10260() + 4.5),
                null, e -> kotlin.Unit.INSTANCE);
        s.aim(0.5, 1.5, 5.5);
        var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
        h.method_46226(plan instanceof dev.companions.work.FieldPlan.Ready ready && ready.getWork().getCooldown() == 400
            && ready.getWork().apply() == 1, "only the natural leaves should shake");
        h.method_46226(s.is("block {0 1 5} oak_leaves[persistent=false]") && s.is("block {1 1 5} oak_leaves[persistent=true]"),
            "damaged the canopy");
        h.method_46226(bug.method_5988().method_38970() && bug.method_5988().method_6225() == s.partner.method_23317(),
            "wild Bug did not look at partner");
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 130)
    public void cancelGustKeepsFruit(class_4516 h) {
        var s = new Scene(h, "pidgeotto level=95", "setblock {0 -1 5} dirt", "setblock {0 0 5} sweet_berry_bush[age=3]");
        s.aim(0.5, 0.55, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("trabalha") == 1, "order refused"));
        h.method_35951(30, () -> FieldChecks.order(s.trainer, "parar"));
        h.method_35951(120, () -> {
            h.method_46226(s.is("block {0 0 5} sweet_berry_bush[age=3]") && s.has("minecraft:sweet_berries") == 0,
                "picked after cancel");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void tunnelBringsStoneAndStopsBeforeOre(class_4516 h) {
        var s = new Scene(h, "geodude level=80", "fill {-2 0 5} {2 2 8} stone", "setblock {0 1 7} diamond_ore");
        s.aim(0.5, 1.4, 5.5);
        s.expect(() -> s.has("minecraft:cobblestone") == 4 && s.is("block {0 0 5} air")
                && s.is("block {0 1 5} air") && s.is("block {0 0 6} air") && s.is("block {0 1 6} air"),
            () -> h.method_46226(s.is("block {0 1 7} diamond_ore") && s.is("block {0 0 7} stone")
                && s.is("block {0 1 8} stone") && s.is("block {-1 1 5} stone") && s.is("block {0 2 5} stone"),
                "tunnel overran ore or widened"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void tunnelChecksBothClaimsBeforeCutting(class_4516 h) {
        var s = new Scene(h, "geodude level=80", "fill {-2 0 5} {2 2 8} stone");
        s.aim(0.5, 0.6, 5.5);
        var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
        var upper = s.at.method_10069(0, 1, 6);
        CLAIMED.add(upper);
        try {
            h.method_46226(plan instanceof dev.companions.work.FieldPlan.Ready ready && ready.getWork().apply() == 2
                && ready.getWork().getDenied(), "upper claim did not stop tunnel after first pair");
            h.method_46226(s.is("block {0 0 6} stone") && s.is("block {0 1 6} stone")
                && s.is("block {0 0 7} stone"), "partial or skipped cut");
            h.method_36036();
        } finally {
            CLAIMED.remove(upper);
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void tunnelNeverFallsBackToSurfaceMining(class_4516 h) {
        var s = new Scene(h, "geodude level=80", "fill {-2 0 5} {2 2 8} stone");
        s.aim(0.5, 0.6, 5.5);
        for (var obstacle : List.of("iron_ore", "stone_bricks", "chest", "water")) {
            s.run("setblock {0 1 5} " + obstacle);
            var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
            h.method_46226(plan instanceof dev.companions.work.FieldPlan.Refused r && "tunnel_blocked".equals(r.getKey()),
                "unsafe wall accepted next to " + obstacle);
        }
        s.run("setblock {0 1 5} stone");
        var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
        s.run("setblock {1 0 5} lava");
        h.method_46226(plan instanceof dev.companions.work.FieldPlan.Ready ready && ready.getWork().apply() == 0
            && s.is("block {0 0 5} stone") && s.is("block {0 1 5} stone"), "exposed lava at contact");
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void tunnelCancelBeforeContact(class_4516 h) {
        var s = new Scene(h, "geodude level=80", "fill {-2 0 5} {2 2 8} stone");
        s.aim(0.5, 0.6, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("trabalha") == 1, "tunnel refused"));
        h.method_35951(30, () -> FieldChecks.order(s.trainer, "parar"));
        h.method_35951(100, () -> {
            h.method_46226(s.is("block {0 0 5} stone") && s.is("block {0 1 5} stone"), "cut after cancel");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void oreGivesExperienceToTheTrainer(class_4516 h) {
        var s = new Scene(h, "geodude level=25", "setblock {0 0 5} lapis_ore");
        s.aim(0.5, 0.5, 5.5);
        s.expect(() -> s.is("block {0 0 5} air") && (s.trainer.field_7495 > 0
            || !h.method_35943().method_8390(net.minecraft.class_1303.class, s.trainer.method_5829().method_1014(2), orb -> true).isEmpty()), () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void rockMinesIronVeinAndBrings(class_4516 h) {
        var s = new Scene(h, "geodude level=25",
            // Only the first ore is visible. The other two are inside the rock.
            "fill {-2 0 5} {2 2 8} stone",
            "setblock {0 0 5} iron_ore",
            "setblock {0 0 6} iron_ore",
            "setblock {0 1 6} iron_ore");
        s.aim(0.5, 0.5, 5.5);
        s.expect(() -> s.is("block {0 0 5} air") && s.is("block {0 0 6} air") && s.is("block {0 1 6} air")
            && s.is("block {-1 0 5} stone") && s.has("minecraft:raw_iron") >= 3, () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void mineRespectsClaim(class_4516 h) {
        var s = new Scene(h, "geodude level=25", "setblock {0 0 5} iron_ore");
        var ore = s.at.method_10069(0, 0, 5);
        CLAIMED.add(ore);
        try {
            s.aim(0.5, 0.5, 5.5);
            var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
            if (plan instanceof dev.companions.work.FieldPlan.Ready ready) {
                int done = ready.getWork().apply();
                h.method_46226(done == 0 && ready.getWork().getDenied(), "claimed ore was not denied at apply()");
            } else {
                h.method_46226(plan instanceof dev.companions.work.FieldPlan.Refused r && "protected".equals(r.getKey()),
                    "expected protected refusal, got " + plan);
            }
            h.method_46226(s.is("block {0 0 5} iron_ore"), "claimed ore was broken");
            h.method_36036();
        } finally {
            CLAIMED.remove(ore);
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void mineRefusesTooHard(class_4516 h) {
        var s = new Scene(h, "charmander level=10", "setblock {0 0 5} diamond_ore");
        s.aim(0.5, 0.5, 5.5);
        var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
        h.method_46226(plan instanceof dev.companions.work.FieldPlan.Refused r && "too_hard".equals(r.getKey()),
            "expected too_hard refusal, got " + plan);
        h.method_46226(s.is("block {0 0 5} diamond_ore"), "diamond ore was broken by low-tier partner");
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void mineSkipsContainerNeighbor(class_4516 h) {
        var s = new Scene(h, "geodude level=25", "setblock {0 0 5} coal_ore", "setblock {1 0 5} chest");
        s.aim(0.5, 0.5, 5.5);
        var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
        h.method_46226(plan instanceof dev.companions.work.FieldPlan.Refused,
            "should refuse mining ore touching a chest, got " + plan);
        h.method_46226(s.is("block {0 0 5} coal_ore") && s.is("block {1 0 5} chest"), "neighboring block or chest changed");
        // Nor what a player probably built, even far from any chest.
        s.run("setblock {1 0 5} air");
        for (var built : List.of("cobblestone", "stone_bricks")) {
            s.run("setblock {0 0 5} " + built);
            plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
            h.method_46226(plan instanceof dev.companions.work.FieldPlan.Refused, "should leave a " + built + " wall alone");
        }
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void mineCancelBeforeContact(class_4516 h) {
        var s = new Scene(h, "geodude level=25", "setblock {0 0 5} coal_ore");
        s.aim(0.5, 0.5, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("trabalha") == 1, "order refused"));
        h.method_35951(30, () -> FieldChecks.order(s.trainer, "parar"));
        h.method_35951(100, () -> {
            h.method_46226(s.is("block {0 0 5} coal_ore"), "ore broke after cancel");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void mineWithFullInventoryKeepsDrops(class_4516 h) {
        var s = new Scene(h, "geodude level=25", "setblock {0 0 5} iron_ore");
        for (int slot = 0; slot < 36; slot++) {
            s.trainer.method_31548().method_5447(slot, new class_1799(class_1802.field_8831, 64)); // dirt
        }
        s.aim(0.5, 0.5, 5.5);
        s.expect(() -> {
            if (!s.is("block {0 0 5} air")) return false;
            var items = h.method_35943().method_8390(class_1542.class, new class_238(s.at).method_1014(8),
                it -> it.method_6983().method_31574(class_1802.field_33400)); // raw_iron
            return !items.isEmpty() || s.has("minecraft:raw_iron") >= 1;
        }, () -> {});
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void minesStoneByPhrase(class_4516 h) {
        // Nobody aims at anything: the partner finds the rock.
        var s = new Scene(h, "squirtle level=25", "fill {-3 -1 5} {3 2 9} stone");
        h.method_35951(25, () -> h.method_46226(s.order("Squirtle, minere pedra") == 1, "order refused"));
        h.method_35951(LIMIT, () -> {
            h.method_46226(s.has("minecraft:cobblestone") > 0, "no stone was brought");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void saysWhenThereIsNoOre(class_4516 h) {
        var s = new Scene(h, "squirtle level=25", "fill {-3 -1 5} {3 2 9} stone", "setblock {0 0 7} gold_ore");
        // The gold is inside the rock. The partner must not know.
        h.method_46226(dev.companions.work.Scout.INSTANCE.find(s.trainer, dev.companions.Gather.GOLD).isEmpty(), "found ore through rock");
        s.run("setblock {0 0 5} gold_ore");
        h.method_46226(dev.companions.work.Scout.INSTANCE.find(s.trainer, dev.companions.Gather.GOLD).size() == 1, "missed the ore in sight");
        h.method_36036();
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 460)
    public void helpWatersThenReturnsALaterDrop(class_4516 h) {
        var s = new Scene(h, "squirtle level=80", "setblock {0 -1 5} farmland[moisture=0]",
            "setblock {0 0 5} wheat[age=1]");
        h.method_35951(25, () -> h.method_46226(s.order("ajuda aqui") == 1, "help refused"));
        // A short detour must neither cancel the assignment nor recenter its search.
        h.method_35951(130, () -> s.trainer.method_5808(s.at.method_10263() - 3.5, s.at.method_10264(), s.at.method_10260() + 0.5, 0f, 0f));
        h.method_35951(185, () -> {
            h.method_46226(s.is("block {0 -1 5} farmland[moisture=7]"), "soil stayed dry");
            s.run("summon item {3.5 0.1 4.5} {Item:{id:\"minecraft:diamond\",count:3}}");
        });
        h.method_35951(425, () -> {
            h.method_46226(s.has("minecraft:diamond") == 3, "did not deliver the second job exactly once");
            s.order("parar");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 1000)
    public void helpRespectsClaimThenHarvestsAndReplants(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=95", "fill {-1 -1 5} {0 -1 5} farmland[moisture=7]",
            "fill {-1 0 5} {0 0 5} wheat[age=7]");
        var claimed = s.at.method_10069(0, 0, 5);
        CLAIMED.add(claimed);
        h.method_35951(25, () -> h.method_46226(s.order("ajuda aqui") == 1, "help refused"));
        s.leftovers(950);
        // Seeds fall in random places and may come first, so the time of the wheat varies a lot.
        long start = h.method_35943().method_8510();
        h.method_36018(() -> {
            h.method_46226(s.has("minecraft:wheat") == 1, "missing harvest");
            System.out.println("WORK wheat came after " + (h.method_35943().method_8510() - start) + " ticks");
            CLAIMED.remove(claimed);
            s.order("parar");
            h.method_46226(s.is("block {0 0 5} wheat[age=7]"), "harvested a claimed crop");
            h.method_46226(s.is("block {-1 0 5} wheat") && !s.is("block {-1 0 5} wheat[age=7]"), "no replant");
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 180)
    public void cancelHelpBeforeContact(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=80", "setblock {0 -1 5} farmland[moisture=7]",
            "setblock {0 0 5} wheat[age=7]");
        h.method_35951(25, () -> h.method_46226(s.order("ajuda aqui") == 1, "help refused"));
        h.method_35951(48, () -> s.order("parar"));
        h.method_35951(165, () -> {
            h.method_46226(s.is("block {0 0 5} wheat[age=7]") && s.has("minecraft:wheat") == 0, "worked after stop");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 850)
    public void farmSowsOnlyEmptyAllowedSoil(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=95",
            "fill {-2 -1 5} {1 -1 5} farmland[moisture=7]",
            "setblock {0 -1 6} water", "setblock {-2 0 5} carrots",
            "setblock {2 0 5} chest", "item replace block {2 0 5} container.0 with minecraft:wheat_seeds 3");
        var claimed = s.at.method_10069(-1, -1, 5);
        CLAIMED.add(claimed);
        s.aim(0.5, -0.07, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("farm here") == 1, "empty farm refused"));
        h.method_36018(() -> {
            h.method_46226(s.is("block {0 0 5} wheat") && s.is("block {1 0 5} wheat"), "missing seedlings");
            h.method_46226(s.is("block {-2 0 5} carrots") && s.is("block {-1 0 5} air"), "replaced crop or planted protected soil");
            h.method_46226(s.run("execute if items block {2 0 5} container.* minecraft:wheat_seeds") == 1, "wrong seed cost");
            s.order("parar");
            CLAIMED.remove(claimed);
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 200)
    public void cancelSowingKeepsTheSeed(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=80", "setblock {0 -1 5} farmland[moisture=7]",
            "setblock {0 -1 6} water", "setblock {2 0 2} barrel",
            "item replace block {2 0 2} container.0 with minecraft:beetroot_seeds");
        s.aim(0.5, -0.07, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("farm here") == 1, "farm refused"));
        h.method_35951(33, () -> s.order("parar"));
        h.method_35951(165, () -> {
            h.method_46226(s.is("block {0 0 5} air") && s.is("items block {2 0 2} container.* minecraft:beetroot_seeds"),
                "cancelled trip spent a seed or planted: air " + s.is("block {0 0 5} air") + ", seeds " + s.is("items block {2 0 2} container.* minecraft:beetroot_seeds"));
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 1000)
    public void farmHarvestsReplantsAndStores(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=95",
            "setblock {0 -1 5} farmland[moisture=7]",
            "setblock {0 0 5} wheat[age=7]",
            "setblock {2 0 5} chest");
        s.aim(0.5, 0.25, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("farm here") == 1, "farm refused"));
        s.leftovers(950);
        h.method_36018(() -> {
            h.method_46226(s.is("block {0 0 5} wheat") && !s.is("block {0 0 5} wheat[age=7]"), "no replant");
            h.method_46226(s.is("items block {2 0 5} container.* minecraft:wheat"), "wheat was not stored in chest");
            s.order("parar");
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void farmRefusesProtectedField(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=95",
            "setblock {0 -1 5} farmland[moisture=7]",
            "setblock {0 0 5} wheat[age=7]",
            "setblock {2 0 5} chest");
        var claimed = s.at.method_10069(0, 0, 5);
        CLAIMED.add(claimed);
        s.aim(0.5, 0.25, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("farm here") == 0, "farm accepted on claimed crop"));
        h.method_35951(120, () -> {
            CLAIMED.remove(claimed);
            h.method_46226(s.is("block {0 0 5} wheat[age=7]"), "harvested claimed crop");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 180)
    public void cancelFarmBeforeContact(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=80",
            "setblock {0 -1 5} farmland[moisture=7]",
            "setblock {0 0 5} wheat[age=7]",
            "setblock {2 0 5} chest");
        s.aim(0.5, 0.25, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("farm here") == 1, "farm refused"));
        h.method_35951(48, () -> s.order("parar"));
        h.method_35951(165, () -> {
            h.method_46226(s.is("block {0 0 5} wheat[age=7]") && s.has("minecraft:wheat") == 0
                && !s.is("items block {2 0 5} container.* minecraft:wheat"), "farmed after stop");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void farmTeamSplitsRolesAndStores(class_4516 h) {
        var s = new Scene(h, "bulbasaur level=95",
            "setblock {0 -1 5} farmland[moisture=7]",
            "setblock {0 0 5} wheat[age=7]",
            "setblock {2 0 5} chest");
        var carrier = PokemonProperties.Companion.parse("eevee level=40").create();
        com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(s.trainer).set(1, carrier);
        var eevee = carrier.sendOut(h.method_35943(),
            new class_243(s.at.method_10263() + 1.5, s.at.method_10264(), s.at.method_10260() + 3.0),
            null, e -> kotlin.Unit.INSTANCE);
        var crop = s.at.method_10069(0, 0, 5);
        var chest = s.at.method_10069(2, 0, 5);
        h.method_35951(25, () -> {
            var team = dev.companions.work.FarmTeam.Companion.create(
                s.trainer, List.of(s.partner, eevee), class_243.method_24953(crop), chest);
            h.method_46226(team.getMembers().size() == 2, "expected 2 team members");
            h.method_46226(team.getMembers().get(0).getRole() == dev.companions.work.FarmRole.HARVEST, "bulbasaur should harvest");
            h.method_46226(team.getMembers().get(1).getRole() == dev.companions.work.FarmRole.CARRY, "eevee should carry");
            h.method_46226(team.hasCarrier(), "team should report carrier");
            var a = s.partner.getPokemon().getUuid();
            var b = eevee.getPokemon().getUuid();
            h.method_46226(team.claimBlock(a, crop), "first block claim should succeed");
            h.method_46226(!team.canClaimBlock(b, crop) && !team.claimBlock(b, crop), "second partner claimed same block");
            var fakeDrop = java.util.UUID.randomUUID();
            h.method_46226(team.claimDrop(b, fakeDrop), "first drop claim should succeed");
            h.method_46226(!team.canClaimDrop(a, fakeDrop) && !team.claimDrop(a, fakeDrop), "second partner claimed same drop");
            team.stop();
            h.method_46226(team.reservedBlocks().isEmpty(), "stop did not clear block reservations");
            h.method_46226(team.canClaimDrop(a, fakeDrop), "stop did not clear drop reservations");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void golemTillsWateredSoilOnly(class_4516 h) {
        var s = new Scene(h, "golem level=50",
            "setblock {0 -1 5} farmland[moisture=7]",
            "setblock {0 0 5} wheat[age=3]",
            "setblock {1 -1 5} dirt",
            "setblock {2 -1 5} water",
            "setblock {-1 -1 5} dirt",
            "setblock {0 -1 3} dirt");
        var centerCrop = s.at.method_10069(0, 0, 5);
        var watered = s.at.method_10069(1, -1, 5);
        var claimed = s.at.method_10069(-1, -1, 5);
        var farOutside = s.at.method_10069(0, -1, 3);
        CLAIMED.add(claimed);
        h.method_35951(25, () -> {
            dev.companions.work.FarmTill.Companion.setRadius(s.trainer, 1);
            var picked = dev.companions.work.FarmTill.Companion.findNextSoil(
                h.method_35943(), s.trainer, s.partner.getPokemon().getUuid(), centerCrop, 1, null);
            h.method_46226(watered.equals(picked), "expected watered allowed soil {1 -1 5}, got " + picked);
            h.method_46226(!dev.companions.work.FarmTill.Companion.tillBlock(h.method_35943(), s.trainer, s.partner, claimed),
                "must refuse claimed soil");
            h.method_46226(dev.companions.work.FarmTill.Companion.tillBlock(h.method_35943(), s.trainer, s.partner, watered),
                "expected watered soil to till");
            CLAIMED.remove(claimed);
            h.method_46226(s.is("block {1 -1 5} farmland"), "watered soil did not become farmland");
            h.method_46226(s.is("block {-1 -1 5} dirt"), "claimed soil changed");
            h.method_46226(s.is("block {0 -1 3} dirt"), "out-of-radius soil changed");
            dev.companions.work.FarmTill.Companion.setRadius(s.trainer, dev.companions.work.FarmTillPolicy.DEFAULT_RADIUS);
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void scytherGetsHarvestRoleAndCutsRow(class_4516 h) {
        var s = new Scene(h, "scyther level=50",
            "setblock {-1 -1 5} farmland[moisture=7]",
            "setblock {-1 0 5} wheat[age=7]",
            "setblock {0 -1 5} farmland[moisture=7]",
            "setblock {0 0 5} wheat[age=7]",
            "setblock {1 -1 5} farmland[moisture=7]",
            "setblock {1 0 5} wheat[age=7]",
            "setblock {2 -1 5} farmland[moisture=7]",
            "setblock {2 0 5} wheat[age=7]",
            "setblock {3 0 5} chest");
        var bulbaMon = PokemonProperties.Companion.parse("bulbasaur level=40").create();
        com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(s.trainer).set(1, bulbaMon);
        var bulba = bulbaMon.sendOut(h.method_35943(),
            new class_243(s.at.method_10263() - 1.5, s.at.method_10264(), s.at.method_10260() + 3.0),
            null, e -> kotlin.Unit.INSTANCE);
        var center = s.at.method_10069(0, 0, 5);
        var claimed = s.at.method_10069(2, 0, 5);
        var chest = s.at.method_10069(3, 0, 5);
        CLAIMED.add(claimed);
        h.method_35951(25, () -> {
            boolean wasOn = FieldSwitch.INSTANCE.isOn(s.trainer);
            FieldSwitch.INSTANCE.choose(s.trainer, true);
            try {
                var team = dev.companions.work.FarmTeam.Companion.create(
                    s.trainer, List.of(bulba, s.partner), class_243.method_24953(center), chest);
                h.method_46226(team.getMembers().size() == 2, "expected 2 team members");
                var bulbaMember = team.getMembers().get(0);
                var scytherMember = team.getMembers().get(1);
                h.method_46226(scytherMember.getRole() == dev.companions.work.FarmRole.HARVEST, "scyther should harvest");
                h.method_46226(bulbaMember.getRole() == dev.companions.work.FarmRole.SOW, "bulbasaur should sow");
                h.method_46226(scytherMember.getScythe() != null, "scyther should have FarmScythe controller");

                var world = (class_3218) h.method_35943();
                var row = dev.companions.work.FarmScythe.Companion.findBestRow(
                    world, s.trainer, s.partner.getPokemon().getUuid(), center, team);
                h.method_46226(row.size() == 3, "expected 3 unclaimed ripe crops in row, got " + row.size());
                h.method_46226(!row.contains(claimed), "claimed crop must be skipped");

                for (var pos : row) {
                    h.method_46226(team.claimBlock(s.partner.getPokemon().getUuid(), pos), "could not claim row block");
                    h.method_46226(dev.companions.work.FarmScythe.Companion.cutCrop(world, s.trainer, s.partner, pos),
                        "failed to cut ripe crop");
                }
                h.method_46226(!dev.companions.work.FarmScythe.Companion.cutCrop(world, s.trainer, s.partner, claimed),
                    "claimed crop was cut");
                h.method_46226(s.is("block {-1 0 5} wheat[age=0]") && s.is("block {0 0 5} wheat[age=0]")
                    && s.is("block {1 0 5} wheat[age=0]"), "row crops were not replanted");
                h.method_46226(s.is("block {2 0 5} wheat[age=7]"), "claimed crop changed");

                team.stop();
                h.method_46226(team.reservedBlocks().isEmpty(), "stop did not clear block reservations");
                h.method_36036();
            } finally {
                CLAIMED.remove(claimed);
                if (!wasOn) FieldSwitch.INSTANCE.choose(s.trainer, false);
            }
        });
    }

    @class_6302(method_35933 = "farm_water_1", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void blastoiseSpraysWideFarmlandPatchAndSkipsClaims(class_4516 h) {
        var s = new Scene(h, "blastoise level=50",
            "setblock {-1 -1 5} farmland[moisture=0]",
            "setblock {0 -1 5} farmland[moisture=0]",
            "setblock {1 -1 5} farmland[moisture=0]",
            "setblock {0 -1 4} farmland[moisture=0]",
            "setblock {0 -1 6} farmland[moisture=0]",
            "setblock {2 -1 5} farmland[moisture=0]",
            "setblock {3 0 5} chest");
        var center = s.at.method_10069(0, -1, 5);
        var claimed = s.at.method_10069(2, -1, 5);
        var chest = s.at.method_10069(3, 0, 5);
        CLAIMED.add(claimed);
        h.method_35951(25, () -> {
            boolean wasOn = FieldSwitch.INSTANCE.isOn(s.trainer);
            FieldSwitch.INSTANCE.choose(s.trainer, true);
            try {
                var team = dev.companions.work.FarmTeam.Companion.create(
                    s.trainer, List.of(s.partner), class_243.method_24953(center), chest);
                var member = team.getMembers().get(0);
                h.method_46226(member.getRole() == dev.companions.work.FarmRole.WATER, "blastoise should water");
                h.method_46226(member.getWater() != null, "blastoise should have FarmWater controller");

                var world = (class_3218) h.method_35943();
                var patch = dev.companions.work.FarmWater.Companion.findSprayPatch(
                    world, s.trainer, s.partner.getPokemon().getUuid(), center, team);
                h.method_46226(patch.size() == 5, "expected 5 unclaimed dry tiles in patch, got " + patch.size());
                h.method_46226(!patch.contains(claimed), "claimed farmland must be skipped");

                int wetted = dev.companions.work.FarmWater.Companion.sprayPatch(world, s.trainer, center, patch);
                h.method_46226(wetted == 5, "expected 5 tiles watered in one spray, got " + wetted);
                h.method_46226(s.is("block {-1 -1 5} farmland[moisture=7]")
                    && s.is("block {0 -1 5} farmland[moisture=7]")
                    && s.is("block {1 -1 5} farmland[moisture=7]")
                    && s.is("block {0 -1 4} farmland[moisture=7]")
                    && s.is("block {0 -1 6} farmland[moisture=7]"), "spray did not wet all target tiles");
                h.method_46226(s.is("block {2 -1 5} farmland[moisture=0]"), "claimed farmland was modified");

                team.stop();
                h.method_46226(team.reservedBlocks().isEmpty(), "stop did not clear block reservations");
                h.method_36036();
            } finally {
                CLAIMED.remove(claimed);
                if (!wasOn) FieldSwitch.INSTANCE.choose(s.trainer, false);
            }
        });
    }

    private static class_1542 supply(Scene s, class_1792 kind, int count, int dx, int dz) {
        var p = s.trainer;
        var drop = new class_1542(s.h.method_35943(), p.method_23317() + dx, p.method_23318() + 0.1, p.method_23321() + dz,
            new class_1799(kind, count), 0, 0, 0);
        drop.method_6981(p);
        s.h.method_46226(s.h.method_35943().method_8649(drop), "supply missing");
        return drop;
    }

    @class_6302(method_35933 = "fire_helpers", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 390)
    public void firesideDinner(class_4516 h) {
        var s = new Scene(h, "charmander level=80", "fill {-1 0 4} {1 2 8} air");
        var food = supply(s, class_1802.field_8046, 3, 0, 5);
        var outside = supply(s, class_1802.field_8046, 2, 0, 7);
        h.method_35951(25, () -> h.method_46226(s.order("ajuda aqui") == 1, "help refused"));
        h.method_35951(360, () -> {
            s.order("parar");
            h.method_46226(!food.method_5805() && s.has("minecraft:cooked_beef") == 3 && s.has("minecraft:beef") == 0, "wrong meal");
            h.method_46226(outside.method_5805() && outside.method_6983().method_31574(class_1802.field_8046)
                && outside.method_6983().method_7947() == 2, "swept outside the patch");
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "fire_helpers", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 310)
    public void fireFeedsOnlyAnIdleFurnace(class_4516 h) {
        var s = new Scene(h, "charmander level=80", "setblock {0 0 5} furnace",
            "setblock {-2 0 5} furnace", "item replace block {-2 0 5} container.0 with minecraft:raw_iron 2");
        var coal = supply(s, class_1802.field_8713, 3, 1, 4);
        h.method_35951(25, () -> h.method_46226(s.order("ajuda aqui") == 1, "help refused"));
        h.method_35951(280, () -> {
            s.order("parar");
            boolean loadedLit = s.is("block {-2 0 5} furnace[lit=true]");
            boolean emptyLit = s.is("block {0 0 5} furnace[lit=true]");
            h.method_46226(loadedLit && !emptyLit,
                "wrong furnace: loadedLit=" + loadedLit + " emptyLit=" + emptyLit);
            h.method_46226(coal.method_5805() && coal.method_6983().method_7947() == 2 && s.has("minecraft:coal") == 0,
                "fuel count: alive=" + coal.method_5805() + " dropCount=" + coal.method_6983().method_7947()
                    + " trainerCoal=" + s.has("minecraft:coal"));
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "fire_helpers", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 250)
    public void claimedFurnaceKeepsCoal(class_4516 h) {
        var s = new Scene(h, "charmander level=80", "setblock {0 0 5} furnace", "item replace block {0 0 5} container.0 with minecraft:raw_iron");
        var coal = supply(s, class_1802.field_8713, 1, 1, 4);
        var pos = s.at.method_10069(0, 0, 5);
        CLAIMED.add(pos);
        h.method_35951(25, () -> h.method_46226(s.order("ajuda aqui") == 1, "help refused"));
        h.method_35951(210, () -> {
            s.order("parar");
            CLAIMED.remove(pos);
            h.method_46226(s.is("block {0 0 5} furnace[lit=false]") && coal.method_5805() && coal.method_6983().method_7947() == 1, "claimed furnace was fed");
            h.method_36036();
        });
    }

    @class_6302(method_35933 = "fire_helpers", method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 230)
    public void fireLeavesChangedAndReservedMealsAlone(class_4516 h) {
        var s = new Scene(h, "charmander level=80");
        var food = supply(s, class_1802.field_8046, 3, 0, 5);
        var reserved = supply(s, class_1802.field_8046, 1, 3, 4);
        reserved.method_48349(java.util.UUID.randomUUID());
        h.method_35951(25, () -> h.method_46226(s.order("ajuda aqui") == 1, "help refused"));
        // A later merge into the selected entity must not turn a stranger's food into dinner.
        h.method_35951(50, () -> food.method_6979(new class_1799(class_1802.field_8046, 5)));
        h.method_35951(210, () -> {
            s.order("parar");
            h.method_46226(food.method_5805() && food.method_6983().method_31574(class_1802.field_8046)
                && food.method_6983().method_7947() == 5, "cooked mixed ownership");
            h.method_46226(reserved.method_5805() && reserved.method_6983().method_31574(class_1802.field_8046)
                && s.has("minecraft:cooked_beef") == 0, "cooked a restricted stack");
            h.method_36036();
        });
    }
}
