package dev.companions

import dev.companions.action.MoveCatalog
import kotlin.test.*

class HyperBeamTest {
    private val spec = MoveCatalog.HYPER_BEAM

    @Test fun wheelTextAndVoiceResolveTheSameMove() {
        assertSame(spec, MoveCatalog.get("hyperbeam"))
        assertEquals(spec, MoveCatalog.loadResourceOrDefault("hyperbeam"))
        assertFalse(spec.officialEffect || spec.causesFireWhenEnabled || spec.breaksBlocksWhenEnabled)
        assertTrue("use hyper beam" in VoicePhrases.allFor("en"))
        assertTrue("usa hiper raio" in VoicePhrases.allFor("pt"))
        for (phrase in listOf(WheelMoves.phrase("hyperbeam"), "use hyper beam", "usa hiper-raio", "Hyper Beam")) {
            val order = Orders.parseOrder(phrase)
            assertEquals(Intent.EXECUTE, order.intent, phrase)
            assertEquals(spec.id, order.moveId, phrase)
        }
        for (phrase in listOf("use hyper beam", "usa hiper raio")) {
            val heard = Orders.parseOrder(phrase, fromVoice = true)
            assertEquals(Intent.EXECUTE, heard.intent)
            assertEquals(spec.id, heard.moveId)
            assertNotEquals(Intent.EXECUTE, Orders.parseOrder(phrase, fromVoice = true, confidence = .1f).intent)
        }
        assertNotEquals(Intent.EXECUTE, Orders.parseOrder("do not use hyper beam").intent)
    }

    @Test fun snapAtTick29ContactAt32AndReturnToIdleAt50() {
        val action = FieldAction(null, 0L, spec)
        val contacts = mutableListOf<Int>()
        action.enterPhase(Phase.CHARGE, 0)
        for (tick in 0..50) {
            val phase = action.stepCast(tick.toLong(), null, true) { contacts += tick }
            assertEquals(when (tick) {
                in 0..28 -> Phase.CHARGE
                in 29..39 -> Phase.FIRE
                in 40..49 -> Phase.REST
                else -> Phase.DONE
            }, phase)
        }
        assertEquals(listOf(32), contacts)
        assertTrue(Timing.reach(2.9, spec.contactDelayTicks) < 1)
        assertEquals(1.0, Timing.reach(3.0, spec.contactDelayTicks))
        assertTrue(spec.chargeTicks + spec.cooldownTicks > spec.castDurationTicks)
    }

    @Test fun cancelDuringTravelPreventsContact() {
        val action = FieldAction(null, 0L, spec)
        for (tick in 0L..50L) {
            if (tick == 31L) action.cancel()
            action.stepCast(tick, null, true) { fail("Canceled Hyper Beam struck its target") }
        }
        assertFalse(action.attempted)
    }
}
