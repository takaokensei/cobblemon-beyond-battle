package dev.companions

import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DivePolicyTest {

    @Test
    fun acceptsWaterTypeCaseInsensitively() {
        assertTrue(DivePolicy.isWaterType(listOf("water")))
        assertTrue(DivePolicy.isWaterType(listOf("normal", "Water")))
        assertFalse(DivePolicy.isWaterType(listOf("fire", "flying")))
    }

    @Test
    fun bubbleAndRescueThresholdsBehaveCleanly() {
        assertFalse(DivePolicy.needsRescue(airSupply = 200, maxAirSupply = 300, submerged = true))
        assertTrue(DivePolicy.needsRescue(airSupply = 90, maxAirSupply = 300, submerged = true))
        assertFalse(DivePolicy.needsRescue(airSupply = 40, maxAirSupply = 300, submerged = false))

        assertTrue(DivePolicy.shouldGiveBubble(ticksSinceLast = 20, distance = 3.5, submerged = true))
        assertFalse(DivePolicy.shouldGiveBubble(ticksSinceLast = 19, distance = 3.5, submerged = true))
        assertFalse(DivePolicy.shouldGiveBubble(ticksSinceLast = 25, distance = 6.0, submerged = true))
        assertFalse(DivePolicy.shouldGiveBubble(ticksSinceLast = 25, distance = 2.0, submerged = false))

        assertEquals(135, DivePolicy.nextAir(90, 300))
        assertEquals(300, DivePolicy.nextAir(290, 300))
        assertTrue(DivePolicy.shouldResetRescue(airSupply = 210, submerged = true))
        assertTrue(DivePolicy.shouldResetRescue(airSupply = 20, submerged = false))
    }

    @Test
    fun leadPointProjectsForwardAndRespectsStopConditions() {
        val (lx, ly, lz) = DivePolicy.computeLeadPoint(0.0, 60.0, 0.0, 0.0, 0.0, 1.0)
        assertEquals(0.0, lx, 1e-6)
        assertEquals(60.0, ly, 1e-6)
        assertEquals(DivePolicy.ESCORT_LEAD_DISTANCE, lz, 1e-6)

        val (_, dy, dz) = DivePolicy.computeLeadPoint(0.0, 60.0, 0.0, 0.0, -5.0, 1.0)
        assertTrue(dy < 60.0)
        assertTrue(hypot(dy - 60.0, dz) > 0.0)

        assertFalse(DivePolicy.shouldStop(trainerAlive = true, sameLevel = true, partnerReady = true, distance = 8.0, dryTicks = 120))
        assertTrue(DivePolicy.shouldStop(trainerAlive = true, sameLevel = true, partnerReady = true, distance = 8.0, dryTicks = 121))
        assertTrue(DivePolicy.shouldStop(trainerAlive = true, sameLevel = true, partnerReady = true, distance = 23.0, dryTicks = 0))
    }
}
