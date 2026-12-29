package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LifeWildTest {
    private fun canGreet(
        partnerReady: Boolean = true,
        partnerCalm: Boolean = true,
        partnerFree: Boolean = true,
        wildOwnerless: Boolean = true,
        wildCalm: Boolean = true,
        sameFamily: Boolean = true,
        visible: Boolean = true,
        trainerNearby: Boolean = true,
        coolingDown: Boolean = false,
    ) = WildGreetingRules.canStart(
        partnerReady, partnerCalm, partnerFree, wildOwnerless, wildCalm,
        sameFamily, visible, trainerNearby, coolingDown,
    )

    @Test fun greetingsRequireAVisibleCalmRelativeAndYieldToOrders() {
        assertTrue(canGreet())
        assertFalse(canGreet(partnerReady = false))
        assertFalse(canGreet(partnerCalm = false))
        assertFalse(canGreet(partnerFree = false))
        assertFalse(canGreet(wildOwnerless = false))
        assertFalse(canGreet(wildCalm = false))
        assertFalse(canGreet(sameFamily = false))
        assertFalse(canGreet(visible = false))
        assertFalse(canGreet(trainerNearby = false))
        assertFalse(canGreet(coolingDown = true))
    }

    @Test fun aFewWildNeighborsAnswer() {
        assertTrue(WildGreetingRules.shouldAnswer(0))
        assertFalse(WildGreetingRules.shouldAnswer(1))
        assertFalse(WildGreetingRules.shouldAnswer(2))
    }

    @Test fun anOrderInterruptsThePendingReply() {
        val encounter = WildGreetingEncounter(answerAt = 20, willAnswer = true)
        assertEquals(WildGreetingStep.WAITING, encounter.advance(10, partnerReady = true, wildPresent = true))
        assertEquals(WildGreetingStep.INTERRUPTED, encounter.advance(11, partnerReady = false, wildPresent = true))
        assertEquals(WildGreetingStep.ENDED, encounter.advance(25, partnerReady = true, wildPresent = true))
    }
}
