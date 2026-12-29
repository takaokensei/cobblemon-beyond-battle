package dev.companions.life

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HeatRestPolicyTest {
    @Test
    fun `ultrawarm dimensions and hot biomes trigger the reaction`() {
        assertTrue(HeatRestPolicy.isHot(true, 0.0f))
        assertTrue(HeatRestPolicy.isHot(false, 1.4f))
        assertTrue(HeatRestPolicy.isHot(false, 1.8f))
        assertFalse(HeatRestPolicy.isHot(false, 1.39f))
    }

    @Test
    fun `fire and ground types stretch while other partners pant`() {
        assertTrue(HeatRestPolicy.stretches(listOf("fire", "flying")))
        assertTrue(HeatRestPolicy.stretches(listOf("ground")))
        assertFalse(HeatRestPolicy.stretches(listOf("water", "grass")))
    }

    @Test
    fun `cooldown and pose window stay inside their documented ranges`() {
        assertEquals(600, HeatRestPolicy.cooldown(0))
        assertEquals(1199, HeatRestPolicy.cooldown(9999))
        assertEquals(40, HeatRestPolicy.duration(0))
        assertEquals(59, HeatRestPolicy.duration(9999))
    }
}
