package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChestCuriosityTest {
    @Test
    fun `only a free calm partner approaches and curiosity ends close to the chest`() {
        assertTrue(ChestCuriosityPolicy.mayApproach(true, true, true))
        assertFalse(ChestCuriosityPolicy.mayApproach(false, true, true))
        assertFalse(ChestCuriosityPolicy.mayApproach(true, false, true))
        assertFalse(ChestCuriosityPolicy.mayApproach(true, true, false))
        assertTrue(ChestCuriosityPolicy.closeEnough(4.0))
        assertFalse(ChestCuriosityPolicy.closeEnough(4.01))
    }
}
