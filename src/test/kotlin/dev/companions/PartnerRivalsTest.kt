package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerRivalsTest {
    @Test fun onlyConfidentPartnersStartCloseAndReady() {
        assertTrue(RivalryRules.canStart("Brave", "Adamant", true, 9.0))
        assertFalse(RivalryRules.canStart("Calm", "Adamant", true, 9.0))
        assertFalse(RivalryRules.canStart("Brave", "Adamant", false, 9.0))
        assertFalse(RivalryRules.canStart("Brave", "Adamant", true, 30.0))
    }

    @Test fun theSceneMovesFromStaringToShowingOffThenLooksAway() {
        assertEquals(RivalPhase.STARE, RivalryRules.phase(0))
        assertEquals(RivalPhase.SHOW_OFF, RivalryRules.phase(12))
        assertEquals(RivalPhase.LOOK_AWAY, RivalryRules.phase(28))
        assertEquals(RivalPhase.DONE, RivalryRules.phase(43))
    }

    @Test fun anOrderInterruptsTheScene() {
        assertTrue(RivalryRules.canContinue(ready = true, ordered = false, distanceSquared = 9.0))
        assertFalse(RivalryRules.canContinue(ready = true, ordered = true, distanceSquared = 9.0))
    }
}
