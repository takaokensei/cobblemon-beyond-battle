package dev.companions

import kotlin.test.*

class VoicePhrasesTest {
    @Test
    fun everyPhraseIsAnOrder() {
        for (phrase in VoicePhrases.all - setOf("aqui", "ali")) {
            val intent = Orders.parseOrder(phrase, fromVoice = true, confidence = 0.9f).intent
            assertNotEquals(Intent.IGNORE, intent, phrase)
            assertNotEquals(Intent.ASK, intent, phrase)
            if (phrase.startsWith("não ") && phrase != "não me defende") assertEquals(Intent.STOP, intent, phrase)
        }
    }

    @Test
    fun namesUseTheSpellingOfTheModel() {
        assertEquals("jato de água", VoicePhrases.spoken("Jato d'Água"))
        assertEquals("superfang", Orders.parseOrder("usa super presa", fromVoice = true, confidence = 0.9f).moveId)
        assertEquals("lança chamas", VoicePhrases.spoken("Lança-chamas"))
    }

    @Test
    fun miningOrdersSayWhatToLookFor() {
        fun said(text: String, voice: Boolean = true) =
            Orders.parseOrder(text, listOf("Squirtle", "Charizard"), fromVoice = voice, confidence = 0.9f)
        for ((text, what) in listOf("minério pedra" to Gather.STONE, "mineira carvão" to Gather.COAL, "pega ferro pra mim" to Gather.IRON,
            "quebra esse minério" to Gather.ORE, "pedra pedra pra mim" to Gather.STONE)) {
            val order = said(text)
            assertEquals(FieldCommand.GATHER, order.fieldCommand, text)
            assertEquals(what, order.gather, text)
        }
        val named = said("Squirtle, minere pedra", voice = false)
        assertEquals(Gather.STONE, named.gather)
        assertEquals("squirtle", named.name)
        assertEquals("charizard", said("Charizard pega madeira", voice = false).name)
        assertEquals(FieldCommand.GATHER, said("minere", voice = false).fieldCommand)
        assertNull(said("minere", voice = false).gather)
        // Talking about stones is not an order, and "não" always wins.
        for (text in listOf("essa pedra", "a rocha", "essa pedra mim")) assertNull(said(text).gather, text)
        assertEquals(Intent.STOP, said("não minere pedra", voice = false).intent)
    }

    @Test
    fun namesByEarMapsOnlyActivePartnersAndKeepsConversationSafe() {
        assertTrue(VoicePhrases.forPartners(emptyList()).isEmpty())
        assertTrue(VoicePhrases.shortForPartners(emptyList()).isEmpty())

        val onlySquirtle = VoicePhrases.forPartners(listOf("Squirtle"))
        assertTrue(onlySquirtle.any { it == "escrito minério pedra" })
        assertTrue(onlySquirtle.none { it.startsWith("charles arte ") })
        assertTrue(onlySquirtle.size <= 80, "Active partner grammar must stay short, got ${onlySquirtle.size}")

        // Rewriting requires the species to be active and followed by a command word.
        assertEquals("squirtle minério pedra", VoicePhrases.resolveHeard("escrito minério pedra", listOf("Squirtle")))
        assertEquals("escrito minério pedra", VoicePhrases.resolveHeard("escrito minério pedra", listOf("Charizard")))
        assertEquals("escrito", VoicePhrases.resolveHeard("escrito", listOf("Squirtle")))

        // Accent-insensitive matching works both from Vosk text and normalized Orders input.
        val out = listOf("Squirtle", "Charizard", "Gengar")
        val mine = Orders.parseOrder("escrito minério pedra", out, fromVoice = true, confidence = 0.9f)
        assertEquals(Intent.EXECUTE, mine.intent)
        assertEquals(FieldCommand.GATHER, mine.fieldCommand)
        assertEquals(Gather.STONE, mine.gather)
        assertEquals("squirtle", mine.name)

        val flame = Orders.parseOrder("chá risada usa lança chamas", out, fromVoice = true, confidence = 0.9f)
        assertEquals(Intent.EXECUTE, flame.intent)
        assertEquals("flamethrower", flame.moveId)
        assertEquals("charizard", flame.name)

        val halt = Orders.parseOrder("já enviar para", out, fromVoice = true, confidence = 0.9f)
        assertEquals(Intent.STOP, halt.intent)

        // Conversation containing species names or exact sound-alike words must stay IGNORE.
        for (chat in listOf(
            "chá risada",
            "escrito cá",
            "o charizard é muito forte",
            "isso está escrito no caderno",
            "meu tio chegou cedo",
            "pique show",
            "a carne está pronta na mesa",
            "esquilo teu vem rápido",
        )) {
            assertEquals(Intent.IGNORE, Orders.parseOrder(chat, out, fromVoice = true, confidence = 0.95f).intent, chat)
        }
    }

