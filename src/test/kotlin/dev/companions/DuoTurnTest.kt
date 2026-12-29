package dev.companions

import dev.companions.fight.DuoTurnPolicy
import java.util.UUID
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DuoTurnTest {

    private val target = UUID.randomUUID()
    private val a = UUID.randomUUID()
    private val b = UUID.randomUUID()

    @Test
    fun strongMonsterFilterRejectsNonHostileOrWeak() {
        assertFalse(DuoTurnPolicy.isStrongMonster(40f, isHostileMonster = false, hasArmorOrCustomName = true))
        assertFalse(DuoTurnPolicy.isStrongMonster(10f, isHostileMonster = true, hasArmorOrCustomName = false))
        assertFalse(DuoTurnPolicy.isStrongMonster(20f, isHostileMonster = true, hasArmorOrCustomName = false))
        assertTrue(DuoTurnPolicy.isStrongMonster(30f, isHostileMonster = true))
        assertTrue(DuoTurnPolicy.isStrongMonster(20f, isHostileMonster = true, hasArmorOrCustomName = true))
    }

    @Test
    fun assignInitialPicksClosestPartnerAndAlternatesProperly() {
        val s0 = DuoTurnPolicy.assignInitial(target, a, distA = 6.0, b, distB = 3.0, now = 100L)
        assertEquals(b, s0.activeId)
        assertEquals(a, s0.waitingId)
        assertEquals(0, s0.swaps)
        assertFalse(s0.hitLanded)

        // Too early even after a hit -> respects cooldown, and keeps hitLanded queued for later.
        assertFalse(DuoTurnPolicy.shouldSwap(s0, now = 105L, activeLandedHit = true))
        val marked = s0.copy(hitLanded = true)
        assertFalse(DuoTurnPolicy.shouldSwap(marked, now = 114L, activeLandedHit = false))
        assertTrue(DuoTurnPolicy.shouldSwap(marked, now = 115L, activeLandedHit = false))
        // After cooldown with hit -> swaps
        assertTrue(DuoTurnPolicy.shouldSwap(s0, now = 115L, activeLandedHit = true))
        // Timeout without hit -> swaps
        assertFalse(DuoTurnPolicy.shouldSwap(s0, now = 199L, activeLandedHit = false))
        assertTrue(DuoTurnPolicy.shouldSwap(s0, now = 200L, activeLandedHit = false))

        val s1 = DuoTurnPolicy.swap(marked, now = 200L)
        assertEquals(a, s1.activeId)
        assertEquals(b, s1.waitingId)
        assertEquals(1, s1.swaps)
        assertEquals(200L, s1.turnStartedAt)
        assertFalse(s1.hitLanded)
    }

    @Test
    fun flankPointSitsOppositeActivePartnerAtConfiguredDistance() {
        val (fx, fy, fz) = DuoTurnPolicy.flankPoint(
            targetX = 10.0, targetY = 64.0, targetZ = 10.0,
            activeX = 6.0, activeZ = 10.0,
            dist = 4.2,
        )
        assertEquals(64.0, fy, 1e-9)
        assertTrue(fx > 10.0, "Flank point should be opposite active partner (x=$fx)")
        assertEquals(4.2, hypot(fx - 10.0, fz - 10.0), 1e-6)
    }
}
