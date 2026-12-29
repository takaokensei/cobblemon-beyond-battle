package dev.companions.check;

import dev.companions.TraceBreathPolicy;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public class TraceBreathChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void quietElementalTracesGiveWayToMovementAndOrders(class_4516 h) {
        h.method_46226(TraceBreathPolicy.kind(java.util.Set.of("fire"), true).equals("fire"),
            "fire trace should show at night");
        h.method_46226(TraceBreathPolicy.kind(java.util.Set.of("fire"), false) == null,
            "fire trace should wait for night");
        h.method_46226("cold".equals(TraceBreathPolicy.kind(java.util.Set.of("ice"), false)),
            "ice partner should leave cold mist");
        h.method_46226("ghost".equals(TraceBreathPolicy.kind(java.util.Set.of("ghost"), false)),
            "ghost partner should leave edge wisps");
        h.method_46226(TraceBreathPolicy.shouldEmit(true, true, false), "quiet partner should be eligible");
        h.method_46226(!TraceBreathPolicy.shouldEmit(true, false, false), "moving partner should stay clear");
        h.method_46226(!TraceBreathPolicy.shouldEmit(true, true, true), "an order should win");
        h.method_36036();
    }
}
