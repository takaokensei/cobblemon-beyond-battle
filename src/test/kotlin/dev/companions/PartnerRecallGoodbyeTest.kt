package dev.companions

import dev.companions.life.PartnerRecallGoodbyePolicy
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerRecallGoodbyeTest {
    @Test
    fun `goodbye only plays nearby in-sight calm moments`() {
        assertTrue(PartnerRecallGoodbyePolicy.shouldShow(16.0, true, PartnerMood.CALM))
        assertTrue(PartnerRecallGoodbyePolicy.shouldShow(256.0, true, null))
        assertFalse(PartnerRecallGoodbyePolicy.shouldShow(256.01, true, PartnerMood.CALM))
        assertFalse(PartnerRecallGoodbyePolicy.shouldShow(16.0, false, PartnerMood.CALM))
        assertFalse(PartnerRecallGoodbyePolicy.shouldShow(16.0, true, PartnerMood.SAD))
        assertFalse(PartnerRecallGoodbyePolicy.shouldShow(16.0, true, PartnerMood.ANGRY))
    }
}
