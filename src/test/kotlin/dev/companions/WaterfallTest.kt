package dev.companions

import dev.companions.action.MoveCatalog
import dev.companions.action.MoveMechanism
import dev.companions.action.OfficialMoveCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class WaterfallTest {

    @Test
    fun catalogAndJsonMatchAndHitAtOnePointFourSeconds() {
        val spec = MoveCatalog.WATERFALL
        assertSame(spec, MoveCatalog.get("waterfall"))
        assertEquals(MoveCatalog.loadResourceOrDefault("waterfall"), spec)
        assertEquals(MoveMechanism.PROJECTILE, spec.mechanism)
        assertFalse(spec.officialEffect)
        assertFalse(spec.causesFireWhenEnabled)
        assertFalse(spec.breaksBlocksWhenEnabled)
        // docs/queue/before-1.0.md requires Waterfall to hit at 1.4 s (28 ticks at 20 TPS).
        assertEquals(28, spec.chargeTicks + spec.contactDelayTicks)
        assertTrue(spec.maxRange >= 8.0)
    }

    @Test
    fun waterfallIsOrderableInPortugueseEnglishAndOnWheel() {
        assertEquals(listOf("waterfall", "Waterfall", "Cachoeira"), OfficialMoveCatalog.names["waterfall"])
        assertEquals("usa waterfall", WheelMoves.phrase("waterfall"))

        for (phrase in listOf("usa cachoeira", "manda cachoeira", "use waterfall", "cast waterfall")) {
            val order = Orders.parseOrder(phrase)
            assertEquals(Intent.EXECUTE, order.intent, phrase)
            assertEquals("waterfall", order.moveId, phrase)
        }
        val named = Orders.parseOrder("Gyarados, use waterfall", listOf("Gyarados"))
        assertEquals("waterfall", named.moveId)
        assertEquals("gyarados", named.name)
    }

    @Test
    fun waterfallVoicePhrasesAreIncludedInBothLanguages() {
        assertTrue(VoicePhrases.all.any { "cachoeira" in it })
        assertTrue(VoicePhrases.englishAll.any { "waterfall" in it })
    }
}
