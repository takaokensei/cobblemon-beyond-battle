package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TurnTest {
    // Ten busy minutes. All see the same event every 5 s, plus staggered individual
    // requests every 3.5 s. Rotate the first responder. Each clip occupies 30 ticks.
    private fun replay(size: Int, paced: Boolean): Pair<Int, Int> {
        val group = List(size) { GesturePace() }
        val busy = IntArray(size)
        val last = IntArray(4) { -20 }
        var starts = 0
        var echoes = 0
        for (tick in 0 until 12000 step 10) for (offset in group.indices) {
            val i = (offset + tick / 10) % size
            if (tick < busy[i]) continue
            val cue = when {
                tick % 100 == 0 -> 0
                (tick / 10 + i * 3) % 7 == 1 -> (tick / 70 + i) % 4
                else -> continue
            }
            if (paced && !group[i].start(tick.toLong(), 30, cue.toString(), group - group[i])) continue
            if (tick - last[cue] < 20) echoes++
            last[cue] = tick
            starts++
            busy[i] = tick + 30
        }
        return starts to echoes
    }

    @Test fun tenMinutes() {
        assertEquals(206 to 0, replay(1, false))
        assertEquals(121 to 0, replay(1, true))
        assertEquals(824 to 242, replay(4, false))
        assertEquals(344 to 0, replay(4, true))
    }

    @Test fun rollingSecondAndDance() {
        val a = GesturePace()
        val b = GesturePace()
        assertTrue(a.start(19, 30, Gesture.CURIOUS, listOf(b)))
        assertFalse(b.start(38, 20, Gesture.CURIOUS, listOf(a)))
        assertTrue(b.start(39, 20, Gesture.CURIOUS, listOf(a)))
        assertTrue(a.start(150, 30, Gesture.DANCE, listOf(b)))
        assertTrue(b.start(150, 30, Gesture.DANCE, listOf(a)))
    }
}
