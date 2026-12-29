package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RockTunnelTest {
    private fun json(path: String) = JsonParser.parseString(javaClass.getResource(path)!!.readText()).asJsonObject

    @Test
    fun rockUsesARegisteredMoveAndExcludesOreFromTheWall() {
        val folder = "/data/companions/companions/field_work"
        val rock = FieldRecipes.parse("rock", json("$folder/rock.json"))
        assertNotNull(MoveCatalog.get(rock.move))
        val step = rock.steps.single()
        assertEquals("tunnel", step.kind)
        val blocks = step.raw.getAsJsonArray("blocks").map { it.asString }
        val mine = json("$folder/mine.json").getAsJsonArray("steps").single().asJsonObject
        val ores = mine.getAsJsonArray("ores").map { it.asString }
        assertTrue("minecraft:stone" in blocks && "minecraft:deepslate" in blocks)
        assertTrue(blocks.none { it in ores || it.endsWith("_ore") || it.startsWith("#") })
        for (locale in listOf("en_us", "pt_br")) {
            val messages = json("/assets/companions_rock/lang/$locale.json")
            assertTrue(messages.has("work.companions.done.${step.says}"))
            assertTrue(messages.has("work.companions.tunnel_blocked"))
        }
    }
}
