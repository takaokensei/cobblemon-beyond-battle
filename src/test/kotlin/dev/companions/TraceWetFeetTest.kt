package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TraceWetFeetTest {
    @Test
    fun dampMarksFadeInOrderOnStoneAndWoodOnly() {
        assertEquals(listOf(160, 128, 96, 64, 32), (5 downTo 1).mapNotNull {
            TraceWetFeet.opacity(it, stone = true, wood = false)
        })
        assertEquals(96, TraceWetFeet.opacity(3, stone = false, wood = true))
        assertNull(TraceWetFeet.opacity(5, stone = false, wood = false))
        assertNull(TraceWetFeet.opacity(0, stone = true, wood = false))
    }
}