    @Test
    fun everyEnglishPhraseIsRecognizedByExistingParser() {
        val guardOff = setOf(
            "don't guard", "don't guard me", "don't protect me", "don't defend me",
            "do not guard me", "do not protect me", "do not defend me",
        )
        for (phrase in VoicePhrases.englishAll) {
            val order = Orders.parseOrder(phrase, fromVoice = true, confidence = 0.9f)
            assertNotEquals(Intent.IGNORE, order.intent, phrase)
            assertNotEquals(Intent.ASK, order.intent, phrase)
            if (phrase in guardOff) {
                assertEquals(FieldCommand.GUARD_OFF, order.fieldCommand, phrase)
            } else if (phrase.startsWith("don't ") || phrase.startsWith("do not ")) {
                assertEquals(Intent.STOP, order.intent, phrase)
            }
        }
        // Confidence thresholds match Portuguese: harmless movement uses 0.35, moves use 0.5.
        assertEquals(Intent.EXECUTE, Orders.parseOrder("follow me", fromVoice = true, confidence = 0.40f).intent)
        assertEquals(Intent.ASK, Orders.parseOrder("follow me", fromVoice = true, confidence = 0.25f).intent)
        assertEquals(Intent.ASK, Orders.parseOrder("use flamethrower", fromVoice = true, confidence = 0.40f).intent)
        assertEquals("msg.companions.ask.confirm_move", Orders.parseOrder("use flamethrower", fromVoice = true, confidence = 0.40f).reasonKey)
        assertEquals(Intent.ASK, Orders.parseOrder("chop that tree", fromVoice = true, confidence = 0.40f).intent)
        assertEquals("msg.companions.ask.confirm_cut", Orders.parseOrder("chop that tree", fromVoice = true, confidence = 0.40f).reasonKey)
        assertEquals(Intent.STOP, Orders.parseOrder("don't use flamethrower", fromVoice = true, confidence = 0.0f).intent)
        // Spoken split move word.
        assertEquals("psybeam", Orders.parseOrder("use psy beam", fromVoice = true, confidence = 0.9f).moveId)
        assertEquals("psy beam", VoicePhrases.spokenEnglish("Psybeam"))
        // Active partner grammar for English only includes in-vocab species and never injects PT sound-alikes.
        val pikachu = VoicePhrases.forPartners(listOf("Pikachu", "Charizard"), lang = "en")
        assertTrue(pikachu.any { it == "pikachu come here" })
        assertTrue(pikachu.none { it.startsWith("charizard ") })
        assertTrue(pikachu.none { it.startsWith("charles arte ") })
        assertTrue(VoicePhrases.forPartners(listOf("Charizard"), lang = "en").isEmpty())
        assertEquals("pikachu", Orders.parseOrder("pikachu use thunderbolt", listOf("Pikachu"), fromVoice = true, confidence = 0.9f).name)
        // Ordinary English conversation stays ignored.
        for (chat in listOf(
            "this game is really fun today",
            "i think it might rain tomorrow",
            "what should we have for dinner",
            "my friend has a strong pikachu",
        )) {
            assertEquals(Intent.IGNORE, Orders.parseOrder(chat, listOf("Pikachu"), fromVoice = true, confidence = 0.95f).intent, chat)
        }
    }
}
