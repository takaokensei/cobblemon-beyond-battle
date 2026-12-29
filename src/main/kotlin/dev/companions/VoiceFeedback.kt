package dev.companions

/** All transitions run on the game thread. Replies belong to exactly one key press. */
class VoiceFeedback {
    enum class Stage {
        IDLE, PREPARING, READY, CONNECTING, LISTENING, DECODING, HEARD, UNCERTAIN, EMPTY, SILENT, OFFLINE, UNSUPPORTED, ERROR, TIMEOUT
    }

    var stage = Stage.IDLE
        private set
    var since = 0L
        private set
    var transcript = ""
        private set
    var confidence = 0f
        private set
    /** Share of the first download that is done. Written by the setup thread. */
    @Volatile var progress = 0f
    @Volatile var level = 0f
    private var generation = 0L

    fun show(next: Stage, now: Long) {
        level = 0f
        stage = next
        since = now
        transcript = ""
        confidence = 0f
    }

    fun begin(now: Long): Long {
        show(Stage.CONNECTING, now)
        return ++generation
    }

    fun clear() {
        generation++
        show(Stage.IDLE, 0)
    }

    fun current(id: Long) = generation == id

    fun result(id: Long, text: String, score: Float, now: Long): Boolean {
        if (!current(id) || stage != Stage.DECODING) return false
        if (text.isBlank() || text.length > 160 || text.any { it.isISOControl() }) {
            show(Stage.EMPTY, now)
            return false
        }
        if (score !in 0f..1f) {
            show(Stage.ERROR, now)
            return false
        }
        show(if (score < Orders.voiceThreshold(text)) Stage.UNCERTAIN else Stage.HEARD, now)
        transcript = text
        confidence = score
        return true
    }

    fun remaining(now: Long) = (LIMIT_MS - (now - since)).coerceIn(0, LIMIT_MS.toLong())

    companion object {
        const val LIMIT_MS = 8000
    }
}
