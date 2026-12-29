package dev.companions.work

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.companions.LOG
import net.fabricmc.fabric.api.resource.ResourceManagerHelper
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.tags.TagKey
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState

/** One step of a type's list. [raw] keeps the settings that only one kind of step reads. */
class FieldStep(val kind: String, val raw: JsonObject) {
    /** Text key of the result, so "replace" can say "melted" or "hardened". */
    val says: String = raw.get("says")?.asString ?: kind
    val cooldown: Int = raw.get("cooldown")?.asInt ?: 0
    val spread: Boolean = raw.get("spread")?.asBoolean ?: false
}

class FieldType(val name: String, val move: String, val boosts: Set<String>, val particle: String, val sound: String, val steps: List<FieldStep>)

/**
 * What each type does in the world, read from `data/<pack>/companions/field_work/<type>.json`. A data pack changes a
 * type by shipping the same file: leave a step out to turn it off, or leave "steps" empty to turn off the whole type.
 */
object FieldRecipes : SimpleSynchronousResourceReloadListener {
    private const val FOLDER = "companions/field_work"

    @Volatile
    var types: Map<String, FieldType> = emptyMap()
        private set

    fun register() = ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(this)

    override fun getFabricId(): ResourceLocation = ResourceLocation.fromNamespaceAndPath("companions", "field_work")

    override fun onResourceManagerReload(manager: ResourceManager) {
        types = buildMap {
            for ((id, file) in manager.listResources(FOLDER) { it.path.endsWith(".json") }) {
                val name = id.path.removePrefix("$FOLDER/").removeSuffix(".json")
                try {
                    put(name, file.openAsReader().use { parse(name, JsonParser.parseReader(it).asJsonObject) }.also(::validate))
                } catch (broken: Exception) {
                    LOG.error("Field work of type {} is off: cannot read {}", name, id, broken)
                }
            }
        }
    }

    fun parse(name: String, json: JsonObject): FieldType {
        val steps = json.getAsJsonArray("steps").map { FieldStep(it.asJsonObject.get("do").asString, it.asJsonObject) }
        for (step in steps) require(step.kind in FieldWork.kinds) { "Unknown step '${step.kind}'" }
        return FieldType(
            name = name,
            move = json.get("move").asString,
            boosts = json.getAsJsonArray("boosts")?.mapTo(mutableSetOf()) { it.asString } ?: emptySet(),
            particle = json.get("particle").asString,
            sound = json.get("sound").asString,
            steps = steps,
        )
    }

    /** Names that the game does not know. Only a running game can tell, so [parse] leaves this out. */
    private fun validate(type: FieldType) {
        requireRegistryKey(type.particle, "particle") { BuiltInRegistries.PARTICLE_TYPE.containsKey(it) }
        requireRegistryKey(type.sound, "sound") { BuiltInRegistries.SOUND_EVENT.containsKey(it) }
        type.steps.forEach(::validateStep)
    }

    private fun validateStep(step: FieldStep) {
        val raw = step.raw
        when (step.kind) {
            "replace" -> {
                val blocks = raw.getAsJsonObject("blocks") ?: error("Step 'replace' missing 'blocks' object")
                for ((from, to) in blocks.entrySet()) {
                    requireSelector(from, "replace.blocks key")
                    requireRegistryKey(to.asString, "replace.blocks target") { BuiltInRegistries.BLOCK.containsKey(it) }
                }
            }
            "convert" -> {
                requireSelector(raw.get("from")?.asString ?: error("Step 'convert' missing 'from'"), "convert.from")
                val to = raw.get("to") ?: error("Step 'convert' missing 'to'")
                if (to.isJsonPrimitive) {
                    requireRegistryKey(to.asString, "convert.to") { BuiltInRegistries.ITEM.containsKey(it) }
                } else if (to.isJsonObject) {
                    to.asJsonObject.get("id")?.asString?.let { id ->
                        requireRegistryKey(id, "convert.to.id") { BuiltInRegistries.ITEM.containsKey(it) }
                    }
                }
            }
            "grow", "tunnel", "pick", "sweep" -> {
                val blocks = raw.getAsJsonArray("blocks") ?: error("Step '${step.kind}' missing 'blocks' array")
                blocks.forEach { requireSelector(it.asString, "${step.kind}.blocks") }
            }
            "mine" -> {
                val ores = raw.getAsJsonArray("ores") ?: error("Step 'mine' missing 'ores' array")
                val blocks = raw.getAsJsonArray("blocks") ?: error("Step 'mine' missing 'blocks' array")
                ores.forEach { requireSelector(it.asString, "mine.ores") }
                blocks.forEach { requireSelector(it.asString, "mine.blocks") }
            }
            "fell" -> {
                requireSelector(raw.get("blocks")?.asString ?: error("Step 'fell' missing 'blocks'"), "fell.blocks")
                requireSelector(raw.get("leaves")?.asString ?: error("Step 'fell' missing 'leaves'"), "fell.leaves")
            }
        }
    }

    private fun requireSelector(value: String, field: String) {
        val id = if (value.startsWith("#")) value.drop(1) else value
        require(ResourceLocation.tryParse(id) != null) { "Invalid resource selector '$value' in $field" }
    }

    private fun requireRegistryKey(value: String, field: String, exists: (ResourceLocation) -> Boolean) {
        val id = ResourceLocation.tryParse(value) ?: error("Invalid resource id '$value' in $field")
        require(exists(id)) { "Unknown $field id '$value'" }
    }
}

/** `minecraft:ice` or `#minecraft:ice`. */
internal fun BlockState.matches(what: String): Boolean =
    if (what.startsWith("#")) `is`(TagKey.create(Registries.BLOCK, ResourceLocation.parse(what.drop(1))))
    else BuiltInRegistries.BLOCK.getKey(block).toString() == what

internal fun ItemStack.matches(what: String): Boolean =
    if (what.startsWith("#")) `is`(TagKey.create(Registries.ITEM, ResourceLocation.parse(what.drop(1))))
    else BuiltInRegistries.ITEM.getKey(item).toString() == what
