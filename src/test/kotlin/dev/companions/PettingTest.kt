package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PettingTest {
    @Test fun hitRegionSeparatesHeadBackAndChin() {
        assertEquals(Petting.Place.HEAD, Petting.place(0.8, false))
        assertEquals(Petting.Place.BACK, Petting.place(0.2, false))
        assertEquals(Petting.Place.CHIN, Petting.place(0.2, true))
    }

    @Test fun natureChoosesAFavoriteTouchPlace() {
        assertEquals(Petting.Place.BACK, Petting.favourite("adamant"))
        assertEquals(Petting.Place.CHIN, Petting.favourite("modest"))
        assertEquals(Petting.Place.HEAD, Petting.favourite("timid"))
    }

    @Test fun threePlacesHaveDistinctGesturesParticlesAndPitch() {
        for (preferred in listOf(true, false)) {
            val reactions = Petting.Place.entries.map { Petting.reactionFor(it, preferred) }
            assertEquals(3, reactions.map { it.gesture }.toSet().size)
            assertEquals(3, reactions.map { it.accent }.toSet().size)
            assertEquals(3, reactions.map { it.soundPitch }.toSet().size)
            assertTrue(reactions.all { it.gesture in setOf(Gesture.HAPPY, Gesture.SHAKE, Gesture.CURIOUS) })
            assertTrue(reactions.all { it.turnTicks > 0 })
        }
    }

    @Test fun preferredSpotGivesMoreHeartsAndNote() {
        for (place in Petting.Place.entries) {
            val liked = Petting.reactionFor(place, preferred = true)
            val normal = Petting.reactionFor(place, preferred = false)
            assertTrue(liked.heartCount > normal.heartCount)
            assertTrue(liked.playNote)
            assertFalse(normal.playNote)
        }
    }
}
