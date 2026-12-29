package dev.companions

import dev.companions.behavior.NightWatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NightWatchTest {
    @Test fun onlyStartsAtNight() {
        assertNull(NightWatch.action(false, listOf("dark")))
        assertEquals(NightWatch.Action.WATCH_SKY, NightWatch.action(true, listOf("ghost")))
        assertEquals(NightWatch.Action.SEEK_LIGHT, NightWatch.action(true, listOf("water")))
    }

    @Test fun eitherTypeMakesThePartnerWatch() {
        assertEquals(NightWatch.Action.WATCH_SKY, NightWatch.action(true, listOf("water", "dark")))
    }
}
