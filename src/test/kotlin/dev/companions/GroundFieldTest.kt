package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GroundFieldTest {
    private fun resource(path: String) =
        JsonParser.parseString(requireNotNull(javaClass.getResource(path)).readText()).asJsonObject

    private val ground = FieldRecipes.parse("ground", resource("/data/companions/companions/field_work/ground.json"))

    @Test
    fun tillingTargetsOnlyGrassAndDirtAndKeepsPathsIntact() {
        val till = ground.steps.single { it.says == "till" }
        assertEquals("replace", till.kind)
        assertEquals(1, till.raw["reach"].asInt)
        val blocks = till.raw.getAsJsonObject("blocks")
        assertEquals(setOf("minecraft:grass_block", "minecraft:dirt"), blocks.keySet())
        for (block in blocks.keySet()) assertEquals("minecraft:farmland", blocks[block].asString)
        for (step in ground.steps.filter { it.kind == "replace" }) {
            assertTrue(step.spread && step.raw["open_above"].asBoolean)
        }
    }

    @Test
    fun looseMaterialsTakePriorityAndMatchTheirPlacedRecipes() {
        val materials = mapOf("sand" to "sandstone", "red_sand" to "red_sandstone", "mud" to "packed_mud")
        val drops = ground.steps.takeWhile { it.kind == "convert" }
        assertEquals(materials.size, drops.size)
        for ((input, output) in materials) {
            val drop = drops.single { it.raw["from"].asString == "minecraft:$input" }
            val placed = ground.steps.single { it.kind == "replace" && it.says == drop.says }
            assertEquals("minecraft:$output", drop.raw["to"].asString)
            assertEquals(drop.raw["to"], placed.raw.getAsJsonObject("blocks")["minecraft:$input"])
        }
        assertEquals("bulldoze", ground.move)
        assertTrue(MoveCatalog.get(ground.move)?.officialEffect == true)
        for (locale in listOf("en_us", "pt_br")) {
            val lang = resource("/assets/companions_ground/lang/$locale.json")
            for (step in ground.steps) assertTrue(lang.has("work.companions.done.${step.says}"), locale)
        }
    }
}
