package dev.companions

import java.util.UUID

enum class PartnerMood { CALM, SAD, ANGRY }

enum class PreNapIdle { LOOK_AROUND, SIT, STRETCH, HABIT, SHORT_WALK }

object MoodPolicy {
    const val IDLE_SCAN_TICKS = 8
    const val CONCERN_TICKS = 60
    const val COMFORT_TICKS = 200
    const val THREAT_RANGE = 7.0
    const val LOW_HP_NUMERATOR = 1
    const val LOW_HP_DENOMINATOR = 3
    const val HURT_MEMORY_TICKS = 60
    const val REACTION_COOLDOWN_TICKS = 100
    const val MIN_NAP_TICKS = 60 * 20
    const val MAX_NAP_TICKS = 240 * 20
    const val PRE_NAP_LEAD_TICKS = 12 * 20

    private val SLEEPY_NATURES = setOf("relaxed", "quiet", "calm", "gentle", "sassy", "bashful", "docile")
    private val ACTIVE_NATURES = setOf("jolly", "hasty", "naive", "impish", "hardy", "adamant", "brave", "naughty")

    fun isSleepyNature(natureId: String): Boolean =
        natureId.lowercase() in SLEEPY_NATURES

    /**
     * Randomized delay before a calm, grounded partner nods off beside its trainer:
     * always between 1 and 4 minutes (1200..4800 ticks), sooner at night and for sleepy natures,
     * later during the day and for energetic natures.
     */
    fun napDelayTicks(isNight: Boolean, natureId: String, roll: Double): Int {
        val r = roll.coerceIn(0.0, 1.0)
        var factor = if (isNight) 0.65 else 1.20
        val key = natureId.lowercase()
        if (key in SLEEPY_NATURES) factor *= 0.72
        else if (key in ACTIVE_NATURES) factor *= 1.25
        val raw = MIN_NAP_TICKS + (MAX_NAP_TICKS - MIN_NAP_TICKS) * r
        return (raw * factor).toInt().coerceIn(MIN_NAP_TICKS, MAX_NAP_TICKS)
    }

    /** Picks a pre-nap idle action, never repeating [previous] twice in a row. */
    fun pickPreNapIdle(previous: PreNapIdle?, roll: Int): PreNapIdle {
        val pool = PreNapIdle.entries.filter { it != previous }
        return pool[Math.floorMod(roll, pool.size)]
    }

    fun isLowHealth(currentHp: Int, maxHp: Int): Boolean =
        maxHp > 0 && currentHp > 0 &&
            currentHp.toLong() * LOW_HP_DENOMINATOR <= maxHp.toLong() * LOW_HP_NUMERATOR

    /**
     * Pure mood priority:
     * 1. ANGRY when a hostile mob is close with line of sight (protective stance, no combat).
     * 2. SAD when the partner is low on HP or the trainer was recently hurt.
     * 3. CALM otherwise (preserves shared gaze, crouch greeting, and peaceful nap).
     */
    fun evaluate(
        hasNearbyThreat: Boolean,
        partnerLowHp: Boolean,
        trainerRecentlyHurt: Boolean,
    ): PartnerMood = when {
        hasNearbyThreat -> PartnerMood.ANGRY
        partnerLowHp || trainerRecentlyHurt -> PartnerMood.SAD
        else -> PartnerMood.CALM
    }

    fun shouldReact(
        previous: PartnerMood,
        next: PartnerMood,
        tick: Int,
        lastReactionTick: Int,
    ): Boolean {
        if (next == PartnerMood.CALM) return false
        return next != previous || tick - lastReactionTick >= REACTION_COOLDOWN_TICKS
    }

    fun moodClips(mood: PartnerMood): Set<String>? = when (mood) {
        PartnerMood.ANGRY -> linkedSetOf("angry", "cry")
        PartnerMood.SAD -> linkedSetOf("sad", "cry")
        PartnerMood.CALM -> null
    }
}

/** Observed only while this particular partner is out. A new wound breaks reassurance. */
internal class MoodMemory(private var health: Int) {
    private var apartSince = -1
    private var sadUntil = 0
    private var soothedUntil = 0
    private var comfortedThreat: UUID? = null
    private var comfortedHit = -1
    var watching: UUID? = null

    fun observe(now: Int, hp: Int, apart: Boolean) {
        if (hp in 1 until health) hurt(now)
        health = hp
        if (!apart) apartSince = -1
        else {
            if (apartSince < 0) apartSince = now
            if (now - apartSince >= ALONE_TICKS) sadUntil = now + MoodPolicy.CONCERN_TICKS
        }
    }

    fun hurt(now: Int) {
        sadUntil = now + MoodPolicy.CONCERN_TICKS
        soothedUntil = 0
    }

    fun comfort(now: Int, lastHit: Int) {
        apartSince = -1
        sadUntil = 0
        soothedUntil = now + MoodPolicy.COMFORT_TICKS
        comfortedThreat = watching
        comfortedHit = lastHit
    }

    fun sad(now: Int) = now < sadUntil
    fun soothed(now: Int) = now < soothedUntil
    fun reassured(now: Int, target: UUID, lastHit: Int) =
        soothed(now) && target == comfortedThreat && lastHit == comfortedHit

    companion object {
        const val ALONE_TICKS = 30 * 20
    }
}
