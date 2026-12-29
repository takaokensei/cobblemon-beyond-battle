package dev.companions

import dev.companions.work.FarmWaterPolicy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FarmWaterTest {

    @Test
    fun triggersOnlyOnDryOrFadingFarmland() {
        assertTrue(FarmWaterPolicy.needsWater(0))
        assertTrue(FarmWaterPolicy.needsWater(5))
        assertFalse(FarmWaterPolicy.needsWater(6))
        assertFalse(FarmWaterPolicy.needsWater(7))
    }

    @Test
    fun choosesDensestClusterCenterForWideSpray() {
        assertNull(FarmWaterPolicy.chooseSprayCenter(emptySet()))

        val dry = setOf(
            // Isolated dry tile far away
            -5 to -5,
            // Dense 2x2 cluster around (2, 2)
            1 to 2, 2 to 2, 2 to 3, 3 to 2,
        )
        val center = FarmWaterPolicy.chooseSprayCenter(dry)
        assertEquals(1 to 2, center)
        val patch = FarmWaterPolicy.sprayTiles(center!!, dry)
        assertEquals(listOf(1 to 2, 2 to 2, 2 to 3, 3 to 2), patch)
    }

    @Test
    fun sprayTilesExcludeTilesOutsideRadius() {
        val dry = setOf(0 to 0, 1 to 1, 2 to 2, 3 to 0, 0 to 3)
        val patch = FarmWaterPolicy.sprayTiles(0 to 0, dry, sprayRadius = 2)
        assertEquals(listOf(0 to 0, 1 to 1, 2 to 2), patch)
    }
}
