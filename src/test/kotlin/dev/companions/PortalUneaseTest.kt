package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals

class PortalUneaseTest {
    @Test
    fun fireGhostAndDarkTypesAreDrawnToPortals() {
        assertEquals(PortalResponse.DRAWN, PortalUnease.response(listOf("fire")))
        assertEquals(PortalResponse.DRAWN, PortalUnease.response(listOf("ghost")))
        assertEquals(PortalResponse.DRAWN, PortalUnease.response(listOf("dark")))
        assertEquals(PortalResponse.DRAWN, PortalUnease.response(listOf("water", "ghost")))
    }

    @Test
    fun otherTypesTurnBackToTheirTrainer() {
        assertEquals(PortalResponse.HESITATE, PortalUnease.response(emptyList()))
        assertEquals(PortalResponse.HESITATE, PortalUnease.response(listOf("electric")))
        assertEquals(PortalResponse.HESITATE, PortalUnease.response(listOf("water", "grass")))
    }
}
