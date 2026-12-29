package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartnerMoodTest {
    @Test
    fun `mood priority prefers angry over sad and calm`() {
        assertEquals(PartnerMood.CALM, MoodPolicy.evaluate(false, false, false))
        assertEquals(PartnerMood.SAD, MoodPolicy.evaluate(false, true, false))
        assertEquals(PartnerMood.SAD, MoodPolicy.evaluate(false, false, true))
        assertEquals(PartnerMood.ANGRY, MoodPolicy.evaluate(true, false, false))
        assertEquals(PartnerMood.ANGRY, MoodPolicy.evaluate(true, true, true))
    }

    @Test
    fun `low health threshold matches one third and ignores fainted or empty max`() {
        assertTrue(MoodPolicy.isLowHealth(1, 3))
        assertTrue(MoodPolicy.isLowHealth(20, 60))
        assertFalse(MoodPolicy.isLowHealth(21, 60))
        assertFalse(MoodPolicy.isLowHealth(0, 60))
        assertFalse(MoodPolicy.isLowHealth(1, 0))
    }

    @Test
    fun `reactions fire on mood change or after cooldown and never when calm`() {
        assertFalse(MoodPolicy.shouldReact(PartnerMood.ANGRY, PartnerMood.CALM, 500, 0))
        assertTrue(MoodPolicy.shouldReact(PartnerMood.CALM, PartnerMood.SAD, 10, 8))
        assertTrue(MoodPolicy.shouldReact(PartnerMood.SAD, PartnerMood.ANGRY, 12, 10))
        assertFalse(MoodPolicy.shouldReact(PartnerMood.ANGRY, PartnerMood.ANGRY, 50, 10))
        assertTrue(MoodPolicy.shouldReact(PartnerMood.ANGRY, PartnerMood.ANGRY, 110, 10))
    }

    @Test
    fun `clip preference falls back to cry and calm has no clip`() {
        assertEquals(listOf("angry", "cry"), MoodPolicy.moodClips(PartnerMood.ANGRY)?.toList())
        assertEquals(listOf("sad", "cry"), MoodPolicy.moodClips(PartnerMood.SAD)?.toList())
        assertNull(MoodPolicy.moodClips(PartnerMood.CALM))
    }

    @Test
    fun `separation must be continuous and comfort never hides another injury`() {
        val state = MoodMemory(90)
        state.observe(0, 90, true)
        state.observe(590, 90, false)
        state.observe(600, 90, true)
        state.observe(1199, 90, true)
        assertFalse(state.sad(1199))
        state.observe(1200, 90, true)
        assertTrue(state.sad(1200))
        state.observe(1201, 90, false)
        assertTrue(state.sad(1201))
        val foe = java.util.UUID.randomUUID()
        state.watching = foe
        state.comfort(1202, 200)
        assertFalse(state.sad(1202))
        assertTrue(state.reassured(1203, foe, 200))
        assertFalse(state.reassured(1204, foe, 204))
        state.observe(1205, 89, false)
        assertTrue(state.sad(1205))
        assertFalse(state.soothed(1205))
    }

    @Test
    fun `nap delay stays between one and four minutes and favors night and sleepy natures`() {
        for (night in listOf(false, true)) {
            for (nature in listOf("relaxed", "quiet", "jolly", "hasty", "neutral")) {
                for (roll in listOf(0.0, 0.25, 0.5, 0.75, 1.0)) {
                    val ticks = MoodPolicy.napDelayTicks(night, nature, roll)
                    assertTrue(
                        ticks in MoodPolicy.MIN_NAP_TICKS..MoodPolicy.MAX_NAP_TICKS,
                        "Expected 1..4 min for night=$night nature=$nature roll=$roll, got $ticks",
                    )
                }
            }
        }
        val nightSleepy = MoodPolicy.napDelayTicks(isNight = true, "relaxed", 0.5)
        val daySleepy = MoodPolicy.napDelayTicks(isNight = false, "relaxed", 0.5)
        val dayActive = MoodPolicy.napDelayTicks(isNight = false, "jolly", 0.5)
        assertTrue(nightSleepy < daySleepy, "Night should nap sooner than day ($nightSleepy vs $daySleepy)")
        assertTrue(daySleepy < dayActive, "Sleepy nature should nap sooner than active ($daySleepy vs $dayActive)")
    }

    @Test
    fun `pre-nap idle never repeats the previous choice`() {
        for (prev in PreNapIdle.entries) {
            val others = (0..3).map { MoodPolicy.pickPreNapIdle(prev, it) }.toSet()
            assertFalse(prev in others, "Repeated $prev")
            assertEquals(PreNapIdle.entries.toSet() - prev, others)
        }
        assertEquals(PreNapIdle.entries.toSet(), (0..4).map { MoodPolicy.pickPreNapIdle(null, it) }.toSet())
    }
}
