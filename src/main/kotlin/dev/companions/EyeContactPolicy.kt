package dev.companions

/** A small, one-shot answer to sustained eye contact. Times are entity ticks. */
internal class EyeContactPolicy(
    private val holdTicks: Int = 40,
    private val cooldownTicks: Int = 80,
) {
    private var lookingSince = -1
    private var nextAnswer = 0
    private var answeredThisLook = false
    var answered: Boolean = false
        private set

    fun update(now: Int, looking: Boolean): Boolean {
        if (!looking) {
            lookingSince = -1
            answeredThisLook = false
            answered = false
            return false
        }
        if (lookingSince < 0) lookingSince = now
        if (answeredThisLook || now < nextAnswer || now - lookingSince < holdTicks) return false

        answeredThisLook = true
        answered = true
        nextAnswer = now + cooldownTicks
        return true
    }
}
