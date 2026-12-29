package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DarkFieldTest {
    private fun json(path: String) = JsonParser.parseString(checkNotNull(javaClass.getResource(path)).readText()).asJsonObject

    @Test fun darkWorkUsesPlainBlocksAndTranslatedResults() {
        val type = FieldRecipes.parse("dark", json("/data/companions/companions/field_work/dark.json"))
        assertTrue(MoveCatalog.get(type.move)?.officialEffect == true)
        val languages = listOf("en_us", "pt_br").map { json("/assets/companions_dark/lang/$it.json") }
        val blocks = mutableMapOf<String, String>()
        for (step in type.steps) {
            assertEquals("replace", step.kind)
            for (lang in languages) assertTrue(lang.has("work.companions.done.${step.says}"))
            for ((input, output) in step.raw.getAsJsonObject("blocks").entrySet()) {
                assertEquals(null, blocks.put(input, output.asString))
            }
        }
        // No campfires with food, containers, broad tags or ore-bearing stone.
        assertEquals(mapOf(
            "minecraft:torch" to "minecraft:soul_torch",
            "minecraft:wall_torch" to "minecraft:soul_wall_torch",
            "minecraft:lantern" to "minecraft:soul_lantern",
            "minecraft:glass" to "minecraft:tinted_glass",
            "minecraft:sand" to "minecraft:soul_sand",
            "minecraft:dirt" to "minecraft:soul_soil",
            "minecraft:stone" to "minecraft:blackstone"
        ), blocks)
    }
}
