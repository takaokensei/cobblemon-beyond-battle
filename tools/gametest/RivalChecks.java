package dev.companions.check;

import dev.companions.RivalPhase;
import dev.companions.RivalryRules;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

/** Server-side checks for rivalry eligibility, pacing, and order priority. */
public class RivalChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void rivalryIsBriefAndYieldsToOrders(class_4516 h) {
        h.method_46226(RivalryRules.canStart("brave", "adamant", true, 9.0), "confident nearby pair should start");
        h.method_46226(!RivalryRules.canStart("calm", "adamant", true, 9.0), "calm nature should not start rivalry");
        h.method_46226(RivalryRules.canContinue(true, false, 9.0), "scene should continue while both partners are ready");
        h.method_46226(!RivalryRules.canContinue(true, true, 9.0), "trainer order did not win");
        h.method_46226(RivalryRules.phase(43) == RivalPhase.DONE, "scene did not end");
        h.method_36036();
    }
}
