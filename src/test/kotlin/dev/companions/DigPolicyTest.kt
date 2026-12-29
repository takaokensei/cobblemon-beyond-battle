package dev.companions

import dev.companions.work.DigPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DigPolicyTest {

    @Test
    fun eligibilityMatchesGroundTypesGoodNosesAbilitiesAndMoves() {
        assertEquals("ground", DigPolicy.eligibilityReason(listOf("ground"), "pikachu"))
        assertEquals("ground", DigPolicy.eligibilityReason(listOf("water", "Ground"), "swampert"))
        assertEquals("nose", DigPolicy.eligibilityReason(listOf("fire"), "Growlithe"))
        assertEquals("nose", DigPolicy.eligibilityReason(listOf("normal"), "Eevee"))
        assertEquals("ability", DigPolicy.eligibilityReason(listOf("normal"), "skwovet", ability = "Pickup"))
        assertEquals("move", DigPolicy.eligibilityReason(listOf("water"), "squirtle", moves = listOf("dig")))

        assertNull(DigPolicy.eligibilityReason(listOf("electric"), "pikachu", ability = "static", moves = listOf("thunderbolt")))
        assertFalse(DigPolicy.canDig(listOf("electric"), "pikachu", "static", listOf("thunderbolt")))
        assertTrue(DigPolicy.canDig(listOf("fire"), "growlithe", "flashfire", listOf("ember")))
    }

    @Test
    fun diggableBlocksExcludeStoneFarmlandAndConstructedBlocks() {
        assertTrue(DigPolicy.isDiggableBlockId("minecraft:grass_block"))
        assertTrue(DigPolicy.isDiggableBlockId("minecraft:dirt"))
        assertTrue(DigPolicy.isDiggableBlockId("minecraft:sand"))
        assertTrue(DigPolicy.isDiggableBlockId("minecraft:gravel"))
        assertTrue(DigPolicy.isDiggableBlockId("minecraft:mud"))

        assertFalse(DigPolicy.isDiggableBlockId("minecraft:stone"))
        assertFalse(DigPolicy.isDiggableBlockId("minecraft:farmland"))
        assertFalse(DigPolicy.isDiggableBlockId("minecraft:oak_planks"))
        assertFalse(DigPolicy.isDiggableBlockId("minecraft:chest"))
    }

    @Test
    fun dailyQuotaAllowsOncePerMinecraftDay() {
        assertEquals(0L, DigPolicy.dayOf(0L))
        assertEquals(0L, DigPolicy.dayOf(23_999L))
        assertEquals(1L, DigPolicy.dayOf(24_000L))
        assertEquals(2L, DigPolicy.dayOf(48_500L))

        assertTrue(DigPolicy.canDigToday(null, 0L))
        assertFalse(DigPolicy.canDigToday(0L, 0L))
        assertTrue(DigPolicy.canDigToday(0L, 1L))
        assertFalse(DigPolicy.canDigToday(3L, 2L))
    }

    @Test
    fun lootRollsAreDeterministicSmallAndAvoidHighTierItems() {
        val sandA = DigPolicy.rollTreasure("minecraft:sand", 0.0)
        val sandB = DigPolicy.rollTreasure("minecraft:sand", 0.999)
        assertEquals(sandA, DigPolicy.rollTreasure("minecraft:sand", 0.0))
        assertTrue(sandA.count in 1..2)
        assertTrue(sandB.count in 1..2)
        assertNotNull(DigPolicy.rollTreasure("minecraft:gravel", 0.5))
        assertNotNull(DigPolicy.rollTreasure("minecraft:mud", 0.35))

        for (block in DigPolicy.DIGGABLE_BLOCKS) {
            for (entry in DigPolicy.lootTableFor(block)) {
                assertTrue(entry.count in 1..2, "Unexpected count in $block: $entry")
                assertFalse("diamond" in entry.itemId || "netherite" in entry.itemId, "Loot too strong: $entry")
            }
        }
    }

    @Test
    fun ordersParseDigInPortugueseAndEnglishWithoutBreakingMining() {
        for (phrase in listOf("cava tesouro", "procura tesouro", "busca tesouro", "fareja tesouro", "cava aqui", "cava um tesouro")) {
            val order = Orders.parseOrder(phrase)
            assertEquals(Intent.EXECUTE, order.intent, phrase)
            assertEquals(FieldCommand.DIG, order.fieldCommand, phrase)
        }
        for (phrase in listOf("dig", "dig here", "dig for treasure", "find treasure", "search for treasure", "look for treasure")) {
            val order = Orders.parseOrder(phrase)
            assertEquals(Intent.EXECUTE, order.intent, phrase)
            assertEquals(FieldCommand.DIG, order.fieldCommand, phrase)
        }
        val named = Orders.parseOrder("Growlithe, dig for treasure", listOf("Growlithe"))
        assertEquals(FieldCommand.DIG, named.fieldCommand)
        assertEquals("growlithe", named.name)

        // Mining stone/ore must remain GATHER, not DIG.
        val minePt = Orders.parseOrder("cava pedra")
        assertEquals(FieldCommand.GATHER, minePt.fieldCommand)
        assertEquals(Gather.STONE, minePt.gather)
        val mineEn = Orders.parseOrder("dig up iron")
        assertEquals(FieldCommand.GATHER, mineEn.fieldCommand)
        assertEquals(Gather.IRON, mineEn.gather)

        // Fetching items must remain FETCH.
        assertEquals(PartnerCommand.FETCH, Orders.parseOrder("busca itens").partnerCommand)
        // Stop/negation must still cancel.
        assertEquals(Intent.STOP, Orders.parseOrder("não cava tesouro").intent)
        assertEquals(Intent.STOP, Orders.parseOrder("don't dig").intent)
    }
}
