package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PartnerStatusHintPolicyTest {
    @Test fun onlyMarksPartnersBeyondOrderRangeOrResting() {
        val rangeSquared = RangePolicy.PARTNER_CONTROL_RANGE * RangePolicy.PARTNER_CONTROL_RANGE
        assertNull(PartnerStatusHintPolicy.choose(0.0, resting = false))
        assertNull(PartnerStatusHintPolicy.choose(rangeSquared, resting = false))
        assertEquals(PartnerStatusHint.TOO_FAR, PartnerStatusHintPolicy.choose(rangeSquared + 0.01, resting = false))
        assertEquals(PartnerStatusHint.RESTING, PartnerStatusHintPolicy.choose(2.0, resting = true))
        assertEquals(PartnerStatusHint.RESTING, PartnerStatusHintPolicy.choose(rangeSquared + 1.0, resting = true))
    }
}
