package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TraceBubblesTest {
    @Test fun idleBreathingIsGentleAndHurryingMakesMoreBubblesMoreOften() {
        assertEquals(12, BubbleTracePolicy.interval(false))
        assertEquals(2, BubbleTracePolicy.count(false))
        assertEquals(5, BubbleTracePolicy.interval(true))
        assertEquals(4, BubbleTracePolicy.count(true))
        assertTrue(BubbleTracePolicy.shouldEmit(true, true, 24, false))
        assertFalse(BubbleTracePolicy.shouldEmit(true, true, 25, false))
        assertTrue(BubbleTracePolicy.shouldEmit(true, true, 25, true))
    }

    @Test fun breathPulsesStopOutsideWaterOrWhenThePartnerIsUnavailable() {
        assertFalse(BubbleTracePolicy.shouldEmit(false, true, 24, false))
        assertFalse(BubbleTracePolicy.shouldEmit(true, false, 24, false))
        assertTrue(BubbleTracePolicy.shouldEmit(true, true, 24, false))
    }
}
