package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartnerMemoryTest {

    private val dim = "minecraft:overworld"

    @Test
    fun firstMetIsKeptAndNeverOverwritten() {
        val first = MemoryEntry(MemoryKind.FIRST_MET, dim, 10, 64, 10, 100L)
        val second = MemoryEntry(MemoryKind.FIRST_MET, dim, 99, 70, 99, 500L)
        val list = PartnerMemoryPolicy.record(listOf(first), second)
        assertEquals(1, list.size)
        assertEquals(10, list[0].x)
        assertEquals(100L, list[0].gameTime)
    }

    @Test
    fun favoriteSpotReplacesPreviousFavorite() {
        val oldSpot = MemoryEntry(MemoryKind.FAVORITE_SPOT, dim, 1, 64, 1, 10L)
        val newSpot = MemoryEntry(MemoryKind.FAVORITE_SPOT, dim, 50, 65, 50, 200L)
        val list = PartnerMemoryPolicy.record(listOf(oldSpot), newSpot)
        assertEquals(1, list.size)
        assertEquals(50, list[0].x)
    }

    @Test
    fun bigFightsRespectSpacingAndBound() {
        var list = listOf(MemoryEntry(MemoryKind.FIRST_MET, dim, 0, 64, 0, 0L))
        // Too close to existing fight is ignored
        list = PartnerMemoryPolicy.record(list, MemoryEntry(MemoryKind.BIG_FIGHT, dim, 20, 64, 0, 10L))
        list = PartnerMemoryPolicy.record(list, MemoryEntry(MemoryKind.BIG_FIGHT, dim, 22, 64, 2, 20L))
        assertEquals(1, list.count { it.kind == MemoryKind.BIG_FIGHT })

        // Add more spaced fights past MAX_BIG_FIGHTS
        for (i in 1..5) {
            list = PartnerMemoryPolicy.record(list, MemoryEntry(MemoryKind.BIG_FIGHT, dim, i * 40, 64, 0, 100L + i))
        }
        assertTrue(list.count { it.kind == MemoryKind.BIG_FIGHT } <= PartnerMemoryPolicy.MAX_BIG_FIGHTS)
        assertTrue(list.size <= PartnerMemoryPolicy.MAX_MEMORIES)
        assertTrue(list.any { it.kind == MemoryKind.FIRST_MET }, "FIRST_MET must never be evicted")
    }

    @Test
    fun matchReturnRequiresHavingLeftAndCooldown() {
        val spot = MemoryEntry(MemoryKind.FAVORITE_SPOT, dim, 10, 64, 10, 50L)
        val entries = listOf(spot)

        // Never left yet -> no reaction
        assertNull(PartnerMemoryPolicy.matchReturn(entries, dim, 10.5, 64.5, 10.5, 3000L, 0L, emptySet()))

        // Left and returned after cooldown -> reacts
        val hit = PartnerMemoryPolicy.matchReturn(
            entries, dim, 12.0, 64.5, 10.5,
            now = 3000L, lastReactTick = 0L, wasAway = setOf(MemoryKind.FAVORITE_SPOT),
        )
        assertNotNull(hit)
        assertEquals(MemoryKind.FAVORITE_SPOT, hit.kind)

        // Inside cooldown -> no reaction
        assertNull(
            PartnerMemoryPolicy.matchReturn(
                entries, dim, 12.0, 64.5, 10.5,
                now = 3500L, lastReactTick = 3000L, wasAway = setOf(MemoryKind.FAVORITE_SPOT),
            ),
        )

        // Wrong dimension -> considered away, never matches return
        assertTrue(PartnerMemoryPolicy.isAway(spot, "minecraft:the_nether", 10.5, 64.5, 10.5))
        assertNull(
            PartnerMemoryPolicy.matchReturn(
                entries, "minecraft:the_nether", 10.5, 64.5, 10.5,
                now = 6000L, lastReactTick = 0L, wasAway = setOf(MemoryKind.FAVORITE_SPOT),
            ),
        )
    }
}
