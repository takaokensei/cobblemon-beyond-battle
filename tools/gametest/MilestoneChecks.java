package dev.companions.check;

import dev.companions.CompanionMilestones;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;
import java.util.List;

/** Server-side smoke check for the player-facing partner milestone tree. */
public class MilestoneChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void awardsPartnerMilestonesAndRequiresEveryType(class_4516 h) {
        class_3222 player = h.method_51891();
        CompanionMilestones.firstOrder(player);
        h.method_46226(CompanionMilestones.isComplete(player, "first_order"), "first order did not complete");

        CompanionMilestones.firstTree(player);
        CompanionMilestones.fullCharge(player);
        CompanionMilestones.firstDefense(player);
        h.method_46226(CompanionMilestones.isComplete(player, "first_tree"), "first tree did not complete");
        h.method_46226(CompanionMilestones.isComplete(player, "full_charge"), "full charge did not complete");
        h.method_46226(CompanionMilestones.isComplete(player, "first_defense"), "first defense did not complete");

        List<String> types = List.of("bug", "dark", "dragon", "electric", "fairy", "fighting", "fire", "flying", "ghost",
                "grass", "ground", "ice", "normal", "poison", "psychic", "rock", "steel", "water");
        CompanionMilestones.observeTypes(player, types.subList(0, types.size() - 1));
        h.method_46226(!CompanionMilestones.isComplete(player, "every_type"), "type milestone completed too early");
        CompanionMilestones.observeTypes(player, types.subList(types.size() - 1, types.size()));
        h.method_46226(CompanionMilestones.isComplete(player, "every_type"), "all partner types did not complete");
        h.method_36036();
    }
}
