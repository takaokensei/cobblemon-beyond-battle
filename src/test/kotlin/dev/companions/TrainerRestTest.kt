package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrainerRestTest {
    private val rest = TrainerStillness()
    private val quiet = setOf(Pastime.NAP, Pastime.VISIT)

    @Test fun waitsForStillnessAndResetsWhenTheTrainerMoves() {
        assertFalse(rest.prefersNap(0, 0.0, 0.0, false, true))
        assertFalse(rest.prefersNap(1199, 0.0, 0.0, false, true))
        assertTrue(rest.prefersNap(1200, 0.0, 0.0, false, true))
        assertFalse(rest.prefersNap(1220, 1.0, 0.0, false, true))
        assertFalse(rest.prefersNap(2419, 1.0, 0.0, false, true))
        assertTrue(rest.prefersNap(2420, 1.0, 0.0, false, true))
    }

    @Test fun ridingSettlesImmediatelyButThreatsAndOrdersWin() {
        assertTrue(rest.prefersNap(1, 0.0, 0.0, true, true))
        assertFalse(rest.prefersNap(2, 0.0, 0.0, false, false))
        assertFalse(rest.prefersNap(3, 0.0, 0.0, false, true))
        assertFalse(rest.prefersNap(80, 0.0, 0.0, false, false))
    }
}
