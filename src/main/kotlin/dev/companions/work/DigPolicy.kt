package dev.companions.work

import java.util.Locale

/**
 * Pure domain rules for treasure digging: eligibility (Ground types and good noses),
 * natural diggable ground, the one-find-per-day quota, and small biome/surface finds.
 */
object DigPolicy {
    const val TICKS_PER_DAY = 24_000L

    val GOOD_NOSE_SPECIES: Set<String> = setOf(
        "growlithe", "arcanine", "eevee", "vaporeon", "jolteon", "flareon",
        "espeon", "umbreon", "leafeon", "glaceon", "sylveon",
        "lillipup", "herdier", "stoutland", "poochyena", "mightyena",
        "houndour", "houndoom", "zigzagoon", "linoone", "obstagoon",
        "vulpix", "ninetales", "yamper", "boltund", "fidough", "dachsbun",
        "greavard", "houndstone", "maschiff", "mabosstiff", "smeargle",
        "teddiursa", "ursaring", "ursaluna", "meowth", "persian", "perrserker",
        "pachirisu", "buneary", "lopunny", "riolu", "lucario", "zorua", "zoroark",
        "rockruff", "lycanroc", "snubbull", "granbull", "swinub", "piloswine", "mamoswine",
        "shinx", "luxio", "luxray", "sprigatito", "floragato", "meowscarada",
        "pawmi", "pawmo", "pawmot", "sentret", "furret", "skitty", "delcatty",
        "glameow", "purugly", "patrat", "watchog", "minccino", "cinccino",
        "nickit", "thievul", "bunnelby", "diggersby",
        "sandshrew", "sandslash", "diglett", "dugtrio", "drilbur", "excadrill",
        "phanpy", "donphan", "cubone", "marowak", "gible", "gabite", "garchomp",
    )

    val GOOD_NOSE_ABILITIES: Set<String> = setOf(
        "pickup", "honeygather", "sandrush", "sandforce", "sandveil", "arenatrap", "frisk", "keeneye",
    )

    val DIG_MOVES: Set<String> = setOf(
        "dig", "odorsleuth", "covet", "sandattack", "mudslap",
    )

    val DIGGABLE_BLOCKS: Set<String> = setOf(
        "minecraft:dirt",
        "minecraft:coarse_dirt",
        "minecraft:rooted_dirt",
        "minecraft:grass_block",
        "minecraft:podzol",
        "minecraft:mycelium",
        "minecraft:mud",
        "minecraft:sand",
        "minecraft:red_sand",
        "minecraft:gravel",
        "minecraft:clay",
        "minecraft:soul_sand",
        "minecraft:soul_soil",
        "minecraft:moss_block",
        "minecraft:snow_block",
    )

    data class TreasureEntry(val itemId: String, val count: Int, val weight: Int)

    private val sandLoot = listOf(
        TreasureEntry("minecraft:bone", 1, 22),
        TreasureEntry("minecraft:flint", 1, 20),
        TreasureEntry("minecraft:raw_copper", 1, 18),
        TreasureEntry("minecraft:iron_nugget", 2, 18),
        TreasureEntry("minecraft:gold_nugget", 2, 12),
        TreasureEntry("minecraft:glass_bottle", 1, 6),
        TreasureEntry("minecraft:nautilus_shell", 1, 3),
        TreasureEntry("minecraft:emerald", 1, 1),
    )

    private val gravelLoot = listOf(
        TreasureEntry("minecraft:flint", 2, 26),
        TreasureEntry("minecraft:clay_ball", 2, 22),
        TreasureEntry("minecraft:iron_nugget", 2, 18),
        TreasureEntry("minecraft:raw_iron", 1, 14),
        TreasureEntry("minecraft:gold_nugget", 2, 11),
        TreasureEntry("minecraft:amethyst_shard", 1, 7),
        TreasureEntry("minecraft:emerald", 1, 2),
    )

    private val mudLoot = listOf(
        TreasureEntry("minecraft:clay_ball", 2, 24),
        TreasureEntry("minecraft:bone", 1, 20),
        TreasureEntry("minecraft:stick", 2, 14),
        TreasureEntry("minecraft:brown_mushroom", 1, 12),
        TreasureEntry("minecraft:glow_berries", 1, 10),
        TreasureEntry("minecraft:raw_copper", 1, 10),
        TreasureEntry("minecraft:iron_nugget", 2, 7),
        TreasureEntry("minecraft:gold_nugget", 2, 3),
    )

    private val soilLoot = listOf(
        TreasureEntry("minecraft:bone", 1, 18),
        TreasureEntry("minecraft:flint", 1, 14),
        TreasureEntry("minecraft:iron_nugget", 2, 16),
        TreasureEntry("minecraft:coal", 1, 14),
        TreasureEntry("minecraft:wheat_seeds", 2, 10),
        TreasureEntry("minecraft:carrot", 1, 8),
        TreasureEntry("minecraft:potato", 1, 8),
        TreasureEntry("minecraft:raw_iron", 1, 5),
        TreasureEntry("minecraft:gold_nugget", 2, 4),
        TreasureEntry("minecraft:amethyst_shard", 1, 2),
        TreasureEntry("minecraft:emerald", 1, 1),
    )

    private fun norm(raw: String?): String =
        raw?.lowercase(Locale.ROOT)?.replace(" ", "")?.replace("_", "")?.replace("-", "") ?: ""

    /** Returns the reason key (`ground`, `nose`, `ability`, `move`) if eligible, or `null` otherwise. */
    fun eligibilityReason(
        types: Collection<String>,
        species: String,
        ability: String? = null,
        moves: Collection<String> = emptyList(),
    ): String? {
        if (types.any { it.equals("ground", ignoreCase = true) }) return "ground"
        if (norm(species) in GOOD_NOSE_SPECIES) return "nose"
        if (norm(ability) in GOOD_NOSE_ABILITIES) return "ability"
        if (moves.any { norm(it) in DIG_MOVES }) return "move"
        return null
    }

    /** Java-friendly check used by both server execution and the order wheel. */
    @JvmStatic
    fun canDig(
        types: Collection<String>,
        species: String,
        ability: String?,
        moves: Collection<String>,
    ): Boolean = eligibilityReason(types, species, ability, moves) != null

    fun isDiggableBlockId(blockId: String): Boolean = blockId.lowercase(Locale.ROOT) in DIGGABLE_BLOCKS

    fun dayOf(dayTime: Long): Long = dayTime.coerceAtLeast(0L) / TICKS_PER_DAY

    fun canDigToday(lastDugDay: Long?, currentDay: Long): Boolean =
        lastDugDay == null || lastDugDay < currentDay

    fun lootTableFor(blockId: String): List<TreasureEntry> = when (blockId.lowercase(Locale.ROOT)) {
        "minecraft:sand", "minecraft:red_sand" -> sandLoot
        "minecraft:gravel", "minecraft:clay" -> gravelLoot
        "minecraft:mud", "minecraft:rooted_dirt", "minecraft:podzol", "minecraft:mycelium" -> mudLoot
        else -> soilLoot
    }

    /** Deterministically selects one small treasure using [roll] in `[0.0, 1.0)`. */
    fun rollTreasure(blockId: String, roll: Double): TreasureEntry {
        val table = lootTableFor(blockId)
        val total = table.sumOf { it.weight }
        val clamped = roll.coerceIn(0.0, 0.9999999)
        var target = (clamped * total).toInt()
        for (entry in table) {
            if (target < entry.weight) return entry
            target -= entry.weight
        }
        return table.last()
    }
}
