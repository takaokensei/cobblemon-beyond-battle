package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BoredGamesTest {
    @Test
    fun `neutral natures rotate through all three body gestures`() {
        val games = (0..2).map { BoredGames.choose("serious", it) }.toSet()
        assertEquals(BoredGame.entries.toSet(), games)
        assertTrue(games.all { it.gesture.startsWith("companions_joy:") })
        assertTrue(games.all { it.gesture != "happy" && it.gesture != "sad" })
    }

    @Test
    fun `nature leans the play toward a fitting game`() {
        assertEquals(BoredGame.TAIL_CHASE, BoredGames.choose("jolly", 0))
        assertEquals(BoredGame.DIG, BoredGames.choose("relaxed", 0))
        assertEquals(BoredGame.PEBBLE, BoredGames.choose("brave", 0))
        assertNotEquals(BoredGames.choose("jolly", 0), BoredGames.choose("jolly", 2))
    }
}
