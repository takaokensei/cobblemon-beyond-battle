package dev.companions.check;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.CastFrame;
import dev.companions.SaddleWork;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.server.ServerNetworkingImpl;
import net.minecraft.*;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * End-to-end GameTests for orders issued while riding a partner Pokémon.
 */
public class SaddleWorkChecks {
    private static final int LIMIT = 200;
    private static final Set<class_2338> CLAIMED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> !CLAIMED.contains(pos));
    }

    private static class RideScene {
        final class_4516 h;
        final class_3222 trainer;
        final class_2338 at;
        final PokemonEntity mount;

        RideScene(class_4516 h, String species, List<String> moves, String... setup) {
            this.h = h;
            FieldChecks.floor(h, 9, 11);
            trainer = h.method_51891();
            trainer.method_7336(class_1934.field_9215); // Survival
            at = h.method_36052(new class_2338(4, 2, 1));
            trainer.method_5808(at.method_10263() + 0.5, at.method_10264(), at.method_10260() + 0.5, 0f, 0f);
            pretendModInstalled(trainer);
            mount = FieldChecks.spawnPartner(h, trainer, new class_243(at.method_10263() + 0.5, at.method_10264(), at.method_10260() + 0.5), species, moves);
            h.method_35951(22, () -> {
                mount.method_5808(at.method_10263() + 0.5, at.method_10264(), at.method_10260() + 0.5, 0f, 0f);
                h.method_46226(mount.tryRidingPokemon(trainer), "trainer could not mount partner");
            });
            run("gamerule companionsFieldWork true");
            run("gamerule companionsFightMonsters true");
            for (var line : setup) run(line);
        }

        int run(String line) {
            var full = Pattern.compile("\\{(-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)}").matcher(line).replaceAll(m -> {
                boolean exact = m.group().contains(".");
                double x = at.method_10263() + Double.parseDouble(m.group(1)),
                    y = at.method_10264() + Double.parseDouble(m.group(2)),
                    z = at.method_10260() + Double.parseDouble(m.group(3));
                return exact ? String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f", x, y, z) : (int) x + " " + (int) y + " " + (int) z;
            }).replace("@me", trainer.method_5845());
            try {
                var server = h.method_35943().method_8503();
                return server.method_3734().method_9235().execute(full, server.method_3739().method_9217());
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException no) {
                if (line.startsWith("execute if") || line.startsWith("setblock") || line.startsWith("fill")) return 0;
                throw new IllegalStateException(full, no);
            }
        }

        int playerCmd(String cmd) {
            try {
                return trainer.method_51469().method_8503().method_3734().method_9235().execute(cmd, trainer.method_5671());
            } catch (Exception e) {
                throw new AssertionError(cmd, e);
            }
        }

        boolean is(String test) { return run("execute if " + test) > 0; }

        void aim(double x, double y, double z) {
            var to = new class_243(at.method_10263() + x, at.method_10264() + y, at.method_10260() + z).method_1020(SaddleWork.INSTANCE.eyePosition(trainer));
            trainer.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
            trainer.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
        }

        void aimAt(class_1297 entity) {
            var to = entity.method_5829().method_1005().method_1020(SaddleWork.INSTANCE.eyePosition(trainer));
            trainer.method_36456((float) Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)));
            trainer.method_36457((float) -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350))));
        }
    }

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

    /** Riding a mount and pressing G with field work on mines stone ahead. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 20, method_35933 = "saddle_mine")
    public void saddleMinesStoneAhead(class_4516 h) {
        var s = new RideScene(h, "arcanine level=40", List.of("tackle", "flamethrower"), "setblock {0 0 3} stone");
        h.method_35951(24, () -> {
            h.method_46226(s.playerCmd("companions work on") == 1, "field work switch refused");
            s.aim(0.5, 0.5, 3.5);
            h.method_46226(SaddleWork.INSTANCE.isRiding(s.trainer, s.mount), "not riding before mine");
            h.method_46226(SaddleWork.INSTANCE.triggerPrimary(s.trainer) == 1, "saddle mine order refused");
        });
        boolean[] done = {false};
        for (int i = 26; i <= LIMIT; i++) {
            boolean last = i == LIMIT;
            h.method_35951(i, () -> {
                if (done[0]) return;
                if (s.is("block {0 0 3} air")) {
                    h.method_46226(SaddleWork.INSTANCE.isRiding(s.trainer, s.mount), "rider was dismounted");
                    done[0] = true;
                    h.method_36036();
                } else h.method_46226(!last, "stone was not mined from the saddle");
            });
        }
    }

    /** Riding a mount and pressing G with field work on chops an oak tree ahead. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 20, method_35933 = "saddle_chop")
    public void saddleChopsTreeAhead(class_4516 h) {
        var s = new RideScene(
            h,
            "arcanine level=40",
            List.of("tackle", "flamethrower"),
            "fill {0 0 3} {0 3 3} oak_log",
            "fill {-1 3 2} {1 4 4} oak_leaves keep"
        );
        h.method_35951(24, () -> {
            h.method_46226(s.playerCmd("companions work on") == 1, "field work switch refused");
            s.aim(0.5, 1.5, 3.5);
            h.method_46226(SaddleWork.INSTANCE.isRiding(s.trainer, s.mount), "not riding before chop");
            h.method_46226(SaddleWork.INSTANCE.triggerPrimary(s.trainer) == 1, "saddle chop order refused");
        });
        boolean[] done = {false};
        for (int i = 26; i <= LIMIT; i++) {
            boolean last = i == LIMIT;
            h.method_35951(i, () -> {
                if (done[0]) return;
                if (s.is("block {0 0 3} air")) {
                    h.method_46226(SaddleWork.INSTANCE.isRiding(s.trainer, s.mount), "rider was dismounted");
                    done[0] = true;
                    h.method_36036();
                } else h.method_46226(!last, "tree was not cut from the saddle");
            });
        }
    }

    /** Riding a mount and pressing G toward a hostile husk rams it without harming a nearby cow. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 20, method_35933 = "saddle_ram")
    public void saddleRamsHostileZombieOnly(class_4516 h) {
        var s = new RideScene(h, "arcanine level=40", List.of("tackle", "flamethrower"));
        var husk = h.method_36007(class_1299.field_6071, 4, 2, 4);
        husk.method_5977(true); // NoAI so it stays in front
        var cow = h.method_36007(class_1299.field_6085, 6, 2, 4);
        cow.method_5977(true);
        float cowHp = cow.method_6032();
        float huskHp = husk.method_6032();
        h.method_35951(24, () -> {
            s.aimAt(husk);
            h.method_46226(SaddleWork.INSTANCE.isRiding(s.trainer, s.mount), "not riding before ram");
            h.method_46226(SaddleWork.INSTANCE.triggerPrimary(s.trainer) == 1, "saddle ram order refused");
        });
        boolean[] done = {false};
        for (int i = 26; i <= LIMIT; i++) {
            boolean last = i == LIMIT;
            h.method_35951(i, () -> {
                if (done[0]) return;
                h.method_46226(cow.method_6032() == cowHp, "cow was hurt by saddle ram");
                if (husk.method_6032() < huskHp) {
                    h.method_46226(SaddleWork.INSTANCE.isRiding(s.trainer, s.mount), "rider was dismounted");
                    done[0] = true;
                    h.method_36036();
                } else h.method_46226(!last, "husk was not hurt by saddle ram");
            });
        }
    }

    /** Saddle field work refuses to mutate blocks inside protected ground. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 140, method_35933 = "saddle_protect")
    public void saddleProtectedGroundRefused(class_4516 h) {
        var s = new RideScene(h, "arcanine level=40", List.of("tackle", "flamethrower"), "setblock {0 0 3} iron_ore");
        var claimedPos = s.at.method_10069(0, 0, 3);
        CLAIMED.add(claimedPos);
        h.method_35951(24, () -> {
            h.method_46226(s.playerCmd("companions work on") == 1, "field work switch refused");
            s.aim(0.5, 0.5, 3.5);
            SaddleWork.INSTANCE.triggerPrimary(s.trainer);
        });
        h.method_35951(120, () -> {
            CLAIMED.remove(claimedPos);
            h.method_46226(s.is("block {0 0 3} iron_ore"), "protected iron ore was broken");
            h.method_36036();
        });
    }

    /** Canceling an active saddle order stops it cleanly before contact. */
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120, method_35933 = "saddle_cancel")
    public void saddleCancelStopsBeforeContact(class_4516 h) {
        var s = new RideScene(h, "arcanine level=40", List.of("tackle", "flamethrower"), "setblock {0 0 3} stone");
        h.method_35951(24, () -> {
            h.method_46226(s.playerCmd("companions work on") == 1, "field work switch refused");
            s.aim(0.5, 0.5, 3.5);
            h.method_46226(SaddleWork.INSTANCE.triggerPrimary(s.trainer) == 1, "saddle order should start");
        });
        h.method_35951(25, () -> h.method_46226(s.playerCmd("companions stop") == 1, "stop command refused"));
        h.method_35951(100, () -> {
            h.method_46226(s.is("block {0 0 3} stone"), "stone broke after order was canceled");
            h.method_36036();
        });
    }
}
