package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FlameSurfaceTest {
    @Test
    fun theMainMaterialsKeepDistinctPitchRangesOnRepeatedCasts() {
        val order = listOf(ImpactSurface.ROCK, ImpactSurface.WOOD, ImpactSurface.METAL, ImpactSurface.SNOW)
        for (distance in listOf(0.0, 36.0, 144.0)) {
            for ((lower, higher) in order.zipWithNext()) {
                assertTrue(lower.flamePitch(distance, 0.035f) < higher.flamePitch(distance, -0.035f))
            }
        }
    }

    @Test
    fun distantHitsSoftenWithoutChangingTheAttenuationRadius() {
        for (surface in ImpactSurface.entries) {
            assertTrue(surface.flameGain(0.0) <= 1f)
            assertTrue(surface.flameGain(0.0) > surface.flameGain(64.0))
            assertTrue(surface.flameGain(64.0) > surface.flameGain(144.0))
            assertEquals(surface.flameGain(144.0), surface.flameGain(1024.0))
            assertTrue(surface.flamePitch(144.0, 0f) < surface.flamePitch(0.0, 0f))
        }
    }
}
