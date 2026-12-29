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

class FightingFieldTest {
    @Test
    fun fightingRecipeParsesWithValidMoveBoostsAndTranslations() {
        val text = javaClass.getResource("/data/companions/companions/field_work/fighting.json")!!.readText()
        val parsed = FieldRecipes.parse("fighting", JsonParser.parseString(text).asJsonObject)
        assertEquals("closecombat", parsed.move)
        assertNotNull(MoveCatalog.get(parsed.move), "Move '${parsed.move}' must exist in MoveCatalog")
        assertTrue(parsed.steps.isNotEmpty())

        // Item conversions must run before block cracking so drops on stone floors are crafted instead of breaking the floor.
        val firstReplace = parsed.steps.indexOfFirst { it.kind == "replace" }
        val lastConvert = parsed.steps.indexOfLast { it.kind == "convert" }
        assertTrue(lastConvert in 0 until firstReplace, "Expected all convert steps before replace steps")

        // Verify plank split ratios match vanilla (4 per log/stem, 2 per bamboo block) and never self-loop.
        val plankSteps = parsed.steps.filter { it.says == "planks" }
        assertEquals(11, plankSteps.size)
        for (step in plankSteps) {
            val from = step.raw.get("from").asString
            val to = step.raw.getAsJsonObject("to")
            val expectedCount = if (from == "#minecraft:bamboo_blocks") 2 else 4
            assertTrue(from.startsWith("#minecraft:"), "Expected vanilla log/stem tag for $from")
            assertEquals(expectedCount, to.get("count").asInt, "Unexpected plank count for $from")
            assertTrue(to.get("id").asString.endsWith("_planks"), "Expected planks output for $from")
        }

        // Verify stonecutter and crack steps have no trivial self-loops or 2-step cycles.
        val cutMap = parsed.steps.filter { it.says == "cut_stone" }.associate {
            it.raw.get("from").asString to it.raw.get("to").asString
        }
        assertEquals(11, cutMap.size)
        for ((from, to) in cutMap) {
            assertTrue(from != to, "Self-loop in cut_stone: $from")
            assertTrue(cutMap[to] != from, "2-step cycle in cut_stone: $from <-> $to")
        }
        val crackMap = parsed.steps.filter { it.says == "crack" }.flatMap {
            it.raw.getAsJsonObject("blocks").entrySet().map { (k, v) -> k to v.asString }
        }.toMap()
        assertEquals(7, crackMap.size)
        for ((from, to) in crackMap) {
            assertTrue(from != to, "Self-loop in crack: $from")
            assertTrue(crackMap[to] != from, "2-step cycle in crack: $from <-> $to")
        }

        // Verify isolated en_us / pt_br translations cover every step.
        val en = JsonParser.parseString(
            javaClass.getResource("/assets/companions_fighting/lang/en_us.json")!!.readText(),
        ).asJsonObject
        val pt = JsonParser.parseString(
            javaClass.getResource("/assets/companions_fighting/lang/pt_br.json")!!.readText(),
        ).asJsonObject
        for (step in parsed.steps) {
            val key = "work.companions.done.${step.says}"
            assertTrue(key in en.keySet(), "Missing en_us key $key")
            assertTrue(key in pt.keySet(), "Missing pt_br key $key")
        }

        // Verify Cobblemon boosts, action effect and particle expressions in the pinned jar.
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
