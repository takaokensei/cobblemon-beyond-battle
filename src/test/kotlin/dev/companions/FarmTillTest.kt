package dev.companions

import dev.companions.work.FarmTillPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FarmTillTest {

    @Test
    fun tillTypeMatchesGroundAndRockOnly() {
        assertTrue(FarmTillPolicy.isTillType(listOf("rock", "ground")))
        assertTrue(FarmTillPolicy.isTillType(listOf("Ground")))
        assertTrue(FarmTillPolicy.isTillType(listOf("rock")))
        assertFalse(FarmTillPolicy.isTillType(listOf("water", "grass")))
        assertFalse(FarmTillPolicy.isTillType(emptyList()))
    }

    @Test
    fun waterReachMatchesVanillaFourBlockRule() {
        assertTrue(FarmTillPolicy.isWaterInReach(4, 64, 0, 0, 64, 0))
        assertTrue(FarmTillPolicy.isWaterInReach(-4, 65, 4, 0, 64, 0))
        assertFalse(FarmTillPolicy.isWaterInReach(5, 64, 0, 0, 64, 0))
        assertFalse(FarmTillPolicy.isWaterInReach(0, 63, 0, 0, 64, 0))
        assertFalse(FarmTillPolicy.isWaterInReach(0, 66, 0, 0, 64, 0))
    }

    @Test
    fun radiusClampingAndBoundsAreEnforced() {
        assertEquals(FarmTillPolicy.MIN_RADIUS, FarmTillPolicy.clampRadius(0))
        assertEquals(FarmTillPolicy.MAX_RADIUS, FarmTillPolicy.clampRadius(99))
        assertTrue(FarmTillPolicy.isWithinField(10, 10, 12, 8, radius = 2))
        assertFalse(FarmTillPolicy.isWithinField(10, 10, 13, 10, radius = 2))
    }

    @Test
    fun soilConversionFollowsVanillaHoe() {
        assertEquals("minecraft:dirt", FarmTillPolicy.nextBlockId("minecraft:coarse_dirt"))
        assertEquals("minecraft:farmland", FarmTillPolicy.nextBlockId("minecraft:dirt"))
        assertEquals("minecraft:farmland", FarmTillPolicy.nextBlockId("minecraft:grass_block"))
        assertEquals("minecraft:farmland", FarmTillPolicy.nextBlockId("minecraft:dirt_path"))
        assertNull(FarmTillPolicy.nextBlockId("minecraft:stone"))
        assertNull(FarmTillPolicy.nextBlockId("minecraft:farmland"))
    }
}
