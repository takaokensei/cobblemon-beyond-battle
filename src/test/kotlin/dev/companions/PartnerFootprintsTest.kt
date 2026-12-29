package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerFootprintsTest {
    @Test fun stepsNeedAHeavyGroundedPartnerAndEnoughSpacing() {
        assertTrue(FootprintRules.shouldLeave(1.0, true, 0.25, 5))
        assertFalse(FootprintRules.shouldLeave(0.94, true, 0.25, 5))
        assertFalse(FootprintRules.shouldLeave(1.0, false, 0.25, 5))
        assertFalse(FootprintRules.shouldLeave(1.0, true, 0.19, 5))
        assertFalse(FootprintRules.shouldLeave(1.0, true, 0.25, 4))
    }
}
