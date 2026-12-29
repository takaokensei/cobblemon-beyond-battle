package dev.companions.spectacle

import kotlin.math.ceil

/**
 * Pure per-frame budget and adaptive stride thinning for spectacle sprites and mark quads.
 *
 * When a frame stays under budget, stride is 1 and nothing is skipped.
 * When heavy multi-partner casts exceed the budget, the next frame raises stride evenly so
 * every active move stays readable instead of starving later effects in the render list.
 *
 * System properties (read once at startup, or changed in tests via [configure]):
 * - `-Dcompanions.spriteCap=<N>` (default from [DEFAULT_SPRITE_CAP]; `0` disables the cap)
 * - `-Dcompanions.markCap=<N>` (default from [DEFAULT_MARK_CAP]; `0` disables the cap)
 * - `-Dcompanions.traceFrames=true` (logs frame statistics every frame with emitted geometry)
 */
object SpriteBudget {
    // Tuned from the 6-partner real-game benchmark (uncapped peak: 1,623 sprites / 14,596 marks).
    // Leaves 1-2 partners uncapped while bounding 6 simultaneous full-power casts.
    const val DEFAULT_SPRITE_CAP = 480
    const val DEFAULT_MARK_CAP = 2_400
    private const val MAX_STRIDE = 8

    @Volatile var spriteCap: Int = parseCap("companions.spriteCap", DEFAULT_SPRITE_CAP)
        private set
    @Volatile var markCap: Int = parseCap("companions.markCap", DEFAULT_MARK_CAP)
        private set
    @Volatile var traceEnabled: Boolean = java.lang.Boolean.getBoolean("companions.traceFrames")
        private set

    private var frameOpen = false
    private var frameStartNanos = 0L
    private var lastFrameStartNanos = 0L
    private var lastFrameIntervalMs = 0.0

    var frameIndex: Long = 0L
        private set
    var attemptedSprites: Int = 0
        private set
    var emittedSprites: Int = 0
        private set
    var droppedSprites: Int = 0
        private set
    var attemptedMarks: Int = 0
        private set
    var emittedMarks: Int = 0
        private set
    var droppedMarks: Int = 0
        private set
    var drawCalls: Int = 0
        private set
    var drawNanos: Long = 0L
        private set

    var spriteStride: Int = 1
        private set
    var markStride: Int = 1
        private set

    private var prevAttemptedSprites = 0
    private var prevAttemptedMarks = 0

    data class Snapshot(
        val frame: Long,
        val spriteStride: Int,
        val markStride: Int,
        val attemptedSprites: Int,
        val emittedSprites: Int,
        val droppedSprites: Int,
        val attemptedMarks: Int,
        val emittedMarks: Int,
        val droppedMarks: Int,
        val drawCalls: Int,
        val drawMs: Double,
        val frameIntervalMs: Double,
    )

    private fun parseCap(prop: String, fallback: Int): Int {
        val raw = System.getProperty(prop)?.trim()?.toIntOrNull() ?: return fallback
        return raw.coerceAtLeast(0)
    }

    /** Overrides caps and tracing for tests or runtime tuning. Resets thinning history. */
    fun configure(spriteCap: Int, markCap: Int, traceEnabled: Boolean = false) {
        this.spriteCap = spriteCap.coerceAtLeast(0)
        this.markCap = markCap.coerceAtLeast(0)
        this.traceEnabled = traceEnabled
        prevAttemptedSprites = 0
        prevAttemptedMarks = 0
        spriteStride = 1
        markStride = 1
        resetCounters()
        frameOpen = false
        frameIndex = 0L
        lastFrameStartNanos = 0L
        lastFrameIntervalMs = 0.0
    }

    fun beginFrame(nowNanos: Long = System.nanoTime()) {
        if (frameOpen) endFrame()
        frameOpen = true
        frameIndex++
        if (lastFrameStartNanos != 0L) {
            lastFrameIntervalMs = (nowNanos - lastFrameStartNanos) / 1_000_000.0
        }
        lastFrameStartNanos = nowNanos
        frameStartNanos = nowNanos
        spriteStride = computeStride(prevAttemptedSprites, spriteCap)
        markStride = computeStride(prevAttemptedMarks, markCap)
        resetCounters()
    }

    fun computeStride(previousAttempted: Int, cap: Int): Int {
        if (cap <= 0 || previousAttempted <= cap) return 1
        return ceil(previousAttempted.toDouble() / cap.toDouble()).toInt().coerceIn(2, MAX_STRIDE)
    }

    fun allowSprite(): Boolean {
        attemptedSprites++
        val cap = spriteCap
        if (cap <= 0) {
            emittedSprites++
            return true
        }
        if (emittedSprites >= cap) {
            droppedSprites++
            return false
        }
        if (spriteStride > 1 && ((attemptedSprites - 1) % spriteStride) != 0) {
            droppedSprites++
            return false
        }
        emittedSprites++
        return true
    }

    fun allowMark(): Boolean {
        attemptedMarks++
        val cap = markCap
        if (cap <= 0) {
            emittedMarks++
            return true
        }
        if (emittedMarks >= cap) {
            droppedMarks++
            return false
        }
        if (markStride > 1 && ((attemptedMarks - 1) % markStride) != 0) {
            droppedMarks++
            return false
        }
        emittedMarks++
        return true
    }

    fun recordDraw(nanos: Long) {
        drawCalls++
        if (nanos > 0L) drawNanos += nanos
    }

    fun endFrame(): Snapshot {
        val snap = Snapshot(
            frame = frameIndex,
            spriteStride = spriteStride,
            markStride = markStride,
            attemptedSprites = attemptedSprites,
            emittedSprites = emittedSprites,
            droppedSprites = droppedSprites,
            attemptedMarks = attemptedMarks,
            emittedMarks = emittedMarks,
            droppedMarks = droppedMarks,
            drawCalls = drawCalls,
            drawMs = drawNanos / 1_000_000.0,
            frameIntervalMs = lastFrameIntervalMs,
        )
        prevAttemptedSprites = attemptedSprites
        prevAttemptedMarks = attemptedMarks
        frameOpen = false
        return snap
    }

    private fun resetCounters() {
        attemptedSprites = 0
        emittedSprites = 0
        droppedSprites = 0
        attemptedMarks = 0
        emittedMarks = 0
        droppedMarks = 0
        drawCalls = 0
        drawNanos = 0L
    }
}
