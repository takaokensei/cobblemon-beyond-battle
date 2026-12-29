package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import kotlin.test.*

class GhostFieldTest {
    private fun resource(path: String) =
        JsonParser.parseString(assertNotNull(javaClass.getResource(path), path).readText()).asJsonObject

    @Test
    fun ghostWorkUsesShadowBallAndPricesOneEchoShardPerOrder() {
        val type = FieldRecipes.parse("ghost", resource("/data/companions/companions/field_work/ghost.json"))
        assertEquals("shadowball", type.move)
        assertTrue(assertNotNull(MoveCatalog.get(type.move)).officialEffect)
        val echo = type.steps.single { it.says == "echo" }
        assertEquals("convert", echo.kind)
        assertEquals("minecraft:amethyst_shard", echo.raw["from"].asString)
        assertEquals("minecraft:echo_shard", echo.raw["to"].asString)
        assertEquals(8, echo.raw["per"].asInt)
        assertEquals(8, echo.raw["limit"].asInt)
        assertEquals(600, echo.cooldown)
        for (locale in listOf("en_us", "pt_br")) {
            val lang = resource("/assets/companions_ghost/lang/$locale.json")
            for (step in type.steps) assertTrue(lang.has("work.companions.done.${step.says}"), locale)
        }
    }
}
