package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MirrorTest {
    @Test
    fun `canStart requires calm dry idle partner with free turn and cooldown`() {
        assertTrue(MirrorPolicy.canStart(true, false, false, false, true, true))
        assertFalse(MirrorPolicy.canStart(false, false, false, false, true, true))
        assertFalse(MirrorPolicy.canStart(true, true, false, false, true, true))
        assertFalse(MirrorPolicy.canStart(true, false, true, false, true, true))
        assertFalse(MirrorPolicy.canStart(true, false, false, true, true, true))
        assertFalse(MirrorPolicy.canStart(true, false, false, false, false, true))
        assertFalse(MirrorPolicy.canStart(true, false, false, false, true, false))
    }

    @Test
    fun `stay duration spans seven to eleven seconds and clamps roll`() {
        assertEquals(MirrorPolicy.MIN_STAY_TICKS, MirrorPolicy.stayTicks(0.0))
        assertEquals(MirrorPolicy.MAX_STAY_TICKS, MirrorPolicy.stayTicks(1.0))
        assertEquals(MirrorPolicy.MIN_STAY_TICKS, MirrorPolicy.stayTicks(-0.5))
        assertEquals(MirrorPolicy.MAX_STAY_TICKS, MirrorPolicy.stayTicks(1.8))
        val mid = MirrorPolicy.stayTicks(0.5)
        assertTrue(mid in MirrorPolicy.MIN_STAY_TICKS..MirrorPolicy.MAX_STAY_TICKS)
        assertTrue(MirrorPolicy.MIN_STAY_TICKS >= 140)
    }

    @Test
    fun `reachedEdge accounts for partner width and vertical tolerance`() {
        assertTrue(MirrorPolicy.reachedEdge(0.85, 0.2, 0.3))
        assertTrue(MirrorPolicy.reachedEdge(1.3, 0.0, 0.6))
        assertFalse(MirrorPolicy.reachedEdge(1.5, 0.0, 0.3))
        assertFalse(MirrorPolicy.reachedEdge(0.5, 1.5, 0.3))
    }

    @Test
    fun `approach timeout and gaze completion trigger at bounds`() {
        assertFalse(MirrorPolicy.shouldGiveUpApproach(MirrorPolicy.APPROACH_LIMIT_TICKS - 1))
        assertTrue(MirrorPolicy.shouldGiveUpApproach(MirrorPolicy.APPROACH_LIMIT_TICKS))
        assertFalse(MirrorPolicy.isDoneGazing(139, 140))
        assertTrue(MirrorPolicy.isDoneGazing(140, 140))
    }

    @Test
    fun `nature reactions always map to Gesture constants`() {
        assertEquals(MirrorReaction.CURIOUS, MirrorPolicy.reaction("naive"))
        assertEquals(MirrorReaction.PLEASED, MirrorPolicy.reaction("jolly"))
        assertEquals(MirrorReaction.STARTLED, MirrorPolicy.reaction("brave"))
        assertEquals(Gesture.CURIOUS, MirrorPolicy.gestureFor(MirrorReaction.CURIOUS))
        assertEquals(Gesture.HAPPY, MirrorPolicy.gestureFor(MirrorReaction.PLEASED))
        assertEquals(Gesture.SHAKE, MirrorPolicy.gestureFor(MirrorReaction.STARTLED))
    }

    @Test
    fun `lean and reaction cadence never overlap on the same tick`() {
        assertTrue(MirrorPolicy.shouldLean(0))
        assertFalse(MirrorPolicy.shouldReact(0))

        assertFalse(MirrorPolicy.shouldLean(MirrorPolicy.REACTION_TICK))
        assertTrue(MirrorPolicy.shouldReact(MirrorPolicy.REACTION_TICK))

        assertTrue(MirrorPolicy.shouldLean(MirrorPolicy.REACTION_TICK + MirrorPolicy.LEAN_INTERVAL_TICKS))
        assertFalse(MirrorPolicy.shouldReact(MirrorPolicy.REACTION_TICK + MirrorPolicy.LEAN_INTERVAL_TICKS))

        for (tick in 0..MirrorPolicy.MAX_STAY_TICKS) {
            assertFalse(MirrorPolicy.shouldLean(tick) && MirrorPolicy.shouldReact(tick))
        }
    }
}
