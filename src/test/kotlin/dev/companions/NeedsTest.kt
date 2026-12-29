package dev.companions

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NeedsTest {
    private val trainer = UUID.randomUUID()
    private val choices = setOf(Pastime.SNIFF, Pastime.VISIT, Pastime.NAP)

    @Test fun samePlaceDifferentFriends() {
        val needs = Needs(trainer)
        assertEquals(Pastime.SNIFF, needs.choose(0, "naive", 70, false, choices))
        assertEquals(Pastime.NAP, needs.choose(0, "relaxed", 70, false, choices))
        assertEquals(Pastime.SNIFF, needs.choose(0, "hardy", 70, false, choices))
        assertEquals(Pastime.VISIT, needs.choose(0, "hardy", 245, false, choices))
        needs.enjoyed(Pastime.SNIFF)
        assertEquals(Pastime.NAP, needs.choose(200, "naive", 10, false, choices))
    }

    @Test fun praiseRequiresAnActualDeliveryAndFades() {
        val needs = Needs(trainer)
        needs.pet(1)
        assertFalse(needs.trained(2))
        needs.completed(PartnerCommand.FETCH, 20)
        needs.pet(200)
        assertFalse(needs.trained(201))
        needs.completed(PartnerCommand.FETCH, 300)
        needs.pet(310)
        assertTrue(needs.trained(311))
        assertFalse(needs.trained(2710))
    }

    @Test fun recognizesOnlyTheLastAttackerForThirtySeconds() {
        val needs = Needs(trainer)
        val attacker = UUID.randomUUID()
        needs.hurt(attacker, 40)
        assertFalse(needs.remembers(trainer, 41))
        assertTrue(needs.remembers(attacker, 639))
        assertFalse(needs.remembers(attacker, 640))
        assertEquals(Pastime.ALERT, needs.choose(50, "naive", 255, true, choices + Pastime.ALERT))
    }
}
