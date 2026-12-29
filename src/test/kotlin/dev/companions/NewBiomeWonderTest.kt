package dev.companions

import net.minecraft.resources.ResourceLocation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NewBiomeWonderTest {
    @Test
    fun `only the first visit to a different biome is new`() {
        val visit = BiomeVisits()
        val plains = ResourceLocation.fromNamespaceAndPath("minecraft", "plains")
        val forest = ResourceLocation.fromNamespaceAndPath("minecraft", "forest")

        assertFalse(visit.enter(plains), "the starting biome is only remembered")
        assertFalse(visit.enter(plains), "staying in one biome is quiet")
        assertTrue(visit.enter(forest), "the first trip to a biome gets noticed")
        assertFalse(visit.enter(plains), "returning to a biome is not new")
    }

    @Test
    fun `orders distance and cooldown gate the reaction`() {
        assertTrue(NewBiomeWonderPolicy.canStart(true, true, true, true))
        assertFalse(NewBiomeWonderPolicy.canStart(false, true, true, true))
        assertFalse(NewBiomeWonderPolicy.canStart(true, false, true, true))
        assertFalse(NewBiomeWonderPolicy.canStart(true, true, false, true))
        assertFalse(NewBiomeWonderPolicy.canStart(true, true, true, false))
        assertTrue(NewBiomeWonderPolicy.active(31, 32))
        assertFalse(NewBiomeWonderPolicy.active(32, 32))
        assertEquals(48f, NewBiomeWonderPolicy.lookYaw(0f, 0))
        assertEquals(-48f, NewBiomeWonderPolicy.lookYaw(0f, 1))
        assertEquals(0f, NewBiomeWonderPolicy.lookYaw(0f, 2))
    }
}
