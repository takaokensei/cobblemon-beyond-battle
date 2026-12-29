package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NormalFieldTest {
    private fun json(path: String) =
        JsonParser.parseString(checkNotNull(javaClass.getResource(path)).readText()).asJsonObject

    @Test
    fun eachSpecialtyPrecedesItsPlainMealAndHasAName() {
        val menu = FieldRecipes.parse("normal", json("/data/companions/companions/field_work/normal.json"))
        assertEquals("present", menu.move)
        assertTrue(MoveCatalog.get(menu.move)?.officialEffect == true)
        ZipFile("local/cobblemon.jar").use { jar ->
            assertNotNull(jar.getEntry("data/cobblemon/action_effects/moves/present.json"))
            for (boost in menu.boosts) {
                assertNotNull(jar.getEntry("assets/cobblemon/models/item/${boost.substringAfter(':')}.json"))
            }
        }
        val languages = listOf("en_us", "pt_br").map { json("/assets/companions_normal/lang/$it.json") }
        val meals = menu.steps.groupBy { it.raw["from"].asString }
        assertEquals(10, meals.size)
        assertEquals(3, meals.values.count { it.size == 2 })
        for (choices in meals.values) {
            val basic = choices.last().raw
            assertTrue(!basic.has("min_tier"))
            for (step in choices) {
                assertEquals("convert", step.kind)
                assertTrue(languages.all { it.has("work.companions.done.${step.says}") })
                if (step.raw == basic) continue
                val result = step.raw.getAsJsonObject("to")
                assertEquals(basic["to"].asString, result["id"].asString)
                val components = result.getAsJsonObject("components")
                val name = JsonParser.parseString(components["minecraft:item_name"].asString).asJsonObject
                val key = name["translate"].asString
                assertTrue(languages.all { it.has(key) })
            }
        }
    }
}
