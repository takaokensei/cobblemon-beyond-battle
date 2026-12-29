package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IceFieldTest {
    private fun json(path: String) =
        JsonParser.parseString(checkNotNull(javaClass.getResource(path)).readText()).asJsonObject

    @Test fun iceBeamOnlySpreadsOnWaterAndIce() {
        val type = FieldRecipes.parse("ice", json("/data/companions/companions/field_work/ice.json"))
        assertEquals("icebeam", type.move)
        assertTrue(MoveCatalog.get(type.move)?.officialEffect == true)
        val langs = listOf("en_us", "pt_br").map { json("/assets/companions_ice/lang/$it.json") }
        val pairs = mutableMapOf<String, String>()
        for (step in type.steps) {
            assertEquals("replace", step.kind)
            val (from, to) = step.raw.getAsJsonObject("blocks").entrySet().single()
            assertEquals(null, pairs.put(from, to.asString))
            assertEquals(from == "minecraft:water" || from == "minecraft:ice", step.spread)
            if (from == "minecraft:water") assertTrue(step.raw.get("open_above").asBoolean)
            for (lang in langs) {
                val message = lang.get("work.companions.done.${step.says}").asString
                assertEquals(if (step.spread) 2 else 1, "%s".toRegex().findAll(message).count())
            }
        }
        assertEquals(mapOf(
            "minecraft:water" to "minecraft:ice",
            "minecraft:ice" to "minecraft:packed_ice",
            "minecraft:water_cauldron" to "minecraft:powder_snow_cauldron",
            "minecraft:powder_snow" to "minecraft:snow_block",
            "minecraft:snow_block" to "minecraft:powder_snow"
        ), pairs)
    }
}
