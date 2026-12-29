package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EdgeAwarenessTest {
    @Test
    fun `short drops and occupied partners do not react`() {
        assertNull(EdgeAwarenessPolicy.choose(3, flyer = false, free = true))
        assertNull(EdgeAwarenessPolicy.choose(8, flyer = true, free = false))
    }

    @Test
    fun `grounded partners step back and flyers open their wings`() {
        assertEquals(EdgeReaction.STEP_BACK, EdgeAwarenessPolicy.choose(4, flyer = false, free = true))
        assertEquals(EdgeReaction.OPEN_WINGS, EdgeAwarenessPolicy.choose(12, flyer = true, free = true))
    }
}
