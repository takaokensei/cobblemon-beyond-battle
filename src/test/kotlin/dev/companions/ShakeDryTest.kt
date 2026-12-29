package dev.companions

import dev.companions.life.ShakeDryPolicy
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShakeDryTest {
    @Test
    fun shakeOnlyFollowsDryingForFreeNonWaterPartners() {
        assertTrue(ShakeDryPolicy.shouldReact(true, false, false, true, true))
        assertFalse(ShakeDryPolicy.shouldReact(false, false, false, true, true))
        assertFalse(ShakeDryPolicy.shouldReact(true, true, false, true, true))
        assertFalse(ShakeDryPolicy.shouldReact(true, false, true, true, true))
        assertFalse(ShakeDryPolicy.shouldReact(true, false, false, false, true))
        assertFalse(ShakeDryPolicy.shouldReact(true, false, false, true, false))
    }
}
