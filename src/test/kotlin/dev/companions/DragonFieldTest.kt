package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldPower
import dev.companions.work.FieldRecipes
import kotlin.test.*

class DragonFieldTest {
    private fun json(path: String) =
        JsonParser.parseString(requireNotNull(javaClass.getResource(path)).readText()).asJsonObject

    private val dragon = FieldRecipes.parse("dragon", json("/data/companions/companions/field_work/dragon.json"))

    @Test
    fun dropsTakePriorityAndPlacedObsidianStaysIntact() {
        assertEquals("dragonbreath", dragon.move)
        assertTrue(assertNotNull(MoveCatalog.get(dragon.move)).officialEffect)
        val terrain = dragon.steps.last()
        assertEquals("replace", terrain.kind)
        assertTrue(terrain.spread)
        val blocks = terrain.raw.getAsJsonObject("blocks")
        assertEquals(setOf("minecraft:cobblestone"), blocks.keySet())
        assertEquals("minecraft:end_stone", blocks["minecraft:cobblestone"].asString)
        val drops = dragon.steps.dropLast(1)
        assertTrue(drops.all { it.kind == "convert" })
        val results = drops.associate { it.raw["from"].asString to it.raw["to"].asString }
        assertEquals(drops.size, results.size)
        assertEquals("minecraft:crying_obsidian", results["minecraft:obsidian"])
        assertEquals("minecraft:dragon_breath", results["minecraft:glass_bottle"])
    }

    @Test
    fun everyRecipeFitsTheSmallestPartnerAndCapsRareOutputs() {
        val smallest = FieldPower.of(1, 1, 1, false)
        val costs = mapOf("ender_pearl" to 8, "shulker_shell" to 2, "chorus_flower" to 4)
        for ((key, cost) in costs) {
            val step = dragon.steps.single { it.raw.get("to")?.asString == "minecraft:$key" }
            assertEquals(cost, step.raw["per"].asInt)
            assertEquals(cost, step.raw["limit"].asInt)
            assertTrue(step.cooldown >= 400)
        }
        for (step in dragon.steps.filter { it.kind == "convert" }) {
            val per = step.raw.get("per")?.asInt ?: 1
            val limit = step.raw["limit"].asInt
            assertTrue(per in 1..minOf(smallest.items, limit))
            assertEquals(0, limit % per)
        }
    }

    @Test
    fun everyResultNamesThePartnerInBothLanguages() {
        for (locale in listOf("en_us", "pt_br")) {
            val messages = json("/assets/companions_dragon/lang/$locale.json")
            for (step in dragon.steps) {
                val key = "work.companions.done.${step.says}"
                assertTrue(messages.get(key)?.asString?.startsWith("%s ") == true, "$locale $key")
            }
        }
    }
}
