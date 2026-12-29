package dev.companions

import kotlin.test.*

class SurfRideTest {
    private fun duration(power: Float, water: Boolean): Int {
        val distance = SurfDistance(power)
        var ticks = 0
        while (distance.spend(water)) ticks++
        return ticks
    }

    @Test fun waterLastsThreeTimesAsLongAtEveryCharge() {
        for (power in listOf(0f, 0.5f, 1f)) {
            assertEquals(duration(power, false) * 3, duration(power, true))
        }
        assertEquals(20, duration(0f, false))
        assertEquals(90, duration(1f, true))
        assertEquals(30, duration(2f, false))
    }

    @Test fun crossingTheShoreNeverRestartsTheRide() {
        val distance = SurfDistance(0f)
        repeat(10) { assertTrue(distance.spend(false)) }
        repeat(15) { assertTrue(distance.spend(true)) }
        repeat(5) { assertTrue(distance.spend(false)) }
        assertFalse(distance.spend(true))
        assertFalse(distance.spend(false))
    }
}
