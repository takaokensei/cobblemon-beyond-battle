package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CompanionMilestonesTest {
    @Test fun fullChargeUsesTheMoveHoldThreshold() {
        val threshold = Timing.HOLD_TAP_TICKS + Timing.HOLD_FULL_TICKS
        assertFalse(CompanionMilestoneRules.isFullCharge(threshold - 1))
        assertTrue(CompanionMilestoneRules.isFullCharge(threshold))
    }

    @Test fun typeCriteriaAreNormalizedAndLimitedToKnownTypes() {
        assertEquals(setOf("fire", "water"), CompanionMilestoneRules.typeCriteria(listOf("Fire", "water", "unknown", "FIRE")))
        assertEquals(18, CompanionMilestoneRules.allTypes.size)
    }
}
