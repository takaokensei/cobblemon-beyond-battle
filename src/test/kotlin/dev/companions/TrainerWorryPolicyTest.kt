package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrainerWorryPolicyTest {
    @Test
    fun `concern lasts while trainer health is at or below one third`() {
        assertTrue(TrainerWorryPolicy.remainsConcerned(6f, 18f))
        assertTrue(TrainerWorryPolicy.remainsConcerned(1f, 20f))
        assertFalse(TrainerWorryPolicy.remainsConcerned(7f, 18f))
        assertFalse(TrainerWorryPolicy.remainsConcerned(0f, 18f))
        assertFalse(TrainerWorryPolicy.remainsConcerned(1f, 0f))
    }
}
