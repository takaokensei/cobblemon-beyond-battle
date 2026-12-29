package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SleepSoundPolicyTest {
    @Test
    fun `breathing requires a nearby quiet nap in the owners level`() {
        assertTrue(SleepSoundPolicy.shouldBreathe(true, false, true, 49.0))
        assertFalse(SleepSoundPolicy.shouldBreathe(false, false, true, 1.0))
        assertFalse(SleepSoundPolicy.shouldBreathe(true, true, true, 1.0))
        assertFalse(SleepSoundPolicy.shouldBreathe(true, false, false, 1.0))
        assertFalse(SleepSoundPolicy.shouldBreathe(true, false, true, 49.01))
    }

    @Test
    fun `larger body height lowers the breath pitch`() {
        assertEquals(1.08f, SleepSoundPolicy.pitch(1.0, 0f))
        assertTrue(SleepSoundPolicy.pitch(3.0, 0f) < SleepSoundPolicy.pitch(1.0, 0f))
    }
}
