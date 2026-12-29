package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LandingTracePolicyTest {
    @Test
    fun largeFlyerLandingEmitsOneAmbientCueOnlyWhenNoOrderIsActive() {
        assertTrue(LandingTracePolicy.shouldEmit(4, 0.9, largeFlyer = true, orderActive = false))
        assertFalse(LandingTracePolicy.shouldEmit(3, 1.4, largeFlyer = true, orderActive = false))
        assertFalse(LandingTracePolicy.shouldEmit(8, 0.89, largeFlyer = true, orderActive = false))
        assertFalse(LandingTracePolicy.shouldEmit(8, 1.4, largeFlyer = false, orderActive = false))
        assertFalse(LandingTracePolicy.shouldEmit(8, 1.4, largeFlyer = true, orderActive = true))
    }
}
