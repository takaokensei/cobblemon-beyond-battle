package dev.companions.check;

import dev.companions.WildGreetingEncounter;
import dev.companions.WildGreetingRules;
import dev.companions.WildGreetingStep;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

public final class WildNeighborChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void greetingAnswersOrYields(class_4516 h) {
        h.method_46226(WildGreetingRules.canStart(true, true, true, true, true, true, true, true, false),
            "ready partner should greet a visible calm relative");
        var answer = new WildGreetingEncounter(20L, true);
        h.method_46226(answer.advance(10L, true, true) == WildGreetingStep.WAITING, "greeting should begin before reply");
        h.method_46226(answer.advance(20L, true, true) == WildGreetingStep.ANSWER, "calm neighbor should answer later");
        h.method_46226(answer.advance(21L, true, true) == WildGreetingStep.ENDED, "greeting should end once");

        var interrupted = new WildGreetingEncounter(20L, true);
        h.method_46226(interrupted.advance(10L, true, true) == WildGreetingStep.WAITING, "second greeting should begin");
        h.method_46226(interrupted.advance(11L, false, true) == WildGreetingStep.INTERRUPTED, "trainer order should take over");
        h.method_46226(interrupted.advance(20L, true, true) == WildGreetingStep.ENDED, "interrupted reply must not replay");
        h.method_36036();
    }
}
