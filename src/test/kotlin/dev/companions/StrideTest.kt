package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StrideTest {
    @Test
    fun feetAlternateWithDistanceAndStopAtRest() {
        val walk = Stride(0.0, 0.0)
        val steps = (1..16).mapNotNull { walk.advance(it / 10.0, 0.0, 1.0, false) }
        assertEquals(listOf(-1, 1), steps.map { it.side })
        assertEquals(1.0, steps.first().forwardX)
        repeat(20) { assertNull(walk.advance(1.6, 0.0, 1.0, false)) }
    }

    @Test
    fun waterSplashesImmediatelyAndDriesOverFiveSteps() {
        val walk = Stride(0.0, 0.0)
        assertEquals(5, walk.advance(0.1, 0.0, 1.0, true)?.wetness)
        assertEquals(listOf(5, 4, 3, 2, 1, 0),
            (1..6).map { walk.advance(0.1, it.toDouble(), 1.0, false)?.wetness })
        walk.advance(0.2, 6.0, 1.0, true)
        assertNull(walk.advance(15.0, 6.0, 1.0, false))
        assertEquals(0, walk.advance(16.0, 6.0, 1.0, false)?.wetness)
    }
}
