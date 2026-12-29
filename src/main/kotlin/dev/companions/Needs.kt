package dev.companions

import java.util.UUID

internal enum class Pastime { SNIFF, BEE, WATCH, PLAY, WARM, NAP, VISIT, FETCH, ALERT }

/** One short memory per Pokémon and trainer. No world, entity references, save data or offline simulation. */
internal class Needs(val owner: UUID) {
    private var energy = 65
    private var curiosity = 53
    private var affection = 30
    private var boredom = 39
    private var last: Pastime? = null
    private var lastTime = -1L
    private var success: PartnerCommand? = null
    private var praiseBy = 0L
    private var favourite: PartnerCommand? = null
    private var practiceUntil = 0L
    private var culprit: UUID? = null
    private var waryUntil = 0L

    fun hurt(by: UUID, now: Long) {
        culprit = by
        waryUntil = now + 600
    }

    fun remembers(who: UUID, now: Long) = who == culprit && now < waryUntil

    fun completed(command: PartnerCommand, now: Long) {
        success = command
        praiseBy = now + 160
    }

    fun pet(now: Long) {
        affection = 0
        if (now < praiseBy && success != null) {
            favourite = success
            practiceUntil = now + 2400
            success = null
        }
    }

    fun trained(now: Long) = favourite == PartnerCommand.FETCH && now < practiceUntil

    fun choose(now: Long, nature: String, friendship: Int, dark: Boolean, options: Set<Pastime>, flowerBias: Int = 0): Pastime? {
        val seconds = if (lastTime < 0) 0 else ((now - lastTime) / 20).toInt().coerceIn(0, 10)
        lastTime = now
        energy = (energy - seconds * 2).coerceAtLeast(0)
        curiosity = (curiosity + seconds * 3).coerceAtMost(100)
        affection = (affection + seconds * 2).coerceAtMost(100)
        boredom = (boredom + seconds * 4).coerceAtMost(100)
        val trust = friendship.coerceIn(0, 255) / 5
        val bias = when (nature) {
            "naive", "quirky", "rash", "mild" -> Pastime.SNIFF
            "brave", "bold", "serious", "careful", "adamant" -> Pastime.WATCH
            "relaxed", "lax", "quiet", "docile" -> Pastime.NAP
            "jolly", "hasty", "impish", "naughty", "hardy" -> Pastime.PLAY
            "calm", "gentle", "modest" -> Pastime.WARM
            else -> Pastime.VISIT
        }
        fun score(p: Pastime): Int {
            val base = when (p) {
                Pastime.ALERT -> 180
                Pastime.FETCH -> if (trained(now)) 106 + trust else -100
                Pastime.SNIFF -> curiosity + flowerBias
                Pastime.BEE -> curiosity - 8 + flowerBias
                Pastime.WATCH -> (curiosity + boredom) / 2
                Pastime.PLAY -> boredom + trust / 2
                Pastime.WARM -> 47 + (if (dark) 27 else 0)
                Pastime.NAP -> 100 - energy + (if (dark) 16 else 0)
                Pastime.VISIT -> affection + trust +
                    (if (favourite == PartnerCommand.COME && now < practiceUntil) 40 else 0)
            }
            return base + (if (bias == p) 38 else 0) - (if (p == last) 50 else 0)
        }
        return options.maxByOrNull(::score)?.takeIf { score(it) >= 42 }
    }

    fun enjoyed(activity: Pastime) {
        last = activity
        when (activity) {
            Pastime.SNIFF, Pastime.BEE, Pastime.WATCH -> curiosity = 4
            Pastime.PLAY, Pastime.FETCH -> boredom = 0
            Pastime.VISIT -> affection = 0
            Pastime.NAP -> energy = 100
            Pastime.WARM -> energy = (energy + 20).coerceAtMost(100)
            Pastime.ALERT -> culprit = null
        }
    }
}
