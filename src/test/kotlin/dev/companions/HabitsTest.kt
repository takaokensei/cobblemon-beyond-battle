package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class HabitsTest {
    @Test
    fun `growlithe habit resource resolves to its clip and length`() {
        val habit = assertNotNull(Habits.of("growlithe"))
        assertEquals("companions_habit_growlithe:animation.companions_habit_growlithe.habit", habit.clip)
        assertEquals(60, habit.ticks)
    }
}
