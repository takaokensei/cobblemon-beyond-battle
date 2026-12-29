package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LifeVillageTest {
    @Test fun onlyCalmVisibleAndFreePartnersApproachVillagers() {
        assertTrue(VillageMannersRules.canStart(true, true, true, true, 36.0))
        assertFalse(VillageMannersRules.canStart(false, true, true, true, 36.0))
        assertFalse(VillageMannersRules.canStart(true, false, true, true, 36.0))
        assertFalse(VillageMannersRules.canStart(true, true, false, true, 36.0))
        assertFalse(VillageMannersRules.canStart(true, true, true, false, 36.0))
        assertFalse(VillageMannersRules.canStart(true, true, true, true, 81.0))
    }

    @Test fun visitApproachesThenWatchesAndYieldsOrEnds() {
        assertEquals(VillageMannersPhase.APPROACH, VillageMannersRules.phase(0, true, false, true, 25.0))
        assertEquals(VillageMannersPhase.WATCH, VillageMannersRules.phase(20, true, false, true, 9.0))
        assertEquals(VillageMannersPhase.INTERRUPTED, VillageMannersRules.phase(20, true, true, true, 9.0))
        assertEquals(VillageMannersPhase.DONE, VillageMannersRules.phase(60, true, false, true, 9.0))
    }
}
