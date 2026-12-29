package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerFindPolicyTest {
    @Test
    fun `arrow only hides for a tracked partner in clear view`() {
        assertFalse(PartnerFindPolicy.shouldShow(true, true, 1.0))
        assertTrue(PartnerFindPolicy.shouldShow(false, false, 1.0))
        assertTrue(PartnerFindPolicy.shouldShow(true, false, 1.0))
        assertTrue(PartnerFindPolicy.shouldShow(true, true, 0.5))
        assertTrue(PartnerFindPolicy.shouldShow(true, true, Double.NaN))
    }
}
