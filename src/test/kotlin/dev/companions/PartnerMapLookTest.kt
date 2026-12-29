package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerMapLookTest {
    @Test
    fun mapLookIsCuriousNearbyIdleAndCooldownGated() {
        assertTrue(PartnerMapLook.curious("naive"))
        assertTrue(PartnerMapLook.eligible(35.9, true, true, true))
        assertFalse(PartnerMapLook.eligible(36.1, true, true, true))
        assertFalse(PartnerMapLook.eligible(1.0, false, true, true))
        assertFalse(PartnerMapLook.eligible(1.0, true, false, true))
        assertFalse(PartnerMapLook.eligible(1.0, true, true, false))
    }
}
