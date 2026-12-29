package dev.companions

import dev.companions.life.FishingWatchPolicy
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FishingWatchTest {
    @Test
    fun startsOnlyForAReadyCalmNearbyPartnerWithAFreeTurn() {
        assertTrue(FishingWatchPolicy.canStart(true, true, true, true))
        assertFalse(FishingWatchPolicy.canStart(false, true, true, true))
        assertFalse(FishingWatchPolicy.canStart(true, false, true, true))
        assertFalse(FishingWatchPolicy.canStart(true, true, false, true))
        assertFalse(FishingWatchPolicy.canStart(true, true, true, false))
    }

    @Test
    fun onlyAQuickDownwardTugCountsAsABite() {
        assertTrue(FishingWatchPolicy.bit(0.02, -0.2))
        assertFalse(FishingWatchPolicy.bit(-0.04, -0.12))
        assertFalse(FishingWatchPolicy.bit(0.02, -0.13))
        assertFalse(FishingWatchPolicy.bit(0.02, 0.2))
    }
}
