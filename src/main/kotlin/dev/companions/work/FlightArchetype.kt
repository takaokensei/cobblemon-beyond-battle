package dev.companions.work

import net.minecraft.resources.ResourceLocation

/**
 * Reusable flight animation, sound, and particle families for every Cobblemon `canFly` species.
 *
 * Hero species in [BESPOKE] keep their dedicated Blender clip files (`companions_<species>`).
 * All other flyers resolve to one of the 7 archetypes in `companions_flight.animation.json`,
 * so wingless levitators (e.g. Mew, Haunter, Magnemite, Weezing) never flap or spawn wind gusts.
 */
enum class FlightArchetype(
    val clipPrefix: String,
    val soundId: ResourceLocation,
    val isWinged: Boolean,
    val soundInterval: Int,
    val cruiseVolume: Float,
    val burstVolume: Float,
) {
    WINGED_BIRD(
        "winged_bird",
        ResourceLocation.fromNamespaceAndPath("cobblemon", "animation.plumage.wing_flap.medium"),
        isWinged = true,
        soundInterval = 9,
        cruiseVolume = 0.55f,
        burstVolume = 1.0f,
    ),
    WINGED_MEMBRANE(
        "winged_membrane",
        ResourceLocation.fromNamespaceAndPath("cobblemon", "animation.leather.wing_flap.medium"),
        isWinged = true,
        soundInterval = 9,
        cruiseVolume = 0.55f,
        burstVolume = 1.0f,
    ),
    WINGED_SIMPLE(
        "winged_simple",
        ResourceLocation.fromNamespaceAndPath("cobblemon", "animation.leather.wing_flap.medium"),
        isWinged = true,
        soundInterval = 9,
        cruiseVolume = 0.55f,
        burstVolume = 1.0f,
    ),
    LEVITATE_PSYCHIC(
        "levitate_psychic",
        ResourceLocation.fromNamespaceAndPath("cobblemon", "impact.psychic"),
        isWinged = false,
        soundInterval = 18,
        cruiseVolume = 0.28f,
        burstVolume = 0.45f,
    ),
    LEVITATE_GHOST(
        "levitate_ghost",
        ResourceLocation.fromNamespaceAndPath("cobblemon", "impact.ghost"),
        isWinged = false,
        soundInterval = 18,
        cruiseVolume = 0.26f,
        burstVolume = 0.42f,
    ),
    LEVITATE_TECH(
        "levitate_tech",
        ResourceLocation.fromNamespaceAndPath("minecraft", "item.trident.return"),
        isWinged = false,
        soundInterval = 20,
        cruiseVolume = 0.24f,
        burstVolume = 0.42f,
    ),
    LEVITATE_FLOAT(
        "levitate_float",
        ResourceLocation.fromNamespaceAndPath("cobblemon", "move.gust.actor"),
        isWinged = false,
        soundInterval = 18,
        cruiseVolume = 0.25f,
        burstVolume = 0.40f,
    ),
    ;

    companion object {
        /** Species with bespoke flight clip files (`companions_<species>.animation.json`). */
        val BESPOKE = setOf("charizard", "pidgeot", "dragonite", "dragonair")

        private val CHITIN_FLAP = ResourceLocation.fromNamespaceAndPath("cobblemon", "animation.chitin.wing_flap.medium")
        private val STEEL_FLAP = ResourceLocation.fromNamespaceAndPath("cobblemon", "animation.steel.wing_flap.medium")
        private val LARGE_WING_SOUNDS = setOf(CHITIN_FLAP, STEEL_FLAP)

        // Derived from Cobblemon 1.8.4 `canFly` geometry (`wing_open_*`). `dragonair` stays a floater.
        val BIRD_SPECIES = setOf(
            "articuno", "braviary", "chatot", "corviknight", "corvisquire", "decidueye",
            "ducklett", "fearow", "flamigo", "fletchinder", "fletchling", "hooh", "honchkrow",
            "kilowattrel", "moltres", "murkrow", "noctowl", "pidgeot", "pidgeotto", "pidgey",
            "pidove", "pikipek", "rookidee", "rowlet", "rufflet", "spearow", "staraptor",
            "staravia", "starly", "swanna", "swellow", "taillow", "talonflame", "toucannon",
            "tranquill", "trumbeak", "unfezant", "wattrel", "xatu", "zapdos",
        )

        // Derived from Cobblemon 1.8.4 `canFly` geometry (`wing_*_base` / `wing_base_*`).
        val MEMBRANE_SPECIES = setOf("charizard", "latias", "vibrava", "volcarona")

        // Derived from Cobblemon 1.8.4 `canFly` geometry (`wing_left` / `wing_right`).
        // `chandelure` and `lampent` are intentionally treated as spectral levitators instead.
        val SIMPLE_WING_SPECIES = setOf(
            "aerodactyl", "altaria", "archeops", "beautifly", "beedrill", "butterfree",
            "clefable", "clefairy", "combee", "cottonee", "cramorant", "crobat", "cutiefly",
            "dartrix", "dragonite", "dustox", "emolga", "eternatus", "farfetchd", "flygon",
            "frosmoth", "gligar", "golbat", "heracross", "hoothoot", "hydreigon", "illumise",
            "kricketune", "latios", "ledian", "ledyba", "lugia", "masquerain", "mothim",
            "naganadel", "ninjask", "noibat", "noivern", "pelipper", "revavroom", "ribombee",
            "salamence", "scizor", "scyther", "shedinja", "sigilyph", "skarmory", "spritzee",
            "squawkabilly", "swablu", "swoobat", "togekiss", "togetic", "tropius", "venomoth",
            "vespiquen", "vikavolt", "vivillon", "volbeat", "wingull", "woobat", "yanma",
            "yanmega", "zubat",
        )

        fun of(species: String, types: Collection<String>): FlightArchetype {
            val id = species.lowercase()
            if (id in BIRD_SPECIES) return WINGED_BIRD
            if (id in MEMBRANE_SPECIES) return WINGED_MEMBRANE
            if (id in SIMPLE_WING_SPECIES) return WINGED_SIMPLE
            val norm = types.map { it.lowercase() }.toSet()
            return when {
                "psychic" in norm -> LEVITATE_PSYCHIC
                "ghost" in norm -> LEVITATE_GHOST
                "electric" in norm || "steel" in norm -> LEVITATE_TECH
                else -> LEVITATE_FLOAT
            }
        }

        /** The body width picks the Cobblemon sample and beat spacing used during cruise. */
        fun soundOf(archetype: FlightArchetype, types: Collection<String>, width: Double = 1.0): ResourceLocation {
            if (!archetype.isWinged) return archetype.soundId
            val norm = types.map { it.lowercase() }.toSet()
            val family = when {
                "bug" in norm -> CHITIN_FLAP
                "steel" in norm -> STEEL_FLAP
                else -> archetype.soundId
            }
            val size = when {
                width < 0.75 -> "small"
                width > 1.65 && family in LARGE_WING_SOUNDS -> "large"
                else -> "medium"
            }
            return ResourceLocation.fromNamespaceAndPath(family.namespace, family.path.replace(".medium", ".$size"))
        }

        fun soundInterval(archetype: FlightArchetype, width: Double): Int = when {
            !archetype.isWinged -> archetype.soundInterval
            width < 0.75 -> 6
            width > 1.65 -> 12
            else -> 9
        }

        fun soundPitch(archetype: FlightArchetype, width: Double): Float = when {
            !archetype.isWinged -> 1f
            width < 0.75 -> 1.12f
            width > 1.65 -> 0.84f
            else -> 1f
        }

        fun animationRef(species: String, types: Collection<String>, clip: String): String {
            val id = species.lowercase()
            if (id in BESPOKE) return "q.bedrock_stateful('companions_$id', '$clip')"
            return "q.bedrock_stateful('companions_flight', '${of(id, types).clipPrefix}_$clip')"
        }
    }
}
