package dev.companions.check;

import dev.companions.FootprintRules;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

/** Server smoke check for the conditions that produce a visible footprint. */
public class FootprintChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void softGroundAndHeavyStepsAreRequired(class_4516 h) {
        h.method_46226(FootprintRules.shouldLeave(1.1, true, 0.3, 6), "heavy grounded step should leave a mark");
        h.method_46226(!FootprintRules.shouldLeave(0.7, true, 0.3, 6), "small partner left a mark");
        h.method_46226(!FootprintRules.shouldLeave(1.1, false, 0.3, 6), "airborne partner left a mark");
        h.method_46226(!FootprintRules.shouldLeave(1.1, true, 0.1, 6), "idle partner left a mark");
        h.method_36036();
    }
}
