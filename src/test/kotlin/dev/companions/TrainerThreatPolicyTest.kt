package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrainerThreatPolicyTest {
    @Test
    fun identifiesThreatsBehindHorizontalFacing() {
        assertTrue(TrainerThreatPolicy.isBehind(0.0, 1.0, 0.0, -4.0))
        assertTrue(TrainerThreatPolicy.isBehind(1.0, 0.0, -4.0, 0.0))
        assertFalse(TrainerThreatPolicy.isBehind(0.0, 1.0, 0.0, 4.0))
        assertFalse(TrainerThreatPolicy.isBehind(0.0, 0.0, 0.0, -4.0))
        assertFalse(TrainerThreatPolicy.isBehind(0.0, 1.0, 0.0, 0.0))
    }

    @Test
    fun ignoresTargetsNearTheSideInsteadOfBehind() {
        assertFalse(TrainerThreatPolicy.isBehind(0.0, 1.0, 4.0, -0.5))
    }
}
