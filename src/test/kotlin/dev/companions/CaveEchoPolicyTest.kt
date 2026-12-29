package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CaveEchoPolicyTest {
    @Test fun onlyPartnerCriesAndStrongHitsQualify() {
        assertEquals(CaveEchoKind.CRY, CaveEchoPolicy.kind("cobblemon", "pokemon.pikachu.cry", 0.3f))
        assertEquals(CaveEchoKind.STRONG_HIT, CaveEchoPolicy.kind("cobblemon", "move.bodyslam.target", 0.8f))
        assertEquals(CaveEchoKind.STRONG_HIT, CaveEchoPolicy.kind("cobblemon", "impact.rock", 0.2f))
        assertNull(CaveEchoPolicy.kind("cobblemon", "move.tackle.target", 0.4f))
        assertNull(CaveEchoPolicy.kind("minecraft", "entity.zombie.ambient", 1f))
    }

    @Test fun requiresANearbyPartnerAndStoneRoofThenReturnsOnceMoreQuietly() {
        assertTrue(CaveEchoPolicy.shouldEcho(CaveEchoKind.CRY, true, 5.0))
        assertFalse(CaveEchoPolicy.shouldEcho(CaveEchoKind.CRY, false, 5.0))
        assertFalse(CaveEchoPolicy.shouldEcho(CaveEchoKind.STRONG_HIT, true, null))
        assertFalse(CaveEchoPolicy.shouldEcho(CaveEchoKind.STRONG_HIT, true, 12.1))
        assertEquals(9, CaveEchoPolicy.delayTicks(5.0))
        assertEquals(0.3f, CaveEchoPolicy.echoVolume(1f))
    }
}
