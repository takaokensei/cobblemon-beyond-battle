package dev.companions.life

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerLeavesTest {
    @Test fun dropsNeedLeafContactMovementAndAnAvailablePartner() {
        assertTrue(PartnerLeavesPolicy.canStart(true, true, true, true, 20, 20))
        assertFalse(PartnerLeavesPolicy.canStart(false, true, true, true, 20, 0))
        assertFalse(PartnerLeavesPolicy.canStart(true, false, true, true, 20, 0))
        assertFalse(PartnerLeavesPolicy.canStart(true, true, false, true, 20, 0))
        assertFalse(PartnerLeavesPolicy.canStart(true, true, true, false, 20, 0))
        assertFalse(PartnerLeavesPolicy.canStart(true, true, true, true, 19, 20))
    }

    @Test fun cooldownVariesFromThirtyToFiftySeconds() {
        assertEquals(700L, PartnerLeavesPolicy.nextAt(100, 0))
        assertEquals(1100L, PartnerLeavesPolicy.nextAt(100, 400))
        assertEquals(1100L, PartnerLeavesPolicy.nextAt(100, 900))
    }
}
