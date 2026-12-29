package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals

class PartnerRainTest {
    @Test
    fun `rain response follows type and exposure`() {
        assertEquals(RainResponse.ENJOY, RainResponsePolicy.choose(listOf("water"), true, true))
        assertEquals(RainResponse.ENJOY, RainResponsePolicy.choose(listOf("grass"), true, true))
        assertEquals(RainResponse.SEEK_SHELTER, RainResponsePolicy.choose(listOf("fire"), true, true))
        assertEquals(RainResponse.SEEK_SHELTER, RainResponsePolicy.choose(listOf("water", "fire"), true, true))
        assertEquals(RainResponse.SHAKE_OFF, RainResponsePolicy.choose(listOf("normal"), true, true))
        assertEquals(RainResponse.SHAKE_OFF, RainResponsePolicy.choose(listOf("electric", "flying"), true, true))
        assertEquals(RainResponse.NONE, RainResponsePolicy.choose(listOf("water"), false, true))
        assertEquals(RainResponse.NONE, RainResponsePolicy.choose(listOf("fire"), true, true, occupied = true))
        assertEquals(RainResponse.NONE, RainResponsePolicy.choose(listOf("grass"), true, false))
    }

    @Test
    fun `rain reactions can repeat after a short pause but not on every scan`() {
        val nextReactionAt = 200L
        assertEquals(false, RainResponsePolicy.canReact(199L, nextReactionAt))
        assertEquals(true, RainResponsePolicy.canReact(200L, nextReactionAt))
        assertEquals(RainResponsePolicy.RESPONSE_COOLDOWN, 200L)
    }
}
