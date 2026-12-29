package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals

class GestureTest {
    @Test
    fun `species habit clip uses its dedicated Bedrock group`() {
        assertEquals(
            "companions_habit_ralts:animation.companions_habit_ralts.habit",
            Gesture.habit("ralts"),
        )
    }
}
