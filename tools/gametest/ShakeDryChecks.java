package dev.companions.check;

import dev.companions.life.ShakeDryPolicy;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.*;

/** Exercises the wet-to-dry reaction rule in the real game test server. */
public final class ShakeDryChecks {
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void shakeStartsAfterDryingAndYieldsToOrders(class_4516 h) {
        h.method_46226(ShakeDryPolicy.INSTANCE.shouldReact(true, false, false, true, true),
                "free non-Water partner should shake after drying");
        h.method_46226(!ShakeDryPolicy.INSTANCE.shouldReact(false, false, false, true, true),
                "dry partner should not shake without a wet interval");
        h.method_46226(!ShakeDryPolicy.INSTANCE.shouldReact(true, true, false, true, true),
                "partner should not shake while still wet");
        h.method_46226(!ShakeDryPolicy.INSTANCE.shouldReact(true, false, true, true, true),
                "Water partner should not shake");
        h.method_46226(!ShakeDryPolicy.INSTANCE.shouldReact(true, false, false, false, true),
                "an active order should take priority");
        h.method_46226(!ShakeDryPolicy.INSTANCE.shouldReact(true, false, false, true, false),
                "cooldown should prevent another shake");
        h.method_36036();
    }
}
