package dev.companions

import dev.companions.work.Farmhand
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class FarmhandTest {

    @Test
    fun planInsertMergesMatchingStacksBeforeEmptySlots() {
        val existing = intArrayOf(0, 60, 12, 0)
        val matching = booleanArrayOf(false, true, false, false)
        val (deltas, left) = Farmhand.planInsert(existing, matching, maxPerSlot = 64, incoming = 10)
        // 4 into slot 1 (topping up 60 -> 64), remaining 6 into first empty slot 0.
        assertContentEquals(intArrayOf(6, 4, 0, 0), deltas)
        assertEquals(0, left)
        assertEquals(10, deltas.sum() + left)
    }

    @Test
    fun planInsertRespectsFullContainerAndNeverLosesItems() {
        val existing = intArrayOf(62, 64, 16)
        val matching = booleanArrayOf(true, true, false)
        val (deltas, left) = Farmhand.planInsert(existing, matching, maxPerSlot = 64, incoming = 7)
        assertContentEquals(intArrayOf(2, 0, 0), deltas)
        assertEquals(5, left)
        assertEquals(7, deltas.sum() + left)
    }

    @Test
    fun planInsertIgnoresZeroOrEmptyIncoming() {
        val existing = intArrayOf(0, 10)
        val matching = booleanArrayOf(false, true)
        val (deltas, left) = Farmhand.planInsert(existing, matching, maxPerSlot = 64, incoming = 0)
        assertContentEquals(intArrayOf(0, 0), deltas)
        assertEquals(0, left)
    }

    @Test
    fun ordersParseFarmCommandInBothLanguages() {
        for (phrase in listOf("farm here", "farm this field", "tend the crops", "tend the field",
            "cuida da horta", "cuida da plantação", "cuida da fazenda")) {
            val parsed = Orders.parseOrder(phrase, emptyList(), fromVoice = false, confidence = 1f)
            assertEquals(Intent.EXECUTE, parsed.intent, phrase)
            assertEquals(FieldCommand.FARM, parsed.fieldCommand, phrase)
        }
    }
}
