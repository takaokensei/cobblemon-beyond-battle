package dev.companions.check;

import dev.companions.VillageMannersPhase;
import dev.companions.VillageMannersRules;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

/** Checks that the village visit starts, reaches its gentle pause, ends, and yields to orders. */
public class VillageChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void villageVisitApproachesPausesAndYields(class_4516 h) {
        h.method_46226(VillageMannersRules.canStart(true, true, true, true, 25.0), "calm nearby partner did not start");
        h.method_46226(VillageMannersRules.phase(0, true, false, true, 25.0) == VillageMannersPhase.APPROACH,
            "partner did not approach at a gentle pace");
        h.method_46226(VillageMannersRules.phase(20, true, false, true, 9.0) == VillageMannersPhase.WATCH,
            "partner did not stop at a respectful distance");
        h.method_46226(VillageMannersRules.phase(20, true, true, true, 9.0) == VillageMannersPhase.INTERRUPTED,
            "trainer order did not interrupt the visit");
        h.method_46226(VillageMannersRules.phase(60, true, false, true, 9.0) == VillageMannersPhase.DONE,
            "visit did not end");
        h.method_36036();
    }
}
