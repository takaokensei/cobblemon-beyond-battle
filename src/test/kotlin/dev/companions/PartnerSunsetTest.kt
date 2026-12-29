package dev.companions

import dev.companions.life.SunsetPolicy
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerSunsetTest {
    @Test
    fun `watch is offered only during dusk with a clear view to an unused partner`() {
        assertFalse(SunsetPolicy.shouldWatch(11_999, true, true, false))
        assertTrue(SunsetPolicy.shouldWatch(12_000, true, true, false))
        assertTrue(SunsetPolicy.shouldWatch(12_599, true, true, false))
        assertFalse(SunsetPolicy.shouldWatch(12_600, true, true, false))
        assertFalse(SunsetPolicy.shouldWatch(12_100, false, true, false))
        assertFalse(SunsetPolicy.shouldWatch(12_100, true, false, false))
        assertFalse(SunsetPolicy.shouldWatch(12_100, true, true, true))
        assertTrue(SunsetPolicy.shouldWatch(36_100, true, true, false))
    }
}
