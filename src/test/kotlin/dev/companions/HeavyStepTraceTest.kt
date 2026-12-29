package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HeavyStepTraceTest {
    @Test
    fun onlyLargePartnersTremblePlants() {
        assertFalse(HeavyStepTrace.shouldEmit(HeavyStepTrace.MIN_WIDTH - 0.01, grassy = true, flowers = false))
        assertFalse(HeavyStepTrace.shouldEmit(1.8, grassy = false, flowers = false))
        assertTrue(HeavyStepTrace.shouldEmit(HeavyStepTrace.MIN_WIDTH, grassy = true, flowers = false))
        assertTrue(HeavyStepTrace.shouldEmit(1.8, grassy = false, flowers = true))
    }
}
