package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HotFloorRestTest {
    @Test
    fun `only nearby idle partners react after their cooldown`() {
        assertTrue(HotFloorPolicy.canReact(true, true, true, true))
        assertFalse(HotFloorPolicy.canReact(false, true, true, true))
        assertFalse(HotFloorPolicy.canReact(true, false, true, true))
        assertFalse(HotFloorPolicy.canReact(true, true, false, true))
        assertFalse(HotFloorPolicy.canReact(true, true, true, false))
        assertTrue(HotFloorPolicy.enjoysHeat(setOf("fire", "flying")))
        assertFalse(HotFloorPolicy.enjoysHeat(setOf("electric")))
        assertTrue(HotFloorPolicy.active(31, 32))
        assertFalse(HotFloorPolicy.active(32, 32))
    }
}
