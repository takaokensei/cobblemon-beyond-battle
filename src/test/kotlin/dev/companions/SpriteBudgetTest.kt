package dev.companions

import dev.companions.spectacle.SpriteBudget
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpriteBudgetTest {
    @AfterTest
    fun reset() {
        SpriteBudget.configure(spriteCap = 0, markCap = 0, traceEnabled = false)
    }

    @Test
    fun uncappedFrameEmitsEverything() {
        SpriteBudget.configure(spriteCap = 0, markCap = 0)
        SpriteBudget.beginFrame(1_000_000L)
        repeat(1_500) { assertTrue(SpriteBudget.allowSprite()) }
        repeat(900) { assertTrue(SpriteBudget.allowMark()) }
        val snap = SpriteBudget.endFrame()
        assertEquals(1_500, snap.emittedSprites)
        assertEquals(0, snap.droppedSprites)
        assertEquals(900, snap.emittedMarks)
        assertEquals(0, snap.droppedMarks)
        assertEquals(1, snap.spriteStride)
        assertEquals(1, snap.markStride)
    }

    @Test
    fun cappedFrameThinsEvenlyOnNextFrameAndNeverExceedsCap() {
        SpriteBudget.configure(spriteCap = 100, markCap = 50)

        // Frame 1: stride starts at 1, hard cap stops strictly at 100 sprites / 50 marks.
        SpriteBudget.beginFrame(1_000_000L)
        val frame1Sprites = (0 until 300).count { SpriteBudget.allowSprite() }
        val frame1Marks = (0 until 120).count { SpriteBudget.allowMark() }
        val snap1 = SpriteBudget.endFrame()
        assertEquals(100, frame1Sprites)
        assertEquals(200, snap1.droppedSprites)
        assertEquals(50, frame1Marks)
        assertEquals(70, snap1.droppedMarks)

        // Frame 2: stride adapts to ceil(300 / 100) = 3 and ceil(120 / 50) = 3 so every pass stays visible.
        SpriteBudget.beginFrame(17_000_000L)
        assertEquals(3, SpriteBudget.spriteStride)
        assertEquals(3, SpriteBudget.markStride)
        val frame2Indices = (0 until 300).filter { SpriteBudget.allowSprite() }
        val snap2 = SpriteBudget.endFrame()
        assertEquals(100, frame2Indices.size)
        assertEquals(0, frame2Indices.first())
        assertEquals(297, frame2Indices.last())
        assertEquals(100, snap2.emittedSprites)
        assertEquals(200, snap2.droppedSprites)
        assertTrue(snap2.frameIntervalMs in 15.9..16.1)
    }

    @Test
    fun underBudgetFrameResetsStrideBackToOne() {
        SpriteBudget.configure(spriteCap = 100, markCap = 100)

        // Heavy frame raises stride.
        SpriteBudget.beginFrame(1_000_000L)
        repeat(250) { SpriteBudget.allowSprite() }
        SpriteBudget.endFrame()

        // Light frame drops below cap.
        SpriteBudget.beginFrame(2_000_000L)
        assertEquals(3, SpriteBudget.spriteStride)
        repeat(60) { SpriteBudget.allowSprite() }
        SpriteBudget.endFrame()

        // Following frame returns to full fidelity (stride 1).
        SpriteBudget.beginFrame(3_000_000L)
        assertEquals(1, SpriteBudget.spriteStride)
        repeat(80) { assertTrue(SpriteBudget.allowSprite()) }
        val snap = SpriteBudget.endFrame()
        assertEquals(80, snap.emittedSprites)
        assertEquals(0, snap.droppedSprites)
    }

    @Test
    fun hardCapProtectsAgainstBurstEvenWithStride() {
        SpriteBudget.configure(spriteCap = 10, markCap = 5)
        SpriteBudget.beginFrame(1_000_000L)
        repeat(15) { SpriteBudget.allowSprite() }
        SpriteBudget.endFrame()

        SpriteBudget.beginFrame(2_000_000L)
        assertEquals(2, SpriteBudget.spriteStride)
        val emitted = (0 until 50).count { SpriteBudget.allowSprite() }
        assertEquals(10, emitted)
        assertFalse(SpriteBudget.allowSprite())
    }
}
