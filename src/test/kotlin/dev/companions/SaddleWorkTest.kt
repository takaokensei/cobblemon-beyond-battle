package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SaddleWorkTest {
    @Test
    fun `prefers ram move against hostile monster when riding`() {
        val move = SaddleWork.chooseSaddleMove(listOf("flamethrower", "tackle", "watergun"), hasHostileMob = true)
        assertEquals("tackle", move)
        assertTrue(SaddleWork.isRamMove("tackle"))
    }

    @Test
    fun `prefers fire breath when aiming ahead with field work off`() {
        val move = SaddleWork.chooseSaddleMove(listOf("tackle", "flamethrower", "ember"), hasHostileMob = false)
        assertEquals("flamethrower", move)
        assertFalse(SaddleWork.isRamMove("flamethrower"))
    }

    @Test
    fun `falls back to fire breath against hostile monster when no ram move is known`() {
        val move = SaddleWork.chooseSaddleMove(listOf("ember", "watergun"), hasHostileMob = true)
        assertEquals("ember", move)
    }

    @Test
    fun `falls back to any official effect move when neither ram nor fire breath is known`() {
        val move = SaddleWork.chooseSaddleMove(listOf("watergun"), hasHostileMob = true)
        assertEquals("watergun", move)
    }

    @Test
    fun `returns null when no castable move is known`() {
        assertNull(SaddleWork.chooseSaddleMove(listOf("not_a_real_move", "placeholder_move"), hasHostileMob = true))
        assertNull(SaddleWork.chooseSaddleMove(emptyList(), hasHostileMob = false))
    }
}
