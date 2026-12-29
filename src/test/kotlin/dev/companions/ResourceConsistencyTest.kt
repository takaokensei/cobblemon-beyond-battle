package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResourceConsistencyTest {
    private val resourcesRoot: Path = Path.of("src/main/resources")

    @Test
    fun allResourceJsonFilesAreValid() {
        val jsonFiles = Files.walk(resourcesRoot).use { stream ->
            stream.filter { Files.isRegularFile(it) && it.name.endsWith(".json") }.sorted().toList()
        }
        assertTrue(jsonFiles.isNotEmpty(), "Expected resource JSON files under $resourcesRoot")
        val errors = mutableListOf<String>()
        for (file in jsonFiles) {
            try {
                JsonParser.parseString(file.readText(Charsets.UTF_8))
            } catch (e: Exception) {
                errors += "${resourcesRoot.relativize(file)}: ${e.message}"
            }
        }
        assertTrue(errors.isEmpty(), "Invalid JSON resources:\n${errors.joinToString("\n")}")
    }

    @Test
    fun allLangNamespacesHaveExactEnUsAndPtBrParity() {
        val assetsDir = resourcesRoot.resolve("assets")
        val langDirs = Files.list(assetsDir).use { stream ->
            stream.map { it.resolve("lang") }.filter { Files.isDirectory(it) }.sorted().toList()
        }
        assertTrue(langDirs.isNotEmpty(), "Expected lang directories under $assetsDir")
        for (dir in langDirs) {
            val enPath = dir.resolve("en_us.json")
            val ptPath = dir.resolve("pt_br.json")
            assertTrue(Files.isRegularFile(enPath), "Missing $enPath")
            assertTrue(Files.isRegularFile(ptPath), "Missing $ptPath")
            val en = JsonParser.parseString(enPath.readText(Charsets.UTF_8)).asJsonObject
            val pt = JsonParser.parseString(ptPath.readText(Charsets.UTF_8)).asJsonObject
            val missingInPt = en.keySet() - pt.keySet()
            val missingInEn = pt.keySet() - en.keySet()
            assertTrue(missingInPt.isEmpty(), "${dir.parent.name}: keys missing in pt_br.json: $missingInPt")
            assertTrue(missingInEn.isEmpty(), "${dir.parent.name}: keys missing in en_us.json: $missingInEn")
            for ((k, v) in en.entrySet()) {
                assertTrue(v.asString.isNotBlank(), "${dir.parent.name}: blank en_us.json value for '$k'")
            }
            for ((k, v) in pt.entrySet()) {
                assertTrue(v.asString.isNotBlank(), "${dir.parent.name}: blank pt_br.json value for '$k'")
            }
        }
    }

    @Test
    fun soundSubtitlesExistInBothLanguages() {
        val sounds = JsonParser.parseString(
            resourcesRoot.resolve("assets/companions/sounds.json").readText(Charsets.UTF_8),
        ).asJsonObject
        val en = JsonParser.parseString(
            resourcesRoot.resolve("assets/companions/lang/en_us.json").readText(Charsets.UTF_8),
        ).asJsonObject
        val pt = JsonParser.parseString(
            resourcesRoot.resolve("assets/companions/lang/pt_br.json").readText(Charsets.UTF_8),
        ).asJsonObject
        for ((event, def) in sounds.entrySet()) {
            val subtitle = def.asJsonObject.get("subtitle")?.asString ?: continue
            assertTrue(subtitle in en.keySet(), "Sound '$event' subtitle '$subtitle' missing in en_us.json")
            assertTrue(subtitle in pt.keySet(), "Sound '$event' subtitle '$subtitle' missing in pt_br.json")
        }
    }

    @Test
    fun builtInMoveCatalogMatchesJsonSpecs() {
        val builtIns = listOf(MoveCatalog.FLAMETHROWER, MoveCatalog.CUT)
        for (expected in builtIns) {
            val jsonPath = resourcesRoot.resolve("data/companions/companions/moves/${expected.id}.json")
            assertTrue(Files.isRegularFile(jsonPath), "Missing move JSON spec: $jsonPath")
            val parsed = MoveCatalog.loadFromJson(jsonPath.readText(Charsets.UTF_8))
            assertEquals(expected, parsed, "MoveCatalog.${expected.id.uppercase()} drifted from $jsonPath")
        }
    }

    @Test
    fun fieldWorkPacksHaveValidStructureAndResourceIds() {
        val dir = resourcesRoot.resolve("data/companions/companions/field_work")
        val packs = Files.list(dir).use { stream ->
            stream.filter { Files.isRegularFile(it) && it.name.endsWith(".json") }.sorted().toList()
        }
        assertTrue(packs.isNotEmpty(), "Expected field_work JSON packs under $dir")
        val idPattern = Regex("^[a-z0-9_.-]+:[a-z0-9/._-]+$")
        fun checkSelector(value: String, where: String) {
            val clean = if (value.startsWith("#")) value.drop(1) else value
            assertTrue(idPattern.matches(clean), "$where: invalid resource selector '$value'")
        }
        fun checkId(value: String, where: String) {
            assertTrue(idPattern.matches(value), "$where: invalid resource id '$value'")
        }
        for (pack in packs) {
            val root = JsonParser.parseString(pack.readText(Charsets.UTF_8)).asJsonObject
            val label = pack.name
            checkId(root.get("particle").asString, "$label.particle")
            checkId(root.get("sound").asString, "$label.sound")
            assertTrue(root.get("move").asString.isNotBlank(), "$label.move must be non-blank")
            val steps = root.getAsJsonArray("steps")
            assertTrue(steps.size() > 0, "$label.steps must not be empty")
            for ((idx, el) in steps.withIndex()) {
                val step = el.asJsonObject
                val kind = step.get("do").asString
                val where = "$label.steps[$idx]($kind)"
                assertTrue(kind in dev.companions.work.FieldWork.kinds, "$where: unknown step kind '$kind'")
                when (kind) {
                    "replace" -> {
                        val blocks = step.getAsJsonObject("blocks")
                        for ((from, to) in blocks.entrySet()) {
                            checkSelector(from, "$where.blocks")
                            checkId(to.asString, "$where.blocks[$from]")
                        }
                    }
                    "convert" -> {
                        checkSelector(step.get("from").asString, "$where.from")
                        val to = step.get("to")
                        if (to.isJsonPrimitive) checkId(to.asString, "$where.to")
                        else if (to.isJsonObject) checkId(to.asJsonObject.get("id").asString, "$where.to.id")
                    }
                    "grow", "tunnel", "pick", "sweep" -> step.getAsJsonArray("blocks").forEach { checkSelector(it.asString, "$where.blocks") }
                    "mine" -> {
                        step.getAsJsonArray("ores").forEach { checkSelector(it.asString, "$where.ores") }
                        step.getAsJsonArray("blocks").forEach { checkSelector(it.asString, "$where.blocks") }
                    }
                    "fell" -> {
                        checkSelector(step.get("blocks").asString, "$where.blocks")
                        checkSelector(step.get("leaves").asString, "$where.leaves")
                    }
                }
            }
        }
    }
}
