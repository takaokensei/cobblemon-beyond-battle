package dev.companions

import dev.companions.action.MoveCatalog
import dev.companions.action.OfficialMoveCatalog
import java.text.Normalizer
import java.util.Locale

enum class Intent {
    EXECUTE,
    STOP,
    ASK,
    CONFIRM,
    DENY,
    IGNORE,
}

enum class PartnerCommand { FETCH, COME, STAY, FOLLOW }

enum class FieldCommand { WORK, HELP, FARM, ON, OFF, ATTACK, GUARD_ON, GUARD_OFF, GATHER, DIVE, DIG, PHOTO }

/** What a partner can look for by itself. */
enum class Gather { WOOD, STONE, ORE, COAL, IRON, COPPER, GOLD, REDSTONE, LAPIS, DIAMOND, EMERALD }

data class ParsedOrder(
    val intent: Intent,
    val moveId: String? = null,
    val isGatherRequest: Boolean = false,
    val needsConfirmation: Boolean = false,
    val reasonKey: String? = null,
    val reasonMoveId: String? = null,
    val partnerCommand: PartnerCommand? = null,
    val fieldCommand: FieldCommand? = null,
    val gather: Gather? = null,
    /** The partner that was called by its name. */
    val name: String? = null,
)

object Orders {
    const val VOICE_CONFIDENCE_THRESHOLD = 0.5f

    /** Short words score low even when they are heard right. Walking or fetching by mistake does no harm. */
    const val HARMLESS_CONFIDENCE_THRESHOLD = 0.35f

    fun voiceThreshold(text: String): Float {
        val line = normal(text)
        return if (line in partnerCommands || fieldCommands[line] == FieldCommand.PHOTO || everyday(line, true)?.partnerCommand != null || english(line)?.let { it.partnerCommand != null || it.fieldCommand == FieldCommand.PHOTO } == true) {
            HARMLESS_CONFIDENCE_THRESHOLD
        } else {
            VOICE_CONFIDENCE_THRESHOLD
        }
    }

    private val accent = Regex("\\p{M}+")
    private val spaces = Regex("\\s+")
    private val punctuation = Regex("[!?.,;:]+")
    private val alias = Regex("[a-z0-9]{1,24}")
    private val reserved = setOf(
        "nao", "nunca", "para", "pare", "stop", "espera", "cancela", "sem", "nem",
        "evite", "talvez", "ignore", "se", "ele", "ela", "cancelar", "proibido", "sim", "ok",
    )

    // Keep negation in sync with both command grammars. A bare "não" still declines a prompt.
    private const val FLAME_VERBS = "usa|use|solta|solte|manda|mande|mande um|lance|lanca|dispare|dispara|atira|atire|faz|faca|quero que use"
    private const val CUT_VERBS = "usa|use|usar|corta|corte|cortar|coleta|colete|coletar|pega|pegue|derruba|derrube"
    private val partnerCommands = mapOf(
        "busca" to PartnerCommand.FETCH, "busca aqui" to PartnerCommand.FETCH,
        "busca os itens" to PartnerCommand.FETCH, "pega os itens" to PartnerCommand.FETCH,
        "traz os itens" to PartnerCommand.FETCH, "pega isso" to PartnerCommand.FETCH,
        "busca itens" to PartnerCommand.FETCH, "pega itens" to PartnerCommand.FETCH, "traz itens" to PartnerCommand.FETCH,
        "vem" to PartnerCommand.COME, "vem aqui" to PartnerCommand.COME,
        "fica" to PartnerCommand.STAY, "fica aqui" to PartnerCommand.STAY,
        "segue" to PartnerCommand.FOLLOW, "me segue" to PartnerCommand.FOLLOW,
    )

    /**
     * Everyday orders, understood by their key words: "pega madeira pra mim", "corta essa árvore aí".
     * Every word has to be known, so conversation about trees stays conversation. Rows are tried in order.
     */
    private class Topic(val order: ParsedOrder, objects: String, verbs: String, shared: String = "", val nameIsEnough: Boolean = true) {
        val objects = words(objects)
        /** Enough to know what is meant. [shared] verbs need an object: "pega madeira", but "pega isso" is an item. */
        val verbs = words(verbs)
        val known = this.objects + this.verbs + words(shared)
    }
    private fun words(line: String) = line.split(' ').filter { it.isNotEmpty() }.toSet()
    private const val GET = "pega pegue pegar busca busque buscar traz traga trazer junta recolhe"
    private const val MINE = "minera minere minerar mina mine quebra quebre quebrar cava cave cavar"

