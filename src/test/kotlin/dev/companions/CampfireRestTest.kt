package dev.companions

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CampfireRestTest {
    @Test
    fun restsOnlyAtAComfortableDistance() {
        assertFalse(CampfireRest.isSafeDistance(1.49))
        assertTrue(CampfireRest.isSafeDistance(1.5))
        assertTrue(CampfireRest.isSafeDistance(2.25))
        assertTrue(CampfireRest.isSafeDistance(3.0))
        assertFalse(CampfireRest.isSafeDistance(3.01))
    }
}
