package dev.companions

import kotlin.test.*

class PartnerOrderTest {
    @Test
    fun sameDirectionsByNameTextAndVoice() {
        for ((phrase, command) in mapOf(
            "busca" to PartnerCommand.FETCH, "pega os itens" to PartnerCommand.FETCH, "pega itens" to PartnerCommand.FETCH,
            "vem" to PartnerCommand.COME, "fica" to PartnerCommand.STAY, "segue" to PartnerCommand.FOLLOW,
        )) {
            val order = Orders.parseOrder(phrase)
            assertEquals(Intent.EXECUTE, order.intent)
            assertEquals(command, order.partnerCommand)
            assertNull(order.moveId)
            assertEquals(order.copy(name = "luz"), Orders.parseOrder("Luz, $phrase!", listOf("Luz"), true, 0.41f)) // A real "segue" scored 41%.
            for (confidence in listOf(0f, 0.34f, Float.NaN, Float.POSITIVE_INFINITY)) {
                val uncertain = Orders.parseOrder(phrase, fromVoice = true, confidence = confidence)
                assertEquals(Intent.ASK, uncertain.intent)
                assertNull(uncertain.partnerCommand)
            }
            assertEquals(Intent.STOP, Orders.parse("não $phrase"))
            assertEquals(Intent.IGNORE, Orders.parse("ele disse $phrase"))
        }
        assertEquals("cut", Orders.parseOrder("pega madeira").moveId)
    }
}

class EverydayOrderTest {
    @Test
    fun understandsWhatPeopleSay() {
        fun parse(line: String) = Orders.parseOrder(line, fromVoice = true, confidence = 0.6f)
        for (line in listOf("pega madeira pra mim", "corta essa árvore aí", "árvore pra mim", "Traga madeira, por favor", "derruba aquela árvore")) {
            assertEquals("cut" to Intent.EXECUTE, parse(line).let { it.moveId to it.intent }, line)
        }
        for ((line, order) in mapOf("pega esses itens pra mim" to PartnerCommand.FETCH, "vem cá" to PartnerCommand.COME,
            "me acompanha" to PartnerCommand.FOLLOW, "fica aí" to PartnerCommand.STAY)) assertEquals(order, parse(line).partnerCommand, line)
        for (line in listOf("assa essa carne", "acende a fogueira pra mim", "colhe o trigo", "essa carne")) {
            assertEquals(FieldCommand.WORK, parse(line).fieldCommand, line)
        }
    }

    @Test
    fun conversationIsNotAnOrder() {
        for (line in listOf("a madeira acabou", "que árvore bonita", "eu vou pegar madeira", "isso", "ele pega madeira")) {
            val intent = Orders.parseOrder(line, fromVoice = true, confidence = 0.95f).intent
            assertNotEquals(Intent.EXECUTE, intent, line)
        }
        assertEquals(Intent.IGNORE, Orders.parse("itens"), "typed")
        // The crosshair says who "nele" is.
        assertEquals("flamethrower", Orders.parseOrder("usa lança-chamas nele").moveId)
        for (line in listOf("não pega madeira", "não corta essa árvore")) assertEquals(Intent.STOP, Orders.parse(line), line)
    }
}

class FightOrderTest {
    @Test
    fun attackAndGuard() {
        fun parse(line: String) = Orders.parseOrder(line, fromVoice = true, confidence = 0.6f)
        for (line in listOf("ataca", "ataca o zumbi", "ataca aquele monstro ali", "mata ele")) assertEquals(FieldCommand.ATTACK, parse(line).fieldCommand, line)
        for (line in listOf("me defende", "me protege")) assertEquals(FieldCommand.GUARD_ON, parse(line).fieldCommand, line)
        for (line in listOf("não me defende", "para de me defender")) assertEquals(FieldCommand.GUARD_OFF, parse(line).fieldCommand, line)
        assertEquals(Intent.STOP, parse("não ataca").intent)
    }

    @Test
    fun aMidLevelPartnerNeedsAFewHits() {
        assertTrue(dev.companions.action.MonsterDamage.of(90.0, 45) in 6f..9f)
        assertTrue(dev.companions.action.MonsterDamage.of(150.0, 500) <= 30f)
        assertEquals(10f, dev.companions.action.MonsterDamage.held(10f, Timing.held(4)))
        assertEquals(16f, dev.companions.action.MonsterDamage.held(10f, Timing.held(500)), 0.001f)
    }
}
