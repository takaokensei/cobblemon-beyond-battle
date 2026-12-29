package dev.companions.life

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerSharedFindTest {
    @Test fun noticesOnlyWhenFreeNearbyAndOffCooldown() {
        assertTrue(SharedFindPolicy.canStart(ready = true, calm = true, nearby = true, offCooldown = true))
        assertFalse(SharedFindPolicy.canStart(ready = false, calm = true, nearby = true, offCooldown = true))
        assertFalse(SharedFindPolicy.canStart(ready = true, calm = false, nearby = true, offCooldown = true))
        assertFalse(SharedFindPolicy.canStart(ready = true, calm = true, nearby = false, offCooldown = true))
        assertFalse(SharedFindPolicy.canStart(ready = true, calm = true, nearby = true, offCooldown = false))
    }

    @Test fun looksAtTheFindThenTrainerBeforeCallingOnce() {
        assertEquals(FindBeat.TARGET, SharedFindPolicy.beat(0))
        assertEquals(FindBeat.TARGET, SharedFindPolicy.beat(11))
        assertEquals(FindBeat.TRAINER, SharedFindPolicy.beat(12))
        assertEquals(FindBeat.TRAINER, SharedFindPolicy.beat(21))
        assertEquals(FindBeat.CALL, SharedFindPolicy.beat(22))
        assertEquals(FindBeat.CALL, SharedFindPolicy.beat(200))
    }
}
