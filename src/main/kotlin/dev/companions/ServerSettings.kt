package dev.companions

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.math.roundToInt
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory

/**
 * Server-wide limits for reach, cooldowns and allowed field work, read from `config/companions-server.json`.
 * Any missing or invalid value falls back to its default with one clear log line and never stops the server.
 */
object ServerSettings {
    const val FILE_NAME = "companions-server.json"

    const val DEFAULT_TRAINER_AIM_BLOCKS = 16.0
    const val MIN_TRAINER_AIM_BLOCKS = 2.0
    const val MAX_TRAINER_AIM_BLOCKS = 64.0

    const val DEFAULT_PARTNER_CONTROL_BLOCKS = 22.0
    const val MIN_PARTNER_CONTROL_BLOCKS = 4.0
    const val MAX_PARTNER_CONTROL_BLOCKS = 96.0

    const val DEFAULT_MOVE_COOLDOWN_SCALE = 1.0
    const val DEFAULT_WORK_COOLDOWN_SCALE = 1.0
    const val MIN_COOLDOWN_SCALE = 0.0
    const val MAX_COOLDOWN_SCALE = 10.0

    const val DEFAULT_MIN_COOLDOWN_TICKS = 0
    const val MIN_COOLDOWN_TICKS = 0
    const val MAX_COOLDOWN_TICKS = 1200

    /** Work kinds that can be turned off individually in `work.disabledTypes`. */
    @JvmField
    val KNOWN_WORK_TYPES: Set<String> = setOf(
        "bug", "chop", "dark", "dragon", "electric", "fairy", "fighting",
        "fire", "flying", "ghost", "grass", "ground", "ice", "mine",
        "normal", "poison", "rock", "steel", "telekinesis", "water",
    )

    data class Values(
        val trainerAimBlocks: Double = DEFAULT_TRAINER_AIM_BLOCKS,
        val partnerControlBlocks: Double = DEFAULT_PARTNER_CONTROL_BLOCKS,
        val moveCooldownScale: Double = DEFAULT_MOVE_COOLDOWN_SCALE,
        val workCooldownScale: Double = DEFAULT_WORK_COOLDOWN_SCALE,
        val minCooldownTicks: Int = DEFAULT_MIN_COOLDOWN_TICKS,
        val workAllowed: Boolean = true,
        val disabledWorkTypes: Set<String> = emptySet(),
    )

    private val log = LoggerFactory.getLogger("companions/server-settings")
    private val file: Path get() = FabricLoader.getInstance().configDir.resolve(FILE_NAME)

    @Volatile
    @JvmStatic
    var now: Values = Values()
        private set

    fun register() {
        load()
        ServerLifecycleEvents.SERVER_STARTING.register { load() }
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register { _, _, _ -> load() }
        ServerLifecycleEvents.SERVER_STOPPED.register { reset() }
    }

    @JvmStatic
    fun load(): Values = load(file)

    /** Reads [path], creating a documented default file if missing. Never throws. */
    @JvmStatic
    fun load(path: Path, warn: (String) -> Unit = { log.warn(it) }): Values {
        if (!Files.exists(path)) {
            val defaults = Values()
            now = defaults
            runCatching {
                path.parent?.let(Files::createDirectories)
                Files.writeString(path, write(defaults))
            }.onFailure {
                warn("Could not write default server settings at '$path'; using defaults (${it.message ?: it.javaClass.simpleName})")
            }
            return defaults
        }
        val text = runCatching { Files.readString(path) }.getOrElse {
            warn("Could not read server settings at '$path'; using defaults (${it.message ?: it.javaClass.simpleName})")
            now = Values()
            return now
        }
        return read(text, path.toString(), warn).also { now = it }
    }

    @JvmStatic
    fun apply(values: Values) {
        now = values
    }

    @JvmStatic
    fun reset() {
        now = Values()
    }

    @JvmStatic
    fun cooldownTicks(baseTicks: Int, isWork: Boolean): Int {
        val safeBase = baseTicks.coerceAtLeast(0)
        val scale = if (isWork) now.workCooldownScale else now.moveCooldownScale
        val scaled = (safeBase * scale).roundToInt().coerceAtLeast(0)
        return maxOf(now.minCooldownTicks, scaled)
    }

    @JvmStatic
    fun isWorkTypeAllowed(typeName: String): Boolean {
        if (!now.workAllowed) return false
        return typeName.lowercase(Locale.ROOT) !in now.disabledWorkTypes
    }

    /** Parses JSON text into [Values]. Every invalid key logs one warning and falls back to its default. */
    @JvmStatic
    fun read(
        text: String,
        source: String = FILE_NAME,
        warn: (String) -> Unit = { log.warn(it) },
    ): Values {
        val base = Values()
        val root = runCatching { JsonParser.parseString(text) }.getOrElse {
            warn("Invalid JSON in server settings '$source'; using defaults (${it.message ?: it.javaClass.simpleName})")
            return base
        }
        if (!root.isJsonObject) {
            warn("Server settings '$source' must be a JSON object; using defaults")
            return base
        }
        val obj = root.asJsonObject
        val reach = section(obj, "reach", source, warn)
        val cooldowns = section(obj, "cooldowns", source, warn)
        val work = section(obj, "work", source, warn)

        return Values(
            trainerAimBlocks = doubleValue(
                reach, "trainerAimBlocks", "reach.trainerAimBlocks",
                base.trainerAimBlocks, MIN_TRAINER_AIM_BLOCKS, MAX_TRAINER_AIM_BLOCKS, source, warn,
            ),
            partnerControlBlocks = doubleValue(
                reach, "partnerControlBlocks", "reach.partnerControlBlocks",
                base.partnerControlBlocks, MIN_PARTNER_CONTROL_BLOCKS, MAX_PARTNER_CONTROL_BLOCKS, source, warn,
            ),
            moveCooldownScale = doubleValue(
                cooldowns, "moveScale", "cooldowns.moveScale",
                base.moveCooldownScale, MIN_COOLDOWN_SCALE, MAX_COOLDOWN_SCALE, source, warn,
            ),
            workCooldownScale = doubleValue(
                cooldowns, "workScale", "cooldowns.workScale",
                base.workCooldownScale, MIN_COOLDOWN_SCALE, MAX_COOLDOWN_SCALE, source, warn,
            ),
            minCooldownTicks = intValue(
                cooldowns, "minTicks", "cooldowns.minTicks",
                base.minCooldownTicks, MIN_COOLDOWN_TICKS, MAX_COOLDOWN_TICKS, source, warn,
            ),
            workAllowed = boolValue(work, "allowed", "work.allowed", base.workAllowed, source, warn),
            disabledWorkTypes = workTypesValue(work, "disabledTypes", "work.disabledTypes", source, warn),
        )
    }

