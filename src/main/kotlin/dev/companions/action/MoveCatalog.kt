package dev.companions.action

import java.io.InputStream
import java.nio.charset.StandardCharsets

/**
 * Loads data-driven move specs from JSON resources (`data/companions/companions/moves/<id>.json`)
 * with validated built-in defaults so pure-JVM tests work identically without a server.
 */
object MoveCatalog {
    val FLAMETHROWER = MoveSpec(
        id = "flamethrower",
        displayNamePtBr = "Lança-chamas",
        mechanism = MoveMechanism.BEAM,
        minRange = 0.75,
        maxRange = 12.0,
        sustainRange = 14.0,
        approachMaxRange = 18.0,
        supportedTargets = setOf(TargetKind.BLOCK, TargetKind.ENTITY),
        allowedGatherKinds = emptySet(),
        allowedBlockTags = emptySet(),
        chargeTicks = 8,
        emitTicks = 24,
        contactDelayTicks = 4,
        restTicks = 8,
        cooldownTicks = 30,
        causesFireWhenEnabled = true,
        breaksBlocksWhenEnabled = false,
        cobblemonMoveNames = setOf("flamethrower"),
    )

    val SOLAR_BEAM = FLAMETHROWER.copy(
        id = "solarbeam",
        displayNamePtBr = "Raio Solar",
        chargeTicks = 22,
        emitTicks = 15,
        contactDelayTicks = 3,
        restTicks = 11,
        cooldownTicks = 40,
        causesFireWhenEnabled = false,
        cobblemonMoveNames = setOf("solarbeam"),
    )

    val SURF = SOLAR_BEAM.copy(
        id = "surf",
        mechanism = MoveMechanism.AREA,
        displayNamePtBr = "Surfe",
        chargeTicks = 8,
        emitTicks = 20,
        contactDelayTicks = 19,
        restTicks = 12,
        cobblemonMoveNames = setOf("surf"),
    )

    val WATERFALL = MoveSpec(
        id = "waterfall",
        displayNamePtBr = "Cachoeira",
        mechanism = MoveMechanism.PROJECTILE,
        minRange = 0.75,
        maxRange = 10.0,
        sustainRange = 12.0,
        approachMaxRange = 18.0,
        supportedTargets = setOf(TargetKind.BLOCK, TargetKind.ENTITY),
        allowedGatherKinds = emptySet(),
        allowedBlockTags = emptySet(),
        // Exact hit at 1.4 s (28 ticks) to match the body clip timing in docs/queue/before-1.0.md.
        chargeTicks = 24,
        emitTicks = 22,
        contactDelayTicks = 4,
        restTicks = 12,
        cooldownTicks = 40,
        causesFireWhenEnabled = false,
        breaksBlocksWhenEnabled = false,
        cobblemonMoveNames = setOf("waterfall"),
    )

    // The three-tick launch matches Dragonite's snap. Contact at 1.60 s, idle at 2.50 s.
    val HYPER_BEAM = SOLAR_BEAM.copy(
        id = "hyperbeam",
        displayNamePtBr = "Hiper Raio",
        chargeTicks = 29,
        emitTicks = 11,
        contactDelayTicks = 3,
        restTicks = 10,
        cooldownTicks = 70,
        cobblemonMoveNames = setOf("hyperbeam"),
    )

    val CUT = MoveSpec(
        id = "cut",
        displayNamePtBr = "Corte (simulação segura)",
        mechanism = MoveMechanism.UTILITY,
        minRange = 0.75,
        maxRange = 3.5,
        sustainRange = 4.5,
        approachMaxRange = 18.0,
        supportedTargets = setOf(TargetKind.GATHER, TargetKind.BLOCK),
        allowedGatherKinds = setOf(ResourceKind.WOOD, ResourceKind.FOLIAGE),
        allowedBlockTags = setOf("minecraft:logs", "minecraft:leaves"),
        chargeTicks = 6,
        emitTicks = 12,
        contactDelayTicks = 3,
        restTicks = 6,
        cooldownTicks = 20,
        causesFireWhenEnabled = false,
        breaksBlocksWhenEnabled = true,
        cobblemonMoveNames = setOf("cut", "slash", "furycutter", "scratch"),
    )

    private val builtIns: Map<String, MoveSpec> =
        (listOf(FLAMETHROWER, SOLAR_BEAM, SURF, WATERFALL, HYPER_BEAM, CUT) + OfficialMoveCatalog.specs).associateBy { it.id }

    fun get(id: String): MoveSpec? = builtIns[id.lowercase()]

    fun all(): Collection<MoveSpec> = builtIns.values

    /**
     * Parses a minimal validated move spec from JSON resource text (keeps domain layer dependency-free).
     */
    fun loadFromJson(text: String): MoveSpec {
        fun str(key: String): String =
            Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1)
                ?: throw IllegalArgumentException("Missing string field '$key'")

        fun num(key: String): Double =
            Regex("\"$key\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)").find(text)?.groupValues?.get(1)?.toDouble()
                ?: throw IllegalArgumentException("Missing number field '$key'")

        fun int(key: String): Int = num(key).toInt()

        fun bool(key: String): Boolean =
            Regex("\"$key\"\\s*:\\s*(true|false)").find(text)?.groupValues?.get(1)?.toBoolean()
                ?: throw IllegalArgumentException("Missing boolean field '$key'")

        fun strList(key: String): Set<String> {
            val block = Regex("\"$key\"\\s*:\\s*\\[(.*?)]", setOf(RegexOption.DOT_MATCHES_ALL))
                .find(text)?.groupValues?.get(1) ?: return emptySet()
            return Regex("\"([^\"]+)\"").findAll(block).map { it.groupValues[1] }.toSet()
        }

        return MoveSpec(
            id = str("id"),
            displayNamePtBr = str("displayNamePtBr"),
            mechanism = MoveMechanism.valueOf(str("mechanism")),
            minRange = num("minRange"),
            maxRange = num("maxRange"),
            sustainRange = num("sustainRange"),
            approachMaxRange = num("approachMaxRange"),
            supportedTargets = strList("supportedTargets").mapTo(mutableSetOf()) { TargetKind.valueOf(it) },
            allowedGatherKinds = strList("allowedGatherKinds").mapTo(mutableSetOf()) { ResourceKind.valueOf(it) },
            allowedBlockTags = strList("allowedBlockTags"),
            chargeTicks = int("chargeTicks"),
            emitTicks = int("emitTicks"),
            contactDelayTicks = int("contactDelayTicks"),
            restTicks = int("restTicks"),
            cooldownTicks = int("cooldownTicks"),
            causesFireWhenEnabled = bool("causesFireWhenEnabled"),
            breaksBlocksWhenEnabled = bool("breaksBlocksWhenEnabled"),
            cobblemonMoveNames = strList("cobblemonMoveNames"),
        )
    }

    fun loadResourceOrDefault(id: String): MoveSpec {
        val stream: InputStream = MoveCatalog::class.java.classLoader
            ?.getResourceAsStream("data/companions/companions/moves/$id.json")
            ?: return builtIns.getValue(id)
        return stream.use {
            val txt = it.readBytes().toString(StandardCharsets.UTF_8)
            loadFromJson(txt)
        }
    }
}