    /** "Minere pedra", "pega carvão pra mim", "quebra esse minério". */
    private val minerals = listOf(
        Gather.COAL to "carvao carvoes", Gather.IRON to "ferro ferros", Gather.COPPER to "cobre", Gather.GOLD to "ouro ouros",
        Gather.REDSTONE to "redstone", Gather.LAPIS to "lapis", Gather.DIAMOND to "diamante diamantes",
        Gather.EMERALD to "esmeralda esmeraldas", Gather.ORE to "minerio minerios", Gather.STONE to "pedra pedras rocha rochas pedregulho",
    ).map { (what, names) -> Topic(ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.GATHER, gather = what), names, "", "$GET $MINE", nameIsEnough = false) }

    private val topics = listOf(
        Topic(
            ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.DIG),
            "tesouro tesouros",
            "fareja fareje farejar",
            "cava cave cavar procura procure procurar busca busque buscar acha ache achar",
            nameIsEnough = true,
        ),
    ) + minerals + listOf(
        Topic(ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.GATHER), "", "minera minere minerar"),
        Topic(ParsedOrder(Intent.EXECUTE, moveId = "cut", isGatherRequest = true),
            "arvore arvores madeira madeiras tronco lenha", "corta corte cortar derruba derrube", GET),
        Topic(ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.WORK),
            "carne fogueira forno trigo plantacao colheita",
            "assa asse assar cozinha cozinhe acende acenda planta plante colhe colha colher rega regue trabalha trabalhe", GET),
        Topic(ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.FETCH), "item itens coisas", GET),
        Topic(ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.ATTACK),
            "zumbi monstro monstros esqueleto aranha bicho nele nela ele ela", "ataca ataque atacar mata mate matar"),
        Topic(ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.GUARD_ON), "", "defende defenda defender protege proteja proteger"),
        Topic(ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.COME), "", "vem venha"),
        Topic(ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.FOLLOW), "", "segue siga acompanha acompanhe"),
        Topic(ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.STAY), "", "fica fique"),
    )
    private val fillers = words("o a os as um uma uns umas esse essa esses essas este esta isso isto aquele aquela aquilo " +
        "nesse nessa naquele naquela me mim pra para por favor aqui ali ai la ca agora logo tudo todos todas de do da no na e ei oi")

    /** The speech model does not know "minere" and hears its closest words. */
    private val heardAsMine = setOf("minerio", "mineira", "mineiro")

    private fun everyday(line: String, fromVoice: Boolean): ParsedOrder? {
        val words = line.split(' ')
        val said = when {
            !fromVoice || line == "minerio" -> words
            words[0] in heardAsMine -> listOf("minere") + words.drop(1)
            words[0] == "pedra" && words.size > 1 -> listOf("pega") + words.drop(1) // The two sound almost the same.
            else -> words
        }
        val content = said.filter { it !in fillers }
        // Naming the thing is enough while the voice key is held: the first word of a sentence is the one a microphone loses.
        val named = fromVoice || said.any { it in polite } || content.size > 1
        return topics.firstOrNull { topic ->
            content.isNotEmpty() && content.all { it in topic.known } && (content.any { it in topic.verbs } ||
                content.any { it in topic.objects } && if (topic.nameIsEnough) named else content.any { it !in topic.objects })
        }?.order
    }
    private val polite = setOf("mim", "favor", "esse", "essa", "aquele", "aquela")

    private val fieldCommands = mapOf(
        "ajuda aqui" to FieldCommand.HELP, "me ajuda aqui" to FieldCommand.HELP,
        "cuida da horta" to FieldCommand.FARM, "cuida da plantacao" to FieldCommand.FARM, "cuida da fazenda" to FieldCommand.FARM,
        "cuida dessa horta" to FieldCommand.FARM, "cuida dessa plantacao" to FieldCommand.FARM,
        "trabalha" to FieldCommand.WORK, "trabalha aqui" to FieldCommand.WORK,
        "liga o trabalho" to FieldCommand.ON, "desliga o trabalho" to FieldCommand.OFF,
        "nao me defende" to FieldCommand.GUARD_OFF, "nao me protege" to FieldCommand.GUARD_OFF,
        "para de me defender" to FieldCommand.GUARD_OFF, "para de me proteger" to FieldCommand.GUARD_OFF,
        "mergulha" to FieldCommand.DIVE, "mergulha comigo" to FieldCommand.DIVE,
        "guia meu mergulho" to FieldCommand.DIVE, "me acompanha na agua" to FieldCommand.DIVE,
        "cava aqui" to FieldCommand.DIG, "procura algo aqui" to FieldCommand.DIG,
        "sorria" to FieldCommand.PHOTO, "sorriam" to FieldCommand.PHOTO, "xis" to FieldCommand.PHOTO,
        "foto em familia" to FieldCommand.PHOTO, "posem" to FieldCommand.PHOTO,
    )
    private val stop = Regex(
        "(?:pare|para|parar|pare agora|para agora|para com isso|cancela|cancele|cancelar|stop|espera|espere|chega|interrompa" +
            "|nao (?:busca|traz|vem|fica|segue|me segue|trabalha|ataca|ataque|queima|queime|$FLAME_VERBS|$CUT_VERBS|minera|minere|quebra|quebre|cava|cave)\\b.*)"
    )
    private val confirm = Regex("(?:sim|confirma|confirmo|confirmar|isso|pode ir|pode usar|yes)")
    private val deny = Regex("(?:nao|negativo|deixa|cancela isso|no)")

    private val flameVerb = "(?:(?:$FLAME_VERBS)(?: um| o)? )?"
    private val flameTarget = "(?: aqui| ali| naquele ali| nesse bloco| neste bloco| no bloco| naquele bloco| no alvo| ali na frente| agora| nele| nela| em cima dele)?"
    private val flameExec = Regex("${flameVerb}(?:flame ?thrower|lanca ?chamas)$flameTarget")

    private val cutVerb = "(?:(?:$CUT_VERBS)(?: um| uma| o| a| esse| este| aquele| essa| esta| aquela)? )?"
    private val cutTarget = "(?: aqui| ali| essa arvore| esta arvore| aquela arvore| esse tronco| este tronco| madeira| arvore| tronco| folhas| agora)?"
    private val cutExec = Regex("${cutVerb}(?:cut|corte|slash|madeira|arvore|tronco|folhas)$cutTarget")
    private val officialNames: Map<String, String> = buildMap {
        for ((id, names) in OfficialMoveCatalog.names) for (name in names) {
            val plain = normal(name)
            put(plain.replace("'", ""), id)
            put(normal(VoicePhrases.spoken(name)), id) // "Jato d'Água" is heard as "jato de água".
        }
    }
    private val officialOrder = Regex("(?:(?<verb>$FLAME_VERBS|ataca com|ataque com)(?: um| uma| o| a)? )?(?<name>.+?)$flameTarget")

    /** A single word such as "mordida" needs a verb, so it cannot fire by itself from a voice transcript. */
    private fun officialMove(line: String): String? {
        val match = officialOrder.matchEntire(line) ?: return null
        val name = match.groups["name"]!!.value.replace("'", "").replace("’", "")
        return officialNames[name]?.takeIf { match.groups["verb"] != null || ' ' in name }
    }

    // Typed English only. Match whole requests so unknown words cannot disappear into an action.
    private val englishReserved = words("dont do never not no cancel wait yes halt")
    private val englishStop = Regex("""(?:stop|cancel|halt|wait|don['’]?t|do not|never|not)(?: .*)?""")
    private val guardOff = Regex("""(?:stop (?:guarding|protecting|defending)|(?:don['’]?t|do not) (?:guard|protect|defend))(?: me)?""")
    private val englishOrders = listOf(
        Regex("fetch|fetch here|pick up|pick (?:it|them|that) up|(?:fetch|retrieve|bring back|get|bring|collect|pick up)(?: me)? " +
            "(?:the |those |these |some |all )?(?:items?|drops?|loot|stuff|it|that|this|them|everything)") to
            ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.FETCH),
        Regex("come(?: here| over| over here| back| to me| back to me)?|return to me") to
            ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.COME),
        Regex("stay(?: here| there| put)?|hold position") to
            ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.STAY),
        Regex("follow(?: me| along)?|come with me|stick with me") to
            ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.FOLLOW),
        Regex("(?:attack|hit|fight)(?: (?:that |the |this )?(?:monster|mob|zombie|skeleton|spider|target|it|that|him|her|there))?") to
            ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.ATTACK),
        Regex("work(?: here| there| on this| on that)?|(?:cook|light|harvest|water|plant|power)(?: it| this| that)?|" +
            "cook (?:the )?(?:meat|food)|light (?:the )?(?:campfire|furnace)|power (?:the )?bulb|" +
            "(?:harvest|plant|water) (?:the )?(?:wheat|crops)|water (?:the )?(?:soil|field)") to
            ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.WORK),
        Regex("help(?: me)?(?: here| out here| around here)?|keep helping(?: here)?") to
            ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.HELP),
        Regex("farm(?: here| this| this field| the field)?|tend (?:the |this )?(?:field|farm|crops)|work (?:the |this )field") to
            ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.FARM),
        Regex("(?:turn on|enable) (?:field )?work|(?:field )?work on") to ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.ON),
        Regex("(?:turn off|disable) (?:field )?work|(?:field )?work off") to ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.OFF),
        Regex("guard|(?:guard|protect|defend) me|guard on") to ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.GUARD_ON),
        Regex("guard off|disable guard") to ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.GUARD_OFF),
        Regex("dive(?: with me)?|swim with me|escort my swim|lead my dive") to ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.DIVE),
        Regex("(?:dig|sniff|search)(?: around| here)?(?: for (?:a |some )?treasure)?|(?:find|dig up|look for) (?:a |some )?treasure") to
            ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.DIG),
        Regex("smile|say cheese|family photo|group photo|take a photo|pose(?: for a photo)?") to
            ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.PHOTO),
    )
    private val englishGather = Regex(
        "(?:go )?(get|bring|fetch|collect|gather|find|mine|dig up|chop down|chop|cut down|cut)(?: me)? " +
            "(?:some |the |a |this |that )?(.+?)(?: here| there| nearby)?"
    )
    private val englishMaterials = Gather.entries.associateBy { it.name.lowercase(Locale.ROOT) } + mapOf(
        "logs" to Gather.WOOD, "log" to Gather.WOOD, "tree" to Gather.WOOD, "trees" to Gather.WOOD,
        "rocks" to Gather.STONE, "rock" to Gather.STONE, "cobblestone" to Gather.STONE,
        "ores" to Gather.ORE, "diamonds" to Gather.DIAMOND, "emeralds" to Gather.EMERALD, "lapis lazuli" to Gather.LAPIS,
    )
    private val englishMoves: Map<String, String> = buildMap {
        for ((id, names) in OfficialMoveCatalog.names) {
            put(normal(names[1]), id)
            put(normal(VoicePhrases.spokenEnglish(names[1])), id)
        }
    }
    private val englishMove = Regex(
        "(use |cast |launch |fire |attack with )?(.+?)(?: here| there| over there| at (?:it|that|the target)| on (?:it|that|that block))?"
    )

    private fun english(line: String): ParsedOrder? {
        val request = line.removePrefix("please ").removeSuffix(" please").removeSuffix(" for me").removeSuffix(" now")
        when {
            guardOff.matches(request) -> return ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.GUARD_OFF)
            request == "wait here" || request == "wait there" -> return ParsedOrder(Intent.EXECUTE, partnerCommand = PartnerCommand.STAY)
            englishStop.matches(request) -> return ParsedOrder(Intent.STOP)
            request == "yes" || request == "confirm" || request == "go ahead" || request == "do it" -> return ParsedOrder(Intent.CONFIRM)
            request == "no" || request == "decline" || request == "no thanks" -> return ParsedOrder(Intent.DENY)
            request == "mine" || request == "mine here" -> return ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.GATHER)
        }
        englishGather.matchEntire(request)?.let {
            val (verb, material) = it.destructured
            val kind = englishMaterials[material.removeSuffix(" ore")]
            if (kind == Gather.WOOD && verb != "mine" && verb != "dig up")
                return ParsedOrder(Intent.EXECUTE, moveId = "cut", isGatherRequest = true)
            if (kind != null && kind != Gather.WOOD && !verb.startsWith("cut") && !verb.startsWith("chop"))
                return ParsedOrder(Intent.EXECUTE, fieldCommand = FieldCommand.GATHER, gather = kind)
        }
        englishMove.matchEntire(request)?.let {
            val (verb, move) = it.destructured
            if (verb.isNotEmpty() || ' ' in move) {
                val id = when (move) {
                    "flamethrower", "flame thrower" -> "flamethrower"
                    "cut", "slash" -> "cut"
                    else -> englishMoves[move]
                }
                if (id != null) return ParsedOrder(Intent.EXECUTE, moveId = id, isGatherRequest = id == "cut")
            }
        }
        return englishOrders.firstOrNull { it.first.matches(request) }?.second
    }

    private val fireForWood = Regex(".*(?:queim[ae]|incendi[ae]|fogo|flame ?thrower|lanca ?chamas).*(?:arvore|madeira|tronco|lenha|colet).*")

    private val ambiguous = Regex(
        "(?:ataca|ataque|atira|atire|solta|use|usa|faz|manda).*|.*(?:golpe de fogo|usa fogo|use fogo|nele|nela|qual dos dois).*"
    )

    private fun normal(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(accent, "")
            .replace('-', ' ')
            .trim()
            .trimEnd('!', '.', '?')
            .trim()
            .replace(spaces, " ")

    /**
     * Parses a deliberate command or push-to-talk transcript (never ambient chat or entity names).
     * Low-confidence voice inputs downgrade EXECUTE -> ASK so the player must confirm first.
     */
    fun parseOrder(
        text: String,
        names: Collection<String> = emptyList(),
        fromVoice: Boolean = false,
        confidence: Float = 1.0f,
    ): ParsedOrder {
        if (text.length !in 1..160 || text.any { it.isISOControl() }) return ParsedOrder(Intent.IGNORE)
        var line = normal(text)
        var name: String? = null
        if (line.isBlank()) return ParsedOrder(Intent.IGNORE)
        if (stop.matches(line)) return ParsedOrder(Intent.STOP)
        if (fromVoice && names.isNotEmpty()) {
            line = normal(VoicePhrases.resolveHeard(line, names))
        }

        fun canAddress(word: String) = alias.matches(word) && word !in reserved &&
            (fromVoice || word !in englishReserved) && names.any { normal(it) == word }
        val who = line.substringBefore(',').trim()
        if (',' in line && canAddress(who)) {
            name = who
            line = line.substringAfter(',').trim()
        } else if (',' !in line) {
            val head = line.substringBefore(' ')
            if (canAddress(head)) {
                name = head
                line = line.substringAfter(' ', line)
            }
        }
        line = line.replace(punctuation, " ").replace(spaces, " ").trim()

        // Explicit negation and stops always dominate.
        if (stop.matches(line)) return ParsedOrder(Intent.STOP)
        // "Isso" is also what is left of a longer order that was not heard well.
        if (confirm.matches(line) && !(fromVoice && line == "isso")) return ParsedOrder(Intent.CONFIRM)
        if (deny.matches(line)) return ParsedOrder(Intent.DENY)

        english(line)?.let { order ->
            if (!fromVoice || order.intent != Intent.EXECUTE) {
                return if (order.intent == Intent.EXECUTE) order.copy(name = name) else order
            }
            val lowVoice = confidence !in voiceThreshold(line)..1f
            return when {
                !lowVoice -> order.copy(name = name)
                order.moveId == "cut" && order.isGatherRequest -> ParsedOrder(
                    intent = Intent.ASK,
                    moveId = "cut",
                    isGatherRequest = true,
                    needsConfirmation = true,
                    reasonKey = "msg.companions.ask.confirm_cut",
                )
                order.moveId != null -> ParsedOrder(
                    intent = Intent.ASK,
                    moveId = order.moveId,
                    needsConfirmation = true,
                    reasonKey = "msg.companions.ask.confirm_move",
                    reasonMoveId = order.moveId,
                    name = name,
                )
                else -> ParsedOrder(Intent.ASK, reasonKey = "msg.companions.ask.repeat_voice")
            }
        }

        // Quoted gossip/questions stay ignored.
        if (line.startsWith("ele disse") || line.startsWith("ela disse") ||
            line.startsWith("o que ") || line.startsWith("como ") || line.startsWith("voce ") ||
            line.startsWith("se eu ") || line.startsWith("bom dia") || line.startsWith("ela usa") ||
            line.startsWith("ele usa") || line.startsWith("e fogo") || line.startsWith("olha ") ||
            line.startsWith("pode me ouvir")
        ) return ParsedOrder(Intent.IGNORE)

        val lowVoice = fromVoice && confidence !in voiceThreshold(line)..1f
        val everyday = everyday(line, fromVoice)
        val command = partnerCommands[line] ?: everyday?.partnerCommand
        val field = fieldCommands[line] ?: everyday?.fieldCommand
        if (command != null || field != null) {
            // A repeated order gets a fresh aim. Never keep a stale item target for confirmation.
            if (lowVoice) return ParsedOrder(Intent.ASK, reasonKey = "msg.companions.ask.repeat_voice")
            return ParsedOrder(Intent.EXECUTE, partnerCommand = command, fieldCommand = field, gather = everyday?.gather?.takeIf { field == FieldCommand.GATHER }, name = name)
        }

        // Explicitly reject burning trees for wood gathering.
        if (fireForWood.matches(line)) {
            return ParsedOrder(
                intent = Intent.ASK,
                moveId = "cut",
                isGatherRequest = true,
                needsConfirmation = true,
                reasonKey = "msg.companions.ask.fire_for_wood",
            )
        }

        if (flameExec.matches(line)) {
            return if (lowVoice) {
                ParsedOrder(
                    intent = Intent.ASK,
                    moveId = "flamethrower",
                    needsConfirmation = true,
                    reasonKey = "msg.companions.ask.confirm_move",
                    reasonMoveId = "flamethrower",
                    name = name,
                )
            } else {
                ParsedOrder(Intent.EXECUTE, moveId = "flamethrower", name = name)
            }
        }

        if (everyday?.isGatherRequest == true || cutExec.matches(line) && !line.contains("fogo") && !line.contains("flame")) {
            return if (lowVoice) {
                ParsedOrder(
                    intent = Intent.ASK,
                    moveId = "cut",
                    isGatherRequest = true,
                    needsConfirmation = true,
                    reasonKey = "msg.companions.ask.confirm_cut",
                )
            } else {
                ParsedOrder(Intent.EXECUTE, moveId = "cut", isGatherRequest = true, name = name)
            }
        }

        officialMove(line)?.let { id ->
            if (!lowVoice) return ParsedOrder(Intent.EXECUTE, moveId = id, name = name)
            return ParsedOrder(
                intent = Intent.ASK,
                moveId = id,
                needsConfirmation = true,
                reasonKey = "msg.companions.ask.confirm_move",
                reasonMoveId = id,
                name = name,
            )
        }

        if (line.contains("golpe de fogo") || line.startsWith("ataca ") || line.startsWith("ataque ") ||
            line.startsWith("usa fogo") || line.startsWith("use fogo") || line.endsWith(" nele") ||
            line.endsWith(" nela") || (line.startsWith("solta ") && line.contains("fogo")) ||
            (line.startsWith("atira ") && !line.contains("chamas"))
        ) {
            return ParsedOrder(
                intent = Intent.ASK,
                needsConfirmation = true,
                reasonKey = "msg.companions.ask.which_target_move",
            )
        }

        // Catch remaining ambiguous wood/fire chatter safely without acting.
        if (ambiguous.matches(line) && (line.contains("fogo") || line.contains("um deles") || line.contains("o outro") || line.contains("esquerda") || line.contains("direita"))) {
            return ParsedOrder(
                intent = Intent.ASK,
                needsConfirmation = true,
                reasonKey = "msg.companions.ask.ambiguous",
            )
        }

        return ParsedOrder(Intent.IGNORE)
    }

    fun isName(called: String, name: String?) = name != null && normal(name) == normal(called)

    /** Convenience wrapper returning the bare [Intent] for simple tests. */
    fun parse(text: String, names: Collection<String> = emptyList()): Intent =
        parseOrder(text, names).intent
}
