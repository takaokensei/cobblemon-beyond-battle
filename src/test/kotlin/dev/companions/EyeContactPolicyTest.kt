package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EyeContactPolicyTest {
    @Test
    fun `answer waits for two seconds of continuous eye contact`() {
        val policy = EyeContactPolicy()
        assertFalse(policy.update(10, true))
        assertFalse(policy.update(46, true))
        assertTrue(policy.update(50, true))
        assertFalse(policy.update(54, true))
    }

    @Test
    fun `looking away resets the hold and cooldown blocks repeats`() {
        val policy = EyeContactPolicy()
        assertFalse(policy.update(10, true))
        assertFalse(policy.update(46, false))
        assertFalse(policy.update(50, true))
        assertTrue(policy.update(90, true))
        assertFalse(policy.update(130, false))
        assertFalse(policy.update(150, true))
    }
}
