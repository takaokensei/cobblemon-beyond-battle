package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import dev.companions.work.MiningPower
import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MineFieldTest {
    @Test
    fun specialistAndLevelControlMiningTierAndBudget() {
        val lowNormal = MiningPower.of(listOf("normal"), level = 10, strength = 25, radius = 0)
        assertEquals(0, lowNormal.tier)
        assertEquals(4, lowNormal.maxBlocks)

        val midNormal = MiningPower.of(listOf("water"), level = 22, strength = 55, radius = 1)
        assertEquals(1, midNormal.tier)
        assertEquals(6, midNormal.maxBlocks)

        val highNormal = MiningPower.of(listOf("fire"), level = 80, strength = 220, radius = 2)
        assertEquals(1, highNormal.tier, "Non-specialists never unlock iron/diamond tiers")

        for (type in listOf("rock", "steel", "ground", "fighting")) {
            val lowSpec = MiningPower.of(listOf(type), level = 10, strength = 30, radius = 0)
            assertEquals(1, lowSpec.tier, type)
            assertEquals(8, lowSpec.maxBlocks, type)

            val midSpec = MiningPower.of(listOf(type), level = 30, strength = 70, radius = 1)
            assertEquals(2, midSpec.tier, type)
            assertEquals(14, midSpec.maxBlocks, type)

            val highSpec = MiningPower.of(listOf(type), level = 60, strength = 160, radius = 2)
            assertEquals(3, highSpec.tier, type)
            assertEquals(20, highSpec.maxBlocks, type)
        }

        assertEquals(0, MiningPower.requiredTier(needsStone = false, needsIron = false, needsDiamond = false))
        assertEquals(1, MiningPower.requiredTier(needsStone = true, needsIron = false, needsDiamond = false))
        assertEquals(2, MiningPower.requiredTier(needsStone = false, needsIron = true, needsDiamond = false))
        assertEquals(3, MiningPower.requiredTier(needsStone = false, needsIron = false, needsDiamond = true))
    }

    @Test
    fun mineRecipeParsesWithCleanMoveAssetsAndTranslations() {
        val text = javaClass.getResource("/data/companions/companions/field_work/mine.json")!!.readText()
        val parsed = FieldRecipes.parse("mine", JsonParser.parseString(text).asJsonObject)
        assertEquals("rockthrow", parsed.move)
        assertNotNull(MoveCatalog.get(parsed.move))
        assertEquals(1, parsed.steps.size)
        assertEquals("mine", parsed.steps.single().kind)

        val en = JsonParser.parseString(
            javaClass.getResource("/assets/companions_mine/lang/en_us.json")!!.readText(),
        ).asJsonObject
        val pt = JsonParser.parseString(
            javaClass.getResource("/assets/companions_mine/lang/pt_br.json")!!.readText(),
        ).asJsonObject
        for (key in listOf("work.companions.done.mine", "work.companions.too_hard")) {
            assertTrue(key in en.keySet(), "Missing en_us key $key")
            assertTrue(key in pt.keySet(), "Missing pt_br key $key")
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
            assertTrue(aePath in entries, "Missing action effect for '${parsed.move}'")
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
