package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import kotlin.test.*

class FairyFieldTest {
    private fun json(path: String) =
        JsonParser.parseString(assertNotNull(javaClass.getResource(path), path).readText()).asJsonObject

    private val fairy = FieldRecipes.parse("fairy", json("/data/companions/companions/field_work/fairy.json"))

    @Test
    fun droppedIngredientsWinOverTheGardenUnderneath() {
        assertEquals("fairywind", fairy.move)
        assertTrue(assertNotNull(MoveCatalog.get(fairy.move)).officialEffect)
        val garden = fairy.steps.single { it.kind == "replace" }
        assertTrue(garden.spread)
        assertEquals("minecraft:pink_tulip", garden.raw.getAsJsonObject("blocks")["minecraft:short_grass"].asString)
        val drops = fairy.steps.takeWhile { it.kind == "convert" }.associateBy { it.raw["from"].asString }
        val apple = drops.getValue("minecraft:golden_apple")
        assertEquals(8, apple.raw["per"].asInt)
        assertEquals(8, apple.raw["limit"].asInt)
        assertEquals("minecraft:enchanted_golden_apple", apple.raw["to"].asString)
        assertTrue(apple.cooldown >= 600)
        for (item in listOf("glass_bottle", "book", "iron_pickaxe")) {
            val step = drops.getValue("minecraft:$item")
            assertEquals(1, step.raw["limit"].asInt)
            assertTrue(step.raw.getAsJsonObject("to").has("components"))
        }
    }

    @Test
    fun everyResultHasBothTranslations() {
        for (locale in listOf("en_us", "pt_br")) {
            val lang = json("/assets/companions_fairy/lang/$locale.json")
            for (step in fairy.steps) assertTrue(lang.has("work.companions.done.${step.says}"), step.says)
        }
    }
}
