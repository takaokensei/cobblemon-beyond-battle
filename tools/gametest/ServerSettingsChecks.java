package dev.companions.check;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.CastFrame;
import dev.companions.RangePolicy;
import dev.companions.ServerSettings;
import dev.companions.work.FieldPlan;
import dev.companions.work.FieldSwitch;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.server.ServerNetworkingImpl;
import net.minecraft.*;

/**
 * Verifies that ServerSettings changes live server behavior for reach, cooldowns, and allowed work,
 * and falls back cleanly on malformed values without stopping the server.
 */
public class ServerSettingsChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 120)
    public void serverSettingsEnforcesReachCooldownWorkAndSafeFallback(class_4516 h) {
        FieldChecks.floor(h, 11, 13);
        var trainer = h.method_51891();
        trainer.method_7336(class_1934.field_9215); // Survival
        var base = h.method_36052(new class_2338(5, 2, 1));
        trainer.method_5808(base.method_10263() + 0.5, base.method_10264(), base.method_10260() + 0.5, 0f, 0f);
        pretendModInstalled(trainer);
        PokemonEntity partner = FieldChecks.spawnPartner(
            h,
            trainer,
            new class_243(base.method_10263() + 2.0, base.method_10264(), base.method_10260() + 1.5),
            "charmeleon",
            List.of("flamethrower")
        );

        // Place an ice block 5 blocks ahead of the trainer (+z) at chest/eye height.
        var icePos = base.method_10069(0, 1, 5);
        try {
            var server = h.method_35943().method_8503();
            var src = server.method_3739().method_9217();
            server.method_3734().method_9235().execute("gamerule companionsFieldWork true", src);
            server.method_3734().method_9235().execute(
                "setblock " + icePos.method_10263() + " " + icePos.method_10264() + " " + icePos.method_10260() + " minecraft:ice",
                src
            );
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }

        // Aim trainer directly at the ice block.
        var target = new class_243(icePos.method_10263() + 0.5, icePos.method_10264() + 0.5, icePos.method_10260() + 0.5)
            .method_1020(trainer.method_33571());
        trainer.method_36456((float) Math.toDegrees(Math.atan2(-target.field_1352, target.field_1350)));
        trainer.method_36457((float) -Math.toDegrees(Math.atan2(target.field_1351, Math.hypot(target.field_1352, target.field_1350))));

        h.method_35951(25, () -> {
            try {
                // 1. Bad config file falls back to defaults with clear warning lines and never throws.
                var tmp = Files.createTempFile("companions-bad-server-settings", ".json");
                try {
                    Files.writeString(tmp, "{\"reach\":{\"trainerAimBlocks\":-10},\"cooldowns\":{\"moveScale\":\"bad\"},\"work\":{\"allowed\":\"yes\"}}");
                    var warnings = new ArrayList<String>();
                    var loaded = ServerSettings.load(tmp, msg -> {
                        warnings.add(msg);
                        return kotlin.Unit.INSTANCE;
                    });
                    h.method_46226(loaded.getTrainerAimBlocks() == ServerSettings.DEFAULT_TRAINER_AIM_BLOCKS, "bad aim reach did not fall back");
                    h.method_46226(loaded.getMoveCooldownScale() == ServerSettings.DEFAULT_MOVE_COOLDOWN_SCALE, "bad move scale did not fall back");
                    h.method_46226(loaded.getWorkAllowed(), "bad work.allowed did not fall back");
                    h.method_46226(warnings.size() == 3, "expected 3 clear warnings for 3 bad keys, got " + warnings.size());
                } finally {
                    Files.deleteIfExists(tmp);
                }

                // 2. Disabling all field work in server settings blocks FieldSwitch even when the game rule is true.
                ServerSettings.apply(new ServerSettings.Values(16.0, 22.0, 1.0, 1.0, 0, false, Set.of()));
                h.method_46226(!FieldSwitch.INSTANCE.allowed(trainer), "work.allowed=false must block FieldSwitch.allowed");
                h.method_46226(FieldSwitch.INSTANCE.choose(trainer, true) == 0, "work.allowed=false must refuse FieldSwitch.choose");

                // 3. Disabling only "fire" blocks melting ice with Charmeleon, while leaving FieldSwitch allowed.
                ServerSettings.apply(new ServerSettings.Values(16.0, 22.0, 1.0, 1.0, 0, true, Set.of("fire")));
                h.method_46226(FieldSwitch.INSTANCE.allowed(trainer), "work.allowed=true should allow FieldSwitch");
                var blockedPlan = FieldPlan.Companion.make(trainer, List.of(partner), false);
                h.method_46226(blockedPlan instanceof FieldPlan.Refused, "disabled fire work type should be refused");
                h.method_46226("not_allowed".equals(((FieldPlan.Refused) blockedPlan).getKey()), "disabled work type should report not_allowed");

                // 4. Shortening trainerAimBlocks to 3.0 puts the ice block at 5 blocks out of aim reach.
                ServerSettings.apply(new ServerSettings.Values(3.0, 22.0, 2.0, 0.5, 45, true, Set.of()));
                h.method_46226(RangePolicy.INSTANCE.getTRAINER_AIM_RANGE() == 3.0, "RangePolicy did not reflect trainerAimBlocks");
                var shortPlan = FieldPlan.Companion.make(trainer, List.of(partner), false);
                h.method_46226(shortPlan instanceof FieldPlan.Refused, "ice 5 blocks away should be out of 3-block aim reach");

                // 5. Cooldown scaling and floor apply to both moves and work.
                h.method_46226(ServerSettings.cooldownTicks(30, false) == 60, "moveScale=2.0 should scale 30 ticks to 60");
                h.method_46226(ServerSettings.cooldownTicks(40, true) == 45, "minTicks=45 should floor scaled work cooldown");

                // 6. Restoring 16-block reach allows planning the fire melt on the ice block.
                ServerSettings.reset();
                var readyPlan = FieldPlan.Companion.make(trainer, List.of(partner), false);
                h.method_46226(readyPlan instanceof FieldPlan.Ready, "default reach should allow melting ice 5 blocks away");

                h.method_36036();
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                ServerSettings.reset();
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static void pretendModInstalled(class_3222 player) {
        try {
            var addon = ServerNetworkingImpl.getAddon(player.field_13987);
            var channels = addon.getClass().getSuperclass().getDeclaredField("sendableChannels");
            channels.setAccessible(true);
            ((Set<class_2960>) channels.get(addon)).add(CastFrame.Companion.getTYPE().comp_2242());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not register CastFrame on mock client", e);
        }
    }
}
