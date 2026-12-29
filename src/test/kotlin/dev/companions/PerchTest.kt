package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PerchTest {
    @Test
    fun `only small flyers use perches`() {
        assertTrue(Perch.isSmallFlyer(true, 0.5f))
        assertFalse(Perch.isSmallFlyer(false, 0.5f))
        assertFalse(Perch.isSmallFlyer(true, 1.0f))
        assertFalse(Perch.isSmallFlyer(true, 0.0f))
    }
}
