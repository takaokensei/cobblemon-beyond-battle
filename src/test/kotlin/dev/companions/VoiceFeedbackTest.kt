package dev.companions

import dev.companions.VoiceFeedback.Stage
import kotlin.test.*

class VoiceFeedbackTest {
    @Test
    fun captionTracksTimeAndServerThreshold() {
        val state = VoiceFeedback()
        val id = state.begin(50)
        state.show(Stage.LISTENING, 100)
        assertEquals(8000L, state.remaining(100))
        assertEquals(2000L, state.remaining(6100))
        assertEquals(0L, state.remaining(8110))
        state.show(Stage.DECODING, 8200)
        assertTrue(state.result(id, "vem", 0.72f, 8300))
        assertEquals(Stage.HEARD, state.stage)
        assertEquals("vem", state.transcript)
        val retry = state.begin(8500)
        state.show(Stage.DECODING, 9000)
        assertTrue(state.result(retry, "usa lança chamas", 0.44f, 9200))
        assertEquals(Stage.UNCERTAIN, state.stage)
    }

    @Test
    fun cancellationAndReplacementDiscardLateSpeech() {
        val state = VoiceFeedback()
        val first = state.begin(0)
        state.show(Stage.DECODING, 100)
        state.clear()
        assertFalse(state.result(first, "busca", 1f, 120))
        assertEquals(Stage.IDLE, state.stage)
        val next = state.begin(130)
        state.show(Stage.DECODING, 200)
        assertFalse(state.result(first, "busca", 1f, 250))
        assertFalse(state.result(next, "", 0f, 260))
        assertEquals(Stage.EMPTY, state.stage)
        assertEquals("", state.transcript)
    }
}
