package dev.companions

import dev.companions.action.OfficialMoveCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WaterGunTest {
    @Test fun onlyWaterGunRenewsTheJetDuringItsRelease() {
        for (delay in listOf(8, 24, 30)) {
            val gun = checkNotNull(ElementCharge.opening("watergun", delay))
            val pump = checkNotNull(ElementCharge.opening("hydropump", delay))
            assertNull(gun.jetAge(delay - 1))
            assertEquals((0..18 step 2).toList(), (0..80).mapNotNull(gun::jetAge))
            assertNull(gun.jetAge(delay + 20))
            assertEquals(emptyList(), (0..80).mapNotNull(pump::jetAge))
        }
    }

    @Test fun cancelBeforeContactCannotStartRunoff() {
        val move = OfficialMoveCatalog.specs.single { it.id == "watergun" }
        val cast = FieldAction(null, 0L, move)
        cast.enterPhase(Phase.CHARGE, 0L)
        for (tick in 0..move.castDurationTicks) {
            if (tick == move.chargeTicks - 1) cast.cancel()
            cast.stepCast(tick.toLong(), null, true) { error("Canceled Water Gun made contact") }
        }
    }
}
