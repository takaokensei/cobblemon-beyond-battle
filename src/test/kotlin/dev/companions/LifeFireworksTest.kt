package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals

class LifeFireworksTest {
    @Test fun nearbyFireworksGetNatureSpecificReactions() {
        assertEquals(FireworkReaction.CHEER, LifeFireworks.reaction("brave", true))
        assertEquals(FireworkReaction.DUCK, LifeFireworks.reaction("timid", true))
        assertEquals(FireworkReaction.WATCH, LifeFireworks.reaction("calm", true))
    }

    @Test fun ordersAndOtherBusyStatesSuppressTheReaction() {
        assertEquals(FireworkReaction.NONE, LifeFireworks.reaction("brave", false))
        assertEquals(FireworkReaction.NONE, LifeFireworks.reaction("timid", false))
    }
}
