package dev.companions

import dev.companions.work.Telekinesis
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TelekinesisTest {

    @Test
    fun arcPointStartsAtOriginPeaksAboveAndLandsAtGoal() {
        val (sx, sy, sz) = Telekinesis.arcPoint(0.0, 64.0, 0.0, 10.0, 65.0, 0.0, 0.0, 1.6)
        assertEquals(0.0, sx, 1e-9)
        assertEquals(64.0, sy, 1e-9)
        assertEquals(0.0, sz, 1e-9)

        val (mx, my, mz) = Telekinesis.arcPoint(0.0, 64.0, 0.0, 10.0, 65.0, 0.0, 0.5, 1.6)
        assertEquals(5.0, mx, 1e-9)
        assertEquals(64.5 + 1.6, my, 1e-9)
        assertEquals(0.0, mz, 1e-9)

        val (gx, gy, gz) = Telekinesis.arcPoint(0.0, 64.0, 0.0, 10.0, 65.0, 0.0, 1.0, 1.6)
        assertEquals(10.0, gx, 1e-9)
        assertEquals(65.0, gy, 1e-9)
        assertEquals(0.0, gz, 1e-9)
    }

    @Test
    fun arcPointClampsProgressAndHandlesZeroLift() {
        val (lx, ly, lz) = Telekinesis.arcPoint(2.0, 10.0, 3.0, 8.0, 10.0, 3.0, -0.5, 2.0)
        assertEquals(2.0, lx, 1e-9)
        assertEquals(10.0, ly, 1e-9)
        assertEquals(3.0, lz, 1e-9)

        val (_, my, _) = Telekinesis.arcPoint(0.0, 10.0, 0.0, 4.0, 12.0, 0.0, 0.5, -1.0)
        assertTrue(abs(my - 11.0) < 1e-9)
    }

    @Test
    fun isPsychicTypesDetectsPsychicOnly() {
        assertTrue(Telekinesis.isPsychicTypes(listOf("psychic")))
        assertTrue(Telekinesis.isPsychicTypes(listOf("dark", "Psychic")))
        assertFalse(Telekinesis.isPsychicTypes(listOf("electric")))
        assertFalse(Telekinesis.isPsychicTypes(emptyList()))
    }
}
