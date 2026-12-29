package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WinterGesturesTest {
    @Test fun icePartnersPlayOnlyOnFreshSnow() {
        assertEquals(WinterGestures.Action.ROLL_IN_SNOW, WinterGestures.action(true, true, true))
        assertEquals(WinterGestures.Action.SHIVER, WinterGestures.action(true, false, true))
        assertNull(WinterGestures.action(false, false, true))
    }

    @Test fun otherPartnersShiverOnlyInTheCold() {
        assertEquals(WinterGestures.Action.SHIVER, WinterGestures.action(true, false, false))
        assertNull(WinterGestures.action(false, false, false))
    }
}
