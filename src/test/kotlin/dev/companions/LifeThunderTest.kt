package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals

class LifeThunderTest {
    @Test fun onlySmallPartnersStartleAndElectricPartnersSpark() {
        assertEquals(ThunderReaction.STARTLE, LifeThunder.reaction(false, 0.7, true))
        assertEquals(ThunderReaction.ELECTRIC, LifeThunder.reaction(true, 1.4, true))
        assertEquals(ThunderReaction.NONE, LifeThunder.reaction(false, 1.1, true))
    }

    @Test fun activeOrdersAndUnsafeStatesSuppressTheReaction() {
        assertEquals(ThunderReaction.NONE, LifeThunder.reaction(true, 0.7, false))
        assertEquals(ThunderReaction.NONE, LifeThunder.reaction(false, 0.7, false))
    }
}
