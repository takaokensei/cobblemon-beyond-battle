package dev.companions

import dev.companions.action.OfficialMoveCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HydroImpactTest {
    @Test
    fun waterKeepsTheMaterialAudibleAcrossVariantsAndSoftensAtRange() {
        for (surface in ImpactSurface.entries) {
            val pitch = listOf(0.0, 64.0, 144.0, 256.0).map { surface.waterPitch(it, 0f) }
            assertTrue(pitch[0] > pitch[1] && pitch[1] > pitch[2])
            assertEquals(pitch[2], pitch[3])
            assertTrue(surface.waterPitch(0.0, -0.04f) > surface.waterPitch(144.0, 0.04f))
        }
        for (distance in listOf(0.0, 64.0, 144.0)) {
            assertTrue(ImpactSurface.ROCK.waterPitch(distance, 0.04f) < ImpactSurface.WOOD.waterPitch(distance, -0.04f))
            assertTrue(ImpactSurface.WOOD.waterPitch(distance, 0.04f) < ImpactSurface.METAL.waterPitch(distance, -0.04f))
        }
    }

    @Test
    fun onlyAnUninterruptedJetReachesContactOnce() {
        val move = OfficialMoveCatalog.specs.single { it.id == "hydropump" }
        for (cancel in listOf(false, true)) {
            val cast = FieldAction(null, 0L, move)
            cast.enterPhase(Phase.CHARGE, 0L)
            var contacts = 0
            for (tick in 0..move.castDurationTicks) {
                if (cancel && tick == move.chargeTicks - 1) cast.cancel()
                cast.stepCast(tick.toLong(), null, true) { contacts++ }
            }
            assertEquals(if (cancel) 0 else 1, contacts)
        }
    }
}
