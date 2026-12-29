package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals

class HabitGestureTest {
    @Test
    fun speciesHabitUsesItsOwnAnimationResource() {
        assertEquals(
            "companions_habit_piplup:animation.companions_habit_piplup.habit",
            Gesture.habit("piplup"),
        )
    }
}
