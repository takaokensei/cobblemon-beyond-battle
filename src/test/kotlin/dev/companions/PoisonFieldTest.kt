package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PoisonFieldTest {
    @Test
    fun brewingUsesPlainInputsAndCannotProcessItsOwnOutputs() {
        val json = javaClass.getResource("/data/companions/companions/field_work/poison.json")!!.readText()
        val steps = FieldRecipes.parse("poison", JsonParser.parseString(json).asJsonObject).steps
        val conversions = steps.filter { it.kind == "convert" }
        fun checkRecipe(input: String, output: String, limit: Int) {
            val step = conversions.single { it.raw["from"].asString == input }
            val result = step.raw.getAsJsonObject("to")
            assertEquals(output, result["id"].asString)
            val contents = result.getAsJsonObject("components").getAsJsonObject("minecraft:potion_contents")
            assertEquals("minecraft:poison", contents["potion"].asString)
            assertEquals(1, result.get("count")?.asInt ?: 1)
            assertEquals(1, step.raw.get("per")?.asInt ?: 1)
            assertEquals(limit, step.raw["limit"].asInt)
            assertTrue(conversions.none { it.raw["from"].asString == output })
        }
        checkRecipe("minecraft:glass_bottle", "minecraft:splash_potion", 1)
        checkRecipe("minecraft:arrow", "minecraft:tipped_arrow", 8)
    }

    @Test
    fun poisonRecipeParsesWithValidMoveAndIsolatedTranslations() {
        val text = javaClass.getResource("/data/companions/companions/field_work/poison.json")!!.readText()
        val parsed = FieldRecipes.parse("poison", JsonParser.parseString(text).asJsonObject)
        assertEquals("sludgebomb", parsed.move)
        assertNotNull(MoveCatalog.get(parsed.move), "Move '${parsed.move}' must exist in MoveCatalog")
        assertTrue(parsed.steps.isNotEmpty())
        assertTrue(parsed.steps.none { it.raw.get("from")?.asString == "#minecraft:meat" }, "Must not loop on rotten_flesh")

        val en = JsonParser.parseString(
            javaClass.getResource("/assets/companions_poison/lang/en_us.json")!!.readText(),
        ).asJsonObject
        val pt = JsonParser.parseString(
            javaClass.getResource("/assets/companions_poison/lang/pt_br.json")!!.readText(),
        ).asJsonObject
        val baseEn = JsonParser.parseString(
            javaClass.getResource("/assets/companions/lang/en_us.json")!!.readText(),
        ).asJsonObject
        for (step in parsed.steps) {
            val key = "work.companions.done.${step.says}"
            assertTrue(key in en.keySet() || key in baseEn.keySet(), "Missing en_us key $key")
            if (key in en.keySet()) assertTrue(key in pt.keySet(), "Missing pt_br key $key")
        }

        val jarPath = Path("local/cobblemon.jar")
        assertTrue(jarPath.toFile().exists(), "Expected pinned local/cobblemon.jar")
        ZipFile(jarPath.toFile()).use { zip ->
            val entries = zip.entries().asSequence().map { it.name }.toSet()
            for (boost in parsed.boosts) {
                val item = boost.removePrefix("cobblemon:")
                assertTrue("assets/cobblemon/models/item/$item.json" in entries, "Missing Cobblemon boost item '$boost'")
            }
            val aePath = "data/cobblemon/action_effects/moves/${parsed.move}.json"
            assertTrue(aePath in entries, "Missing Cobblemon action effect for '${parsed.move}'")
            val aeText = zip.getInputStream(zip.getEntry(aePath)).use {
                it.readBytes().toString(StandardCharsets.UTF_8)
            }
            val particleByName = entries
                .filter { it.endsWith(".particle.json") }
                .associateBy { it.substringAfterLast('/').removeSuffix(".particle.json") }
            for (match in Regex("cobblemon:([a-z0-9_]+)").findAll(aeText)) {
                val eff = match.groupValues[1]
                val pPath = particleByName[eff]
                assertNotNull(pPath, "Missing particle '$eff' for '${parsed.move}'")
                val pText = zip.getInputStream(zip.getEntry(pPath)).use {
                    it.readBytes().toString(StandardCharsets.UTF_8)
                }
                assertTrue("math.random()" !in pText, "Crashing 0-arg math.random() in particle '$eff'")
            }
        }
    }
}
