package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LifeStaticTest {
    @Test fun onlyAReadyElectricPartnerInDryWeatherAndNearAConductorCanSpark() {
        assertTrue(StaticSparkPolicy.shouldSpark(true, true, true, true, 500, 500))
        assertFalse(StaticSparkPolicy.shouldSpark(false, true, true, true, 500, 0))
        assertFalse(StaticSparkPolicy.shouldSpark(true, false, true, true, 500, 0))
        assertFalse(StaticSparkPolicy.shouldSpark(true, true, false, true, 500, 0))
        assertFalse(StaticSparkPolicy.shouldSpark(true, true, true, false, 500, 0))
        assertFalse(StaticSparkPolicy.shouldSpark(true, true, true, true, 499, 500))
    }

    @Test fun cooldownVariesFromTwentyToFortyFiveSeconds() {
        assertEquals(500L, StaticSparkPolicy.nextAt(100, 0))
        assertEquals(1000L, StaticSparkPolicy.nextAt(100, 500))
        assertEquals(1000L, StaticSparkPolicy.nextAt(100, 900))
    }
}
