package dev.companions.spectacle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChargeSoundPolicyTest {
    @Test
    fun `pulses only while gathering and before full charge`() {
        assertTrue(ChargeSoundPolicy.shouldPulse(0, gathering = true, full = false))
        assertTrue(ChargeSoundPolicy.shouldPulse(12, gathering = true, full = false))
        assertFalse(ChargeSoundPolicy.shouldPulse(13, gathering = true, full = false))
        assertFalse(ChargeSoundPolicy.shouldPulse(18, gathering = true, full = true))
        assertFalse(ChargeSoundPolicy.shouldPulse(18, gathering = false, full = false))
    }

    @Test
    fun `pitch rises with charge and stays bounded`() {
        assertEquals(0.6f, ChargeSoundPolicy.pitch(0f))
        assertEquals(1.15f, ChargeSoundPolicy.pitch(0.5f), 0.001f)
        assertEquals(1.7f, ChargeSoundPolicy.pitch(1f))
        assertEquals(1.7f, ChargeSoundPolicy.pitch(1.5f))
    }

    @Test
    fun `full charge tick fires once`() {
        assertFalse(ChargeSoundPolicy.shouldPlayFullTick(0.99f, alreadyPlayed = false))
        assertTrue(ChargeSoundPolicy.shouldPlayFullTick(1f, alreadyPlayed = false))
        assertFalse(ChargeSoundPolicy.shouldPlayFullTick(1f, alreadyPlayed = true))
    }
}
