package dev.companions.check;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import dev.companions.CastFrame;
import dev.companions.PartnerPresence;
import dev.companions.Pastime;
import dev.companions.Viewers;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.impl.networking.server.ServerNetworkingImpl;
import net.minecraft.*;

/**
 * Two-player server check:
 * 1. Both players receive the same move frames, gestures, and snowstorm effects.
 * 2. Each player only commands (and pets) their own partner; one player cannot cancel the other's order.
 * 3. One player disconnecting mid-order cancels their session cleanly, notifies the other player, and leaves
 *    the remaining player's partner working normally.
 */
public class TwoPlayersChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 160)
    public void twoPlayersShareMovesGesturesEffectsAndSurviveDisconnect(class_4516 h) {
        FieldChecks.floor(h, 13, 13);
        var world = h.method_35943();
        var server = world.method_8503();

        var playerA = h.method_51891();
        var playerB = h.method_51891();
        playerA.method_7336(class_1934.field_9215); // Survival
        playerB.method_7336(class_1934.field_9215); // Survival
        pretendModInstalled(playerA);
        pretendModInstalled(playerB);

        var base = h.method_36052(new class_2338(5, 2, 2));
        playerA.method_5808(base.method_10263() + 0.5, base.method_10264(), base.method_10260() + 0.5, 0f, 0f);
        playerB.method_5808(base.method_10263() + 3.5, base.method_10264(), base.method_10260() + 0.5, 0f, 0f);

        PokemonEntity partnerA = FieldChecks.spawnPartner(
            h, playerA,
            new class_243(base.method_10263() + 0.5, base.method_10264(), base.method_10260() + 2.0),
            "charmeleon level=40", List.of("flamethrower")
        );
        partnerA.getPokemon().setNickname(class_2561.method_43470("Blaze"));

        PokemonEntity partnerB = FieldChecks.spawnPartner(
            h, playerB,
            new class_243(base.method_10263() + 3.5, base.method_10264(), base.method_10260() + 2.0),
            "pikachu level=40", List.of("thunderbolt")
        );
        partnerB.getPokemon().setNickname(class_2561.method_43470("Spark"));

        // Place a target block 6 blocks ahead of playerA (+z) and aim playerA at it.
        var targetPos = base.method_10069(0, 1, 6);
        try {
            server.method_3734().method_9235().execute(
                "setblock " + targetPos.method_10263() + " " + targetPos.method_10264() + " " + targetPos.method_10260() + " minecraft:stone",
                server.method_3739().method_9217()
            );
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        var aim = new class_243(targetPos.method_10263() + 0.5, targetPos.method_10264() + 0.5, targetPos.method_10260() + 0.5)
            .method_1020(playerA.method_33571());
        playerA.method_36456((float) Math.toDegrees(Math.atan2(-aim.field_1352, aim.field_1350)));
        playerA.method_36457((float) -Math.toDegrees(Math.atan2(aim.field_1351, Math.hypot(aim.field_1352, aim.field_1350))));

        var aMoveActions = new HashSet<UUID>();
        var bMoveActions = new HashSet<UUID>();
        var bCanceledActions = new HashSet<UUID>();
        var gestureRecipients = new ArrayList<Set<UUID>>();
        var effectRecipients = new ArrayList<Set<UUID>>();

        Viewers.onCastFrameSent = (recipient, frame) -> {
            if (frame.getActorId() == partnerA.method_5628()) {
                if (recipient.method_5667().equals(playerA.method_5667())) {
                    aMoveActions.add(frame.getAction());
                } else if (recipient.method_5667().equals(playerB.method_5667())) {
                    bMoveActions.add(frame.getAction());
                    if (frame.getCanceled()) bCanceledActions.add(frame.getAction());
                }
            }
            return kotlin.Unit.INSTANCE;
        };
        Viewers.onGestureBroadcast = (actorId, clips, recipients) -> {
            if (actorId == partnerA.method_5628()) {
                var ids = new HashSet<UUID>();
                for (var r : recipients) ids.add(r.method_5667());
                gestureRecipients.add(ids);
            }
            return kotlin.Unit.INSTANCE;
        };
        Viewers.onEffectBroadcast = (actorId, effect, recipients) -> {
            if (actorId == partnerA.method_5628()) {
                var ids = new HashSet<UUID>();
                for (var r : recipients) ids.add(r.method_5667());
                effectRecipients.add(ids);
            }
            return kotlin.Unit.INSTANCE;
        };

        h.method_35951(25, () -> {
            try {
                // 1. Ownership isolation: playerB cannot pet or command playerA's partner.
                gestureRecipients.clear(); // Idle gestures of the first second are not the point here.
                var wrongPet = UseEntityCallback.EVENT.invoker().interact(playerB, world, class_1268.field_5808, partnerA, null);
                h.method_46226(wrongPet == class_1269.field_5811, "other player should not be able to pet partnerA");
                h.method_46226(gestureRecipients.isEmpty(), "other player petting partnerA must not emit gestures");
                h.method_46226(FieldChecks.order(playerB, "Blaze flamethrower") == 0, "playerB must not command playerA's partner by name");

                // 2. Both players see the same gestures and snowstorm effects from partnerA.
                var presence = new PartnerPresence(playerA, partnerA);
                FieldChecks.settle(partnerA);
                FieldChecks.settle(partnerB);
                presence.idleReaction(Pastime.VISIT);
                h.method_46226(!gestureRecipients.isEmpty(), "partnerA gesture was not broadcast");
                h.method_46226(
                    gestureRecipients.stream().anyMatch(s -> s.contains(playerA.method_5667()) && s.contains(playerB.method_5667())),
                    "both players must receive partnerA's gesture"
                );
                h.method_46226(
                    effectRecipients.stream().anyMatch(s -> s.contains(playerA.method_5667()) && s.contains(playerB.method_5667())),
                    "both players must receive partnerA's snowstorm effect"
                );

                // 3. PlayerA starts a move; playerB starts their own stay order and tries to cancel.
                h.method_46226(FieldChecks.order(playerA, "flamethrower") == 1, "playerA flamethrower order refused");
                h.method_46226(FieldChecks.order(playerB, "fica") == 1, "playerB stay order refused");
                // PlayerB canceling their own order must not cancel playerA's move.
                FieldChecks.order(playerB, "para");
                h.method_46226(bCanceledActions.isEmpty(), "playerB canceling must not cancel playerA's active move");
            } catch (Exception e) {
                Viewers.clearTestHooks();
                throw new RuntimeException(e);
            }
        });

        h.method_35951(30, () -> {
            try {
                // Both players must have received the same active move CastFrame from partnerA.
                h.method_46226(!aMoveActions.isEmpty(), "playerA did not receive CastFrame for partnerA");
                h.method_46226(
                    aMoveActions.stream().anyMatch(bMoveActions::contains),
                    "playerB did not receive the same CastFrame action as playerA"
                );

                // 4. PlayerA disconnects in the middle of the active move.
                ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(playerA.field_13987, server);

                // PlayerB must receive the cancel frame so no stuck beam/effect remains on their screen.
                h.method_46226(
                    aMoveActions.stream().anyMatch(bCanceledActions::contains),
                    "playerB did not receive cancel CastFrame when playerA disconnected mid-order"
                );

                // PlayerB's own partner still works normally after playerA leaves.
                h.method_46226(FieldChecks.order(playerB, "vem") == 1, "playerB could not command partnerB after playerA disconnected");
            } catch (Exception e) {
                Viewers.clearTestHooks();
                throw new RuntimeException(e);
            }
        });

        // Let several ticks run after disconnect to verify no crash or lingering state error.
        h.method_35951(45, () -> {
            Viewers.clearTestHooks();
            h.method_36036();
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
