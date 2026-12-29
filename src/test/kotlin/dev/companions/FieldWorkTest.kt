package dev.companions

import com.google.gson.JsonParser
import dev.companions.work.FieldPower
import dev.companions.work.FieldRecipes
import kotlin.test.*

class FieldWorkTest {
    @Test
    fun strengthSetsTheAmountAndSpeedTheWait() {
        assertEquals(FieldPower(8, 0, 180), FieldPower.of(49, 20, 20, false))
        assertEquals(FieldPower(16, 1, 0), FieldPower.of(20, 50, 400, false))
        assertEquals(FieldPower(32, 2, 100), FieldPower.of(100, 1, 100, true))
        assertEquals(FieldPower(64, 3, 200), FieldPower.of(1, 300, 0, false))
    }

    @Test
    fun shippedTypesAreReadable() {
        for (type in listOf("fire", "water", "grass", "electric")) {
            val text = javaClass.getResource("/data/companions/companions/field_work/$type.json")!!.readText()
            assertTrue(FieldRecipes.parse(type, JsonParser.parseString(text).asJsonObject).steps.isNotEmpty(), type)
        }
        val typo = """{"move":"ember","particle":"a","sound":"b","steps":[{"do":"smlet"}]}"""
        assertFailsWith<IllegalArgumentException> { FieldRecipes.parse("fire", JsonParser.parseString(typo).asJsonObject) }
    }

    @Test
    fun spokenWorkOrders() {
        assertEquals(FieldCommand.WORK, Orders.parseOrder("Charmander, trabalha aqui!", listOf("Charmander")).fieldCommand)
        assertEquals(FieldCommand.ON, Orders.parseOrder("liga o trabalho").fieldCommand)
        assertEquals(Intent.STOP, Orders.parseOrder("não trabalha aqui").intent)
        assertEquals(Intent.ASK, Orders.parseOrder("trabalha", fromVoice = true, confidence = 0.3f).intent)
    }
}
