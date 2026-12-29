package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TraceBreathPolicyTest {
    @Test
    fun selectsOnlyTheAmbientTraceForThePartnerTypesAndTime() {
        assertEquals(TraceBreathPolicy.FIRE, TraceBreathPolicy.kind(setOf("fire"), isNight = true))
        assertNull(TraceBreathPolicy.kind(setOf("fire"), isNight = false))
        assertEquals(TraceBreathPolicy.COLD, TraceBreathPolicy.kind(setOf("ice"), isNight = false))
        assertEquals(TraceBreathPolicy.GHOST, TraceBreathPolicy.kind(setOf("ghost"), isNight = false))
        assertNull(TraceBreathPolicy.kind(setOf("water", "grass"), isNight = true))
    }

    @Test
    fun onlyStillGroundedPartnersWithoutAnOrderEmit() {
        assertTrue(TraceBreathPolicy.shouldEmit(onGround = true, stationary = true, orderActive = false))
        assertFalse(TraceBreathPolicy.shouldEmit(onGround = false, stationary = true, orderActive = false))
        assertFalse(TraceBreathPolicy.shouldEmit(onGround = true, stationary = false, orderActive = false))
        assertFalse(TraceBreathPolicy.shouldEmit(onGround = true, stationary = true, orderActive = true))
    }
}
