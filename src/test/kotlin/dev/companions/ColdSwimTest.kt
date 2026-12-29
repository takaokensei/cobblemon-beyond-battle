package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ColdSwimTest {
    @Test
    fun `cold-water exit only counts after being in cold water`() {
        assertFalse(ColdSwimPolicy.emerged(false, false))
        assertFalse(ColdSwimPolicy.emerged(false, true))
        assertFalse(ColdSwimPolicy.emerged(true, true))
        assertTrue(ColdSwimPolicy.emerged(true, false))
    }

    @Test
    fun `cold-sensitive types react while water and ice types do not`() {
        assertTrue(ColdSwimPolicy.dislikesCold(listOf("fire")))
        assertTrue(ColdSwimPolicy.dislikesCold(listOf("grass", "poison")))
        assertFalse(ColdSwimPolicy.dislikesCold(listOf("water")))
        assertFalse(ColdSwimPolicy.dislikesCold(listOf("ice")))
        assertFalse(ColdSwimPolicy.dislikesCold(listOf("fire", "water")))
    }
}
