package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerHorseRideTest {
    @Test
    fun `only known four legged partners qualify`() {
        assertTrue(HorseRidePolicy.isFourLegged("arcanine"))
        assertTrue(HorseRidePolicy.isFourLegged("Vulpix"))
        assertFalse(HorseRidePolicy.isFourLegged("pikachu"))
        assertFalse(HorseRidePolicy.isFourLegged("charizard"))
    }

    @Test
    fun `automatic follow needs a mounted trainer and an available nearby partner`() {
        assertTrue(HorseRidePolicy.shouldStart(true, true, true, false))
        assertFalse(HorseRidePolicy.shouldStart(false, true, true, false))
        assertFalse(HorseRidePolicy.shouldStart(true, false, true, false))
        assertFalse(HorseRidePolicy.shouldStart(true, true, false, false))
        assertFalse(HorseRidePolicy.shouldStart(true, true, true, true))
    }
}
