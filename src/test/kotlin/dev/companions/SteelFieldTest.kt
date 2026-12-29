package dev.companions

import com.google.gson.JsonParser
import dev.companions.action.MoveCatalog
import dev.companions.work.FieldRecipes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SteelFieldTest {
    private fun json(path: String) = JsonParser.parseString(checkNotNull(javaClass.getResource(path)).readText()).asJsonObject

    @Test
    fun steelRepairsBothDamageLevelsOneForOne() {
        val steel = FieldRecipes.parse("steel", json("/data/companions/companions/field_work/steel.json"))
        assertEquals("bulletpunch", steel.move)
        assertTrue(MoveCatalog.get(steel.move)?.officialEffect == true)
        val inputs = setOf("minecraft:chipped_anvil", "minecraft:damaged_anvil")
        val placed = steel.steps.single { it.kind == "replace" }
        assertTrue(placed.spread)
        val blocks = placed.raw.getAsJsonObject("blocks")
        assertEquals(inputs, blocks.keySet())
        val loose = steel.steps.filter { it.kind == "convert" }
        assertEquals(inputs, loose.map { it.raw["from"].asString }.toSet())
        for (step in loose) {
            val from = step.raw["from"].asString
            assertEquals("minecraft:anvil", blocks[from].asString)
            assertEquals(blocks[from], step.raw["to"])
            assertEquals(1, step.raw["per"]?.asInt ?: 1)
            assertEquals(4, step.raw["limit"].asInt)
        }
        for (locale in listOf("en_us", "pt_br")) {
            val messages = json("/assets/companions_steel/lang/$locale.json")
            for (step in steel.steps) {
                val message = messages["work.companions.done.${step.says}"].asString
                assertEquals(2, Regex("%s").findAll(message).count())
            }
        }
    }
}
