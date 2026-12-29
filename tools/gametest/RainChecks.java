package dev.companions.check;

import dev.companions.RainResponse;
import dev.companions.RainResponsePolicy;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

/** Runs the rain type rules in the real game test server. */
public final class RainChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void rainReactionsStartEndAndYield(class_4516 h) {
        h.method_46226(RainResponsePolicy.INSTANCE.choose(List.of("water"), true, true) == RainResponse.ENJOY,
                "water partner should enjoy exposed rain");
        h.method_46226(RainResponsePolicy.INSTANCE.choose(List.of("grass"), true, true) == RainResponse.ENJOY,
                "grass partner should enjoy exposed rain");
        h.method_46226(RainResponsePolicy.INSTANCE.choose(List.of("fire"), true, true) == RainResponse.SEEK_SHELTER,
                "fire partner should seek shelter in exposed rain");
        h.method_46226(RainResponsePolicy.INSTANCE.choose(List.of("water"), true, false) == RainResponse.NONE,
                "sheltered partner should not react");
        h.method_46226(RainResponsePolicy.INSTANCE.choose(List.of("fire"), false, true) == RainResponse.NONE,
                "dry weather should end the reaction");
        h.method_46226(RainResponsePolicy.INSTANCE.choose(List.of("fire"), true, true, true) == RainResponse.NONE,
                "an explicit order should take priority");
        h.method_36036();
    }
}
