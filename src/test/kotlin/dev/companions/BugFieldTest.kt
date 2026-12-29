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

class BugFieldTest {
    @Test
    fun bugRecipeParsesWithValidStringShotAssetsAndTranslations() {
        val text = javaClass.getResource("/data/companions/companions/field_work/bug.json")!!.readText()
        val parsed = FieldRecipes.parse("bug", JsonParser.parseString(text).asJsonObject)
        assertEquals("stringshot", parsed.move)
        assertNotNull(MoveCatalog.get(parsed.move), "Move '${parsed.move}' must exist in MoveCatalog")
        assertTrue(parsed.steps.isNotEmpty())

        val web = parsed.steps.single { it.says == "web" }
        assertEquals("convert", web.kind)
        assertEquals("minecraft:string", web.raw["from"].asString)
        assertEquals("minecraft:cobweb", web.raw["to"].asString)
        assertEquals(4, web.raw["per"].asInt)

        val compost = parsed.steps.filter { it.says == "compost" }
        assertTrue(compost.size >= 14)
        for (step in compost) {
            assertEquals("convert", step.kind)
            assertEquals("minecraft:bone_meal", step.raw["to"].asString)
            assertEquals(4, step.raw["per"].asInt)
            assertTrue(step.raw["from"].asString != "minecraft:bone_meal", "Must not self-loop on bone_meal")
        }

        val en = JsonParser.parseString(
            javaClass.getResource("/assets/companions_bug/lang/en_us.json")!!.readText(),
        ).asJsonObject
        val pt = JsonParser.parseString(
            javaClass.getResource("/assets/companions_bug/lang/pt_br.json")!!.readText(),
        ).asJsonObject
        for (step in parsed.steps) {
            val key = "work.companions.done.${step.says}"
            assertTrue(key in en.keySet(), "Missing en_us key $key")
            assertTrue(key in pt.keySet(), "Missing pt_br key $key")
            assertEquals(2, Regex("%s").findAll(en[key].asString).count(), "Expected 2 %s in $key (en_us)")
            assertEquals(2, Regex("%s").findAll(pt[key].asString).count(), "Expected 2 %s in $key (pt_br)")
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
