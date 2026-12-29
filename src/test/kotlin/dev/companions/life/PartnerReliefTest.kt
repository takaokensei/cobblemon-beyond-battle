package dev.companions.life

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerReliefTest {
    @Test fun onlyAnIncreaseAfterTheBaselineCountsAsATotemSave() {
        assertFalse(TotemReliefPolicy.activated(null, 1))
        assertFalse(TotemReliefPolicy.activated(4, 4))
        assertFalse(TotemReliefPolicy.activated(4, 3))
        assertTrue(TotemReliefPolicy.activated(4, 5))
    }
}