    @JvmStatic
    fun write(values: Values): String = GsonBuilder().setPrettyPrinting().create().toJson(
        linkedMapOf(
            "_doc" to "Cobblemon Companions server settings (see docs/server-settings.md). " +
                "reach: trainerAimBlocks (2..64), partnerControlBlocks (4..96). " +
                "cooldowns: moveScale & workScale (0..10), minTicks (0..1200). " +
                "work: allowed (true/false), disabledTypes (list of work types to block). " +
                "Invalid values fall back to defaults with one log warning.",
            "reach" to linkedMapOf(
                "trainerAimBlocks" to values.trainerAimBlocks,
                "partnerControlBlocks" to values.partnerControlBlocks,
            ),
            "cooldowns" to linkedMapOf(
                "moveScale" to values.moveCooldownScale,
                "workScale" to values.workCooldownScale,
                "minTicks" to values.minCooldownTicks,
            ),
            "work" to linkedMapOf(
                "allowed" to values.workAllowed,
                "disabledTypes" to values.disabledWorkTypes.sorted(),
            ),
        ),
    ) + "\n"

    private fun section(root: JsonObject, key: String, source: String, warn: (String) -> Unit): JsonObject? {
        val raw = root.get(key) ?: return null
        if (raw.isJsonObject) return raw.asJsonObject
        warn("Invalid server setting '$key' in '$source' (expected JSON object, got ${describe(raw)}); using defaults for '$key'")
        return null
    }

    private fun doubleValue(
        obj: JsonObject?,
        key: String,
        fullKey: String,
        default: Double,
        min: Double,
        max: Double,
        source: String,
        warn: (String) -> Unit,
    ): Double {
        val raw = obj?.get(key) ?: return default
        val parsed = if (raw.isJsonPrimitive && raw.asJsonPrimitive.isNumber) runCatching { raw.asDouble }.getOrNull() else null
        if (parsed == null || !parsed.isFinite() || parsed < min || parsed > max) {
            warn("Invalid server setting '$fullKey' in '$source' = ${describe(raw)} (expected number in $min..$max); using default $default")
            return default
        }
        return parsed
    }

    private fun intValue(
        obj: JsonObject?,
        key: String,
        fullKey: String,
        default: Int,
        min: Int,
        max: Int,
        source: String,
        warn: (String) -> Unit,
    ): Int {
        val raw = obj?.get(key) ?: return default
        val parsed = if (raw.isJsonPrimitive && raw.asJsonPrimitive.isNumber) runCatching { raw.asDouble }.getOrNull() else null
        val whole = parsed != null && parsed.isFinite() && parsed % 1.0 == 0.0 && parsed >= min && parsed <= max
        if (!whole) {
            warn("Invalid server setting '$fullKey' in '$source' = ${describe(raw)} (expected integer in $min..$max); using default $default")
            return default
        }
        return parsed!!.toInt()
    }

    private fun boolValue(
        obj: JsonObject?,
        key: String,
        fullKey: String,
        default: Boolean,
        source: String,
        warn: (String) -> Unit,
    ): Boolean {
        val raw = obj?.get(key) ?: return default
        if (!raw.isJsonPrimitive || !raw.asJsonPrimitive.isBoolean) {
            warn("Invalid server setting '$fullKey' in '$source' = ${describe(raw)} (expected boolean); using default $default")
            return default
        }
        return raw.asBoolean
    }

    private fun workTypesValue(
        obj: JsonObject?,
        key: String,
        fullKey: String,
        source: String,
        warn: (String) -> Unit,
    ): Set<String> {
        val raw = obj?.get(key) ?: return emptySet()
        if (!raw.isJsonArray) {
            warn("Invalid server setting '$fullKey' in '$source' = ${describe(raw)} (expected array of work type names); using default []")
            return emptySet()
        }
        val out = linkedSetOf<String>()
        for (entry in raw.asJsonArray) {
            if (!entry.isJsonPrimitive || !entry.asJsonPrimitive.isString) {
                warn("Invalid entry in server setting '$fullKey' in '$source' = ${describe(entry)} (expected work type name); skipping")
                continue
            }
            val name = entry.asString.trim().lowercase(Locale.ROOT)
            if (name !in KNOWN_WORK_TYPES) {
                warn("Unknown work type '$name' in server setting '$fullKey' in '$source'; skipping")
                continue
            }
            out += name
        }
        return out
    }

    private fun describe(element: JsonElement): String =
        if (element.isJsonPrimitive) element.toString() else element.javaClass.simpleName
}
