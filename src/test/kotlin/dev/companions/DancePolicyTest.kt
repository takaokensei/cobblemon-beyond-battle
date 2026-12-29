package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DancePolicyTest {
    @Test
    fun mapsAllFiveBodyShapesAndFallsBackToBiped() {
        assertEquals("biped", DancePolicy.styleForBody("biped"))
        assertEquals("quadruped", DancePolicy.styleForBody("quadruped"))
        assertEquals("flying", DancePolicy.styleForBody("flying"))
        assertEquals("floating", DancePolicy.styleForBody("floating"))
        assertEquals("serpentine", DancePolicy.styleForBody("serpentine"))
        assertEquals("biped", DancePolicy.styleForBody("unknown_shape"))
    }

    @Test
    fun beatPhaseWrapsSeamlesslyAtTwoSeconds() {
        assertEquals(0.0f, DancePolicy.beatOffsetSeconds(0L, 0L))
        assertEquals(0.5f, DancePolicy.beatOffsetSeconds(10L, 0L))
        assertEquals(1.5f, DancePolicy.beatOffsetSeconds(30L, 0L))
        assertEquals(0.0f, DancePolicy.beatOffsetSeconds(40L, 0L))
        assertEquals(0.25f, DancePolicy.beatOffsetSeconds(85L, 40L))
    }

    @Test
    fun notePulsesOncePerBeatOnSharedGrid() {
        assertTrue(DancePolicy.shouldPulseNote(0L))
        assertTrue(DancePolicy.shouldPulseNote(10L))
        assertTrue(DancePolicy.shouldPulseNote(40L))
        assertFalse(DancePolicy.shouldPulseNote(1L))
        assertFalse(DancePolicy.shouldPulseNote(5L))
        assertFalse(DancePolicy.shouldPulseNote(19L))
    }

    @Test
    fun visibleAndAudibleRangesCoverTenBlocks() {
        assertTrue(DancePolicy.JUKEBOX_RANGE >= 10)
        assertTrue(DancePolicy.VIEWER_RANGE >= 24.0)
    }
}
