package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TraceDustTest {
    @Test
    fun onlyBriskStepsLeaveATrace() {
        assertNull(TraceDust.kind(0.0, flowers = true, electric = true, dirt = true))
        assertNull(TraceDust.kind(TraceDust.RUN_SPEED - 0.01, flowers = false, electric = false, dirt = true))
        assertEquals(TraceDust.Kind.DIRT, TraceDust.kind(0.22, flowers = false, electric = false, dirt = true))
        assertNull(TraceDust.kind(0.22, flowers = false, electric = false, dirt = false))
    }

    @Test
    fun flowersAndElectricTypesChooseTheirOwnTrace() {
        assertEquals(TraceDust.Kind.PETALS, TraceDust.kind(0.22, flowers = true, electric = true, dirt = true))
        assertEquals(TraceDust.Kind.SPARKS, TraceDust.kind(0.22, flowers = false, electric = true, dirt = true))
    }
}
