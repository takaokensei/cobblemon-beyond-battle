package dev.companions

import com.google.gson.JsonParser

/**
 * One motion for each way of attacking, fitted to each body by `tools/blender/retarget/`.
 * Every move of a kind plays the same clip, moved in time so that it hits or releases when the move does.
 */
enum class SharedKind(val contact: Boolean, val beat: Int = 24) {
    BITE(true, 21), RAM(true), STRIKE(true), SLAM(true), BREATH(false), FLING(false), CAST(false);

    val group = "companions_${name.lowercase()}"

    /** The species that have a clip. The others keep what they played before. */
    val species: Set<String> by lazy {
        val path = "/assets/companions/bedrock/animations/$group.animation.json"
        checkNotNull(SharedKind::class.java.getResourceAsStream(path)) { path }.reader().use { file ->
            JsonParser.parseReader(file).asJsonObject.getAsJsonObject("animations").keySet().mapTo(HashSet()) { it.substringAfterLast('.') }
        }
    }
}

data class SharedMotion(val kind: SharedKind, val tick: Int, val hold: Int = HOLD) {
    /** `group:clip`, as Cobblemon reads it. The client makes the `_at` versions, see `RetimedClips`. */
    fun name(species: String): String? {
        if (species !in kind.species) return null
        val clip = "${kind.group}:animation.${kind.group}.$species"
        val held = if (hold == HOLD) "" else "for$hold"
        return if (tick == kind.beat && held.isEmpty()) clip else "${clip}_at$tick$held"
    }

    companion object {
        /** A breath stays open for these ticks after the release. Only a longer jet needs another number. */
        const val HOLD = 16

        // Ticks after the clip starts. They come from the timeline of each move: the hit for a contact move, and the
        // moment the effect leaves the body for the others. A few leave at once, and the body needs some ticks to move.
        private val moves = buildMap {
            fun put(kind: SharedKind, vararg ticks: Pair<Int, String>) {
                for ((tick, names) in ticks) for (name in names.split(' ')) {
                    check(put(name, SharedMotion(kind, tick)) == null) { "Two shared motions for $name" }
                }
            }
            put(SharedKind.BITE,
                21 to "bite crunch firefang icefang thunderfang poisonfang hyperfang superfang",
                22 to "leechlife", 23 to "lick")
            put(SharedKind.RAM,
                17 to "suckerpunch", 24 to "frustration horndrill return",
                25 to "tackle flamecharge flamewheel aerialace pursuit", 27 to "quickattack playrough", 30 to "hornattack")
            put(SharedKind.STRIKE,
                23 to "firepunch icepunch thunderpunch", 24 to "scratch dragonclaw shadowclaw drainpunch",
                25 to "pound bulletpunch", 29 to "closecombat")
            put(SharedKind.SLAM,
                8 to "bulldoze", 16 to "seismictoss", 21 to "rockslide",
                24 to "stomp bodyslam mudsport watersport", 25 to "lavaplume eruption")
            put(SharedKind.BREATH,
                14 to "mysticalfire", 23 to "sing", 24 to "watergun",
                25 to "hydropump bubble bubblebeam ember dragonbreath dragonrage fireblast firespin flameburst pyroball " +
                    "acid acidspray sludge sludgebomb mudbomb poisongas smokescreen powdersnow blizzard sonicboom " +
                    "stringshot supersonic disarmingvoice",
                26 to "frostbreath", 27 to "icywind icebeam aurorabeam", 29 to "hyperbeam")
            put("flamethrower", SharedMotion(SharedKind.BREATH, Timing.EMIT, Timing.FIRE_TICKS))
            put(SharedKind.FLING,
                6 to "iceshard", 8 to "razorleaf magicalleaf", 23 to "powder ragepowder", 24 to "tailwhip leafstorm",
                25 to "leafage rockthrow sandattack watershuriken present gust fairywind leechseed seedbomb eggbomb " +
                    "sleeppowder stunspore poisonpowder spore")
            put(SharedKind.CAST,
                8 to "cottonguard swordsdance kinesis nastyplot", 10 to "haze mist infestation", 11 to "protect",
                13 to "scaryface", 15 to "doubleteam", 22 to "solarbeam waterpulse",
                23 to "hypnosis thunderwave toxic dracometeor",
                24 to "aurasphere absorb megadrain gigadrain confusion psychic hiddenpower thundershock thunderbolt lightscreen reflect",
                25 to "thunder nightshade willowisp", 27 to "psybeam leer", 33 to "shadowball")
        }

        fun of(move: String): SharedMotion? = moves[move]
        val all: Map<String, SharedMotion> get() = moves
    }
}
