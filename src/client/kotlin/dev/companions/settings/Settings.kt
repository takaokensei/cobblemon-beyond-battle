package dev.companions.settings

import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.Path
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory

/** What one player chooses for their own screen and voice. Nothing here changes the world or other players. */
object Settings {
    /** `AUTO` looks at the game, the computer and the voices already installed. */
    enum class Voice { AUTO, EN, PT }

    data class Values(
        val voice: Voice = Voice.AUTO,
        /** Percent, on top of Minecraft's own Distortion Effects. */
        val shake: Int = 100,
        val effects: Boolean = true,
        val glow: Boolean = true,
        /** Scenes that change the sky and move the camera for a few seconds. */
        val scenes: Boolean = true,
    )

    private val log = LoggerFactory.getLogger("companions/settings")
    private val file: Path get() = FabricLoader.getInstance().configDir.resolve("companions.json")

    @JvmStatic
    var now: Values = Values()
        private set

    @JvmStatic
    fun load() {
        if (!Files.exists(file)) return
        now = runCatching { read(Files.readString(file)) }
            .onFailure { log.warn("Could not read {}, using the defaults: {}", file, it.toString()) }
            .getOrDefault(Values())
    }

    fun change(next: Values) {
        now = next
        runCatching {
            Files.createDirectories(file.parent)
            Files.writeString(file, write(next))
        }.onFailure { log.warn("Could not save {}: {}", file, it.toString()) }
    }

    /** A value that is missing or makes no sense falls back to its default, and the others stay. */
    fun read(text: String): Values {
        val json = JsonParser.parseString(text).asJsonObject
        val base = Values()
        fun <T> value(name: String, old: T, take: (com.google.gson.JsonElement) -> T): T =
            json.get(name)?.let { runCatching { take(it) }.getOrNull() } ?: old
        fun flag(name: String, old: Boolean) =
            value(name, old) { it.asJsonPrimitive.takeIf { v -> v.isBoolean }?.asBoolean ?: old }
        return Values(
            voice = value("voice", base.voice) { Voice.valueOf(it.asString.uppercase(java.util.Locale.ROOT)) },
            shake = value("shake", base.shake) { it.asInt.coerceIn(0, 100) },
            effects = flag("effects", base.effects),
            glow = flag("glow", base.glow),
            scenes = flag("scenes", base.scenes),
        )
    }

    fun write(values: Values): String = GsonBuilder().setPrettyPrinting().create().toJson(
        linkedMapOf(
            "voice" to values.voice.name.lowercase(java.util.Locale.ROOT), "shake" to values.shake,
            "effects" to values.effects, "glow" to values.glow,
            "scenes" to values.scenes,
        ),
    ) + "\n"
}
