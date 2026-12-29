package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FlyingFieldTest {
    private fun json(path: String) = JsonParser.parseString(checkNotNull(javaClass.getResource(path)).readText()).asJsonObject

    @Test
    fun gustUsesOfficialAssetsAndSeparateHarvestRecipes() {
        val flying = FieldRecipes.parse("flying", json("/data/companions/companions/field_work/flying.json"))
        assertEquals("gust", flying.move)
        assertTrue(MoveCatalog.get(flying.move)?.officialEffect == true)
        ZipFile("local/cobblemon.jar").use { jar ->
            assertNotNull(jar.getEntry("data/cobblemon/action_effects/moves/${flying.move}.json"))
            for (item in flying.boosts) {
                assertNotNull(jar.getEntry("assets/cobblemon/models/item/${item.substringAfter(':')}.json"))
            }
        }
        assertEquals(listOf("pick", "pick", "pick", "shake", "sweep"), flying.steps.map { it.kind })
        assertEquals(400, flying.steps.single { it.kind == "shake" }.cooldown)
        val plants = flying.steps.associate { step ->
            assertTrue(step.spread)
            step.says to step.raw.getAsJsonArray("blocks").map { it.asString }.toSet()
        }
        assertEquals(mapOf(
            "sweet_berries" to setOf("minecraft:sweet_berry_bush"),
            "cocoa" to setOf("minecraft:cocoa"),
            "glow_berries" to setOf("minecraft:cave_vines", "minecraft:cave_vines_plant"),
            "rustle" to setOf("#minecraft:leaves"),
            "sweep" to setOf("minecraft:short_grass", "minecraft:fern", "minecraft:cobweb"),
        ), plants)
        for (locale in listOf("en_us", "pt_br")) {
            val messages = json("/assets/companions_flying/lang/$locale.json")
            for (key in plants.keys) assertTrue(messages.has("work.companions.done.$key"))
        }
    }
}
