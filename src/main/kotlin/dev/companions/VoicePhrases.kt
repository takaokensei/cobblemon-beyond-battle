package dev.companions

import dev.companions.action.OfficialMoveCatalog

/** What the recognizer listens for. A closed list makes a small offline model accurate enough for orders. */
object VoicePhrases {
    /** The model does not know these words, but it knows their parts. */
    private val parts = mapOf(
        "superpresa" to "super presa", "hiperpresa" to "hiper presa", "megadreno" to "mega dreno",
        "gigadreno" to "giga dreno", "rosnadura" to "rosna dura",
    )

    /** Not in the model at all. These moves need text or the wheel. */
    private val unknown = listOf("shuriken", "estilingada", "cinese")

    /** Tried again alone when nothing matched, because very short words get lost in the long list. */
    val short: List<String> = listOf(
        "vem", "vem aqui", "fica", "fica aqui", "segue", "me segue", "busca", "busca aqui", "busca os itens",
        "pega os itens", "traz os itens", "busca itens", "pega itens", "traz itens", "trabalha", "trabalha aqui", "para", "pare", "cancela", "espera", "sim", "confirma", "não",
    )

    private val stones = listOf("pedra", "pedras", "a pedra", "essa pedra", "essa rocha")
    private val minerals = stones + listOf("minério", "esse minério", "carvão", "ferro", "cobre", "ouro", "diamante", "esmeralda", "lápis")

    /** What people say without thinking about commands. The recognizer mixes these words freely. */
    private val everyday: List<String> = buildList {
        val ends = listOf("", "pra mim", "aqui", "ali", "aí", "por favor", "agora")
        fun all(verbs: String, things: List<String>) {
            for (verb in verbs.split(' ')) for (thing in things) for (end in ends) add("$verb $thing $end".trim().replace("  ", " "))
        }
        all("pega pegue busca busque traz traga", listOf("madeira", "os itens", "itens", "isso", "essas coisas", "essa carne"))
        all("corta corte derruba", listOf("a árvore", "essa árvore", "aquela árvore", "madeira"))
        all("minerar mineira minério quebra quebre", minerals)
        all("pega pegue busca traz", minerals.filter { it !in stones } + listOf("pedra", "pedras"))
        all("minerar mineira", listOf(""))
        all("assa cozinha", listOf("a carne", "essa carne", "isso"))
        all("acende", listOf("a fogueira", "essa fogueira", "o forno"))
        all("colhe colha", listOf("o trigo", "a plantação", "tudo"))
        all("ataca", listOf("", "o zumbi", "esse zumbi", "aquele zumbi", "o monstro", "o esqueleto", "a aranha", "ele"))
        for (line in listOf("me defende", "me protege", "não me defende", "para de me defender")) add(line)
        for (line in listOf("cava tesouro", "procura tesouro", "busca tesouro", "cava aqui", "procura um tesouro", "cava um tesouro")) add(line)
        all("vem venha fica fique segue siga trabalha", listOf(""))
        for (line in listOf("vem cá", "vem pra cá", "me acompanha", "não", "não corta", "não pega", "para com isso", "para agora", "mergulha", "mergulha comigo")) add(line)
    }

    val all: List<String> = buildList {
        addAll(short)
        val moves = OfficialMoveCatalog.names.values.map { spoken(it.last()) }.filter { name -> unknown.none { it in name } } + "lança chamas"
        for (move in moves) for (verb in listOf("usa", "solta", "manda", "não usa")) add("$verb $move")
        for (verb in listOf("corta", "não corta")) for (what in listOf("a árvore", "madeira")) add("$verb $what")
        add("liga o trabalho")
        add("desliga o trabalho")
        addAll(everyday)
        add("aqui")
        add("ali")
    }.distinct()

    /**
     * Known Portuguese word sequences that vosk-model-small-pt-0.3 hears for each species.
     * Every word was verified in-vocabulary against the pinned model (zero ignored words).
     */
    val soundAlikes: Map<String, List<String>> = mapOf(
        "charizard" to listOf("charles arte", "chá risada"),
        "charmeleon" to listOf("chá milhão", "charme leão"),
        "charmander" to listOf("chamam de", "já mandei"),
        "squirtle" to listOf("escrito", "esquilo teu", "esquilo"),
        "blastoise" to listOf("gás dois", "paz dois"),
        "bulbasaur" to listOf("boba são", "bom basal", "basal"),
        "ivysaur" to listOf("iva são"),
        "venusaur" to listOf("vênus ouro", "pelo salão"),
        "pikachu" to listOf("pique show", "fica show"),
        "raichu" to listOf("raio show", "rei show"),
        "eevee" to listOf("e vi", "e vê"),
        "vaporeon" to listOf("vapor eu", "vapor não"),
        "jolteon" to listOf("junta um", "de hotel"),
        "flareon" to listOf("fora um", "flor e um"),
        "espeon" to listOf("espia um"),
        "umbreon" to listOf("umbra um", "um bilhão"),
        "glaceon" to listOf("classe um", "gelo um"),
        "leafeon" to listOf("life um", "livre um"),
        "sylveon" to listOf("silva um", "civil um"),
        "machamp" to listOf("mas sempre", "mais xampu"),
        "machoke" to listOf("mais choque", "machuque"),
        "machop" to listOf("mas só"),
        "gengar" to listOf("já enviar", "quem dar"),
        "lucario" to listOf("no carinho", "o caro"),
        "geodude" to listOf("juventude", "jeito de"),
        "golem" to listOf("bola em", "gol em"),
        "sandslash" to listOf("santo flash", "sente flash"),
        "dragonite" to listOf("dágua net", "draga noite"),
        "lapras" to listOf("lá pras"),
        "snorlax" to listOf("nó relax", "só relax", "relax"),
        "gyarados" to listOf("garantidos"),
        "arcanine" to listOf("arca nove"),
        "mewtwo" to listOf("mil tu", "meu tu"),
        "alakazam" to listOf("ala casar", "a casa"),
        "greninja" to listOf("grande ninja", "creme ninja"),
        "metagross" to listOf("metal grosso"),
    )

    private val shortNamedCommands: List<String> = listOf(
        "vem", "vem aqui", "vem cá", "fica", "fica aqui", "segue", "me segue",
        "busca", "busca os itens", "trabalha", "para", "pare", "cancela",
    )

    // Note: "minera"/"minere" are missing from vosk-model-small-pt-0.3; use its known forms instead.
    private val namedCommands: List<String> = shortNamedCommands + listOf(
        "pega os itens", "traz os itens",
        "minério pedra", "mineira pedra", "quebra pedra", "quebra essa pedra",
        "pega madeira", "corta a árvore", "corta madeira",
        "usa lança chamas", "usa choque do trovão", "usa jato de água", "usa ataque rápido",
    )

    private fun key(species: String) = species.lowercase().trim()

    /** Extra grammar phrases only for the partners that are currently out, keeping the list short. */
    @JvmOverloads
    fun forPartners(species: Collection<String>, moves: Collection<String> = emptyList(), lang: String = "pt"): List<String> {
        if (species.isEmpty()) return emptyList()
        if (lang == "en") return englishForPartners(species, moves)
        val extraMoves = moves.mapNotNull { id ->
            if (id == "flamethrower") "usa lança chamas"
            else OfficialMoveCatalog.names[id]?.last()?.let(::spoken)?.takeIf { name -> unknown.none { it in name } }?.let { "usa $it" }
        }.distinct()
        val commands = (namedCommands + extraMoves).distinct()
        return buildList {
            for (sp in species.map(::key).distinct()) {
                for (heard in soundAlikes[sp].orEmpty()) {
                    for (cmd in commands) add("$heard $cmd")
                }
            }
        }.distinct()
    }

    /** Short named orders for the retry grammar when nothing matched in the full list. */
    @JvmOverloads
    fun shortForPartners(species: Collection<String>, lang: String = "pt"): List<String> {
        if (lang == "en") return englishShortForPartners(species)
        return buildList {
            for (sp in species.map(::key).distinct()) {
                for (heard in soundAlikes[sp].orEmpty()) {
                    for (cmd in shortNamedCommands) add("$heard $cmd")
                }
            }
        }.distinct()
    }

    private fun plain(s: String): String =
        java.text.Normalizer.normalize(s.lowercase().trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")

    /**
     * Rewrites a leading sound-alike back to the matching active species name.
     * Requires a trailing command word so standalone sound-alikes stay plain text.
     */
    @JvmOverloads
    fun resolveHeard(text: String, activeSpecies: Collection<String>, lang: String = "pt"): String {
        val line = text.trim()
        if (line.isEmpty() || activeSpecies.isEmpty() || lang == "en") return line
        val tokens = line.split(Regex("\\s+"))
        val plainTokens = tokens.map(::plain)
        val candidates = buildList {
            for (sp in activeSpecies.map(::key).distinct()) {
                for (heard in soundAlikes[sp].orEmpty()) add(heard.split(' ').map(::plain) to sp)
            }
        }.sortedByDescending { it.first.size }
        for ((heard, sp) in candidates) {
            if (plainTokens.size > heard.size && plainTokens.subList(0, heard.size) == heard) {
                return "$sp ${tokens.drop(heard.size).joinToString(" ")}"
            }
        }
        return line
    }

    /** The spelling in the Portuguese model's vocabulary: lowercase, without hyphens or elisions. */
    fun spoken(name: String): String {
        val plain = name.lowercase().replace('-', ' ').replace('’', '\'').replace("d'á", "de á").replace("'", "")
        return parts[plain] ?: plain
    }

    // ---- English closed phrase list (vosk-model-small-en-us-0.15) ----

    /** The English model does not know `psybeam`, but it knows `psy` and `beam`. */
    private val englishParts = mapOf("psybeam" to "psy beam")

    /** Not in `vosk-model-small-en-us-0.15` at all. These moves need text or the wheel. */
    private val englishUnknown = listOf("kinesis", "leafage", "shuriken")

    /** Only these species names exist directly in `vosk-model-small-en-us-0.15`. */
    private val englishSpeciesInVocab = setOf("pikachu", "golem")

    /** Tried again alone when nothing matched, because very short words get lost in the long list. */
    val englishShort: List<String> = listOf(
        "come", "come here", "stay", "stay here", "follow", "follow me",
        "fetch", "fetch items", "fetch the items", "pick up items", "pick up the items",
        "work", "work here", "help", "help here", "mine", "mine here",
        "stop", "cancel", "halt", "wait", "yes", "confirm", "no",
    )

    private val englishMoveVerbs = listOf("use", "cast", "launch", "fire", "don't use", "do not use")

    private val englishEveryday: List<String> = buildList {
        // Partner movement & fetch variations matching Orders.englishOrders.
        addAll(
            listOf(
                "come over", "come over here", "come back", "come to me", "come back to me", "return to me",
                "stay there", "stay put", "hold position", "wait here", "wait there",
                "follow along", "come with me", "stick with me",
                "fetch here", "fetch it", "pick up", "pick it up", "pick that up", "pick them up",
                "get the items", "bring the items", "bring back the items", "get the loot", "get the drops",
                "fetch the items for me", "get me the items", "bring me the items", "pick up those items", "pick up these items",
                "fetch some items", "fetch all items", "collect the items", "collect the loot",
            ),
        )
        // Combat, guard & field work matching Orders.englishOrders.
        addAll(
            listOf(
                "attack", "attack it", "attack that", "attack the zombie", "attack that zombie",
                "attack the monster", "attack the skeleton", "attack the spider", "attack the target",
                "hit that", "fight that", "don't attack", "do not attack",
                "work there", "work on this", "work on that",
                "cook the meat", "cook the food", "light the campfire", "light the furnace",
                "harvest the wheat", "harvest the crops", "plant the wheat", "water the crops", "water the soil",
                "power the bulb",
                "help me", "help me here", "keep helping", "keep helping here",
                "farm here", "farm this field", "tend the field", "tend the crops",
                "turn on work", "turn off work", "turn on field work", "turn off field work",
                "work on", "work off", "field work on", "field work off",
                "guard", "guard me", "protect me", "defend me", "guard on", "guard off", "disable guard",
                "stop guarding", "stop guarding me", "stop protecting", "stop protecting me",
                "stop defending", "stop defending me",
                "don't guard", "don't guard me", "don't protect me", "don't defend me",
                "do not guard me", "do not protect me", "do not defend me",
                "stop now", "go ahead", "do it", "no thanks", "decline",
                "dig", "dig here", "dig for treasure", "find treasure", "search for treasure", "look for treasure",
                "don't chop that tree", "don't cut that tree", "don't mine that", "do not mine",
                "dive", "swim with me", "escort my swim", "lead my dive",
            ),
        )
        // Wood cutting matching Orders.englishGather.
        val woodTargets = listOf("wood", "some wood", "tree", "the tree", "this tree", "that tree", "logs")
        for (verb in listOf("chop", "chop down", "cut", "cut down", "get", "fetch", "bring")) {
            for (target in woodTargets) add("$verb $target")
        }
        // Mining / gathering matching Orders.englishGather.
        val mineItems = listOf(
            "stone", "rock", "cobblestone", "ore", "coal", "iron", "copper",
            "gold", "redstone", "lapis", "lapis lazuli", "diamond", "emerald",
        )
        for (verb in listOf("mine", "get", "dig up", "fetch", "bring", "collect")) {
            for (item in mineItems) {
                add("$verb $item")
                add("$verb some $item")
            }
        }
        for (item in listOf("iron", "coal", "copper", "gold", "diamond", "emerald", "redstone")) {
            add("mine $item ore")
            add("get $item ore")
        }
    }

    val englishAll: List<String> = buildList {
        addAll(englishShort)
        val moves = (OfficialMoveCatalog.names.values.map { spokenEnglish(it[1]) }
            .filter { name -> englishUnknown.none { it in name } } + listOf("flamethrower", "flame thrower", "cut"))
            .distinct()
        for (move in moves) for (verb in englishMoveVerbs) add("$verb $move")
        addAll(englishEveryday)
    }.distinct()

    private val englishShortNamedCommands: List<String> = listOf(
        "come", "come here", "stay", "stay here", "follow", "follow me",
        "fetch", "fetch the items", "work", "stop", "cancel",
    )

    private val englishNamedCommands: List<String> = englishShortNamedCommands + listOf(
        "pick up the items", "chop that tree", "get wood", "mine stone", "mine ore",
        "use flamethrower", "use thunderbolt", "use water gun", "use quick attack",
    )

    private fun englishForPartners(species: Collection<String>, moves: Collection<String>): List<String> {
        val active = species.map(::key).filter { it in englishSpeciesInVocab }.distinct()
        if (active.isEmpty()) return emptyList()
        val extraMoves = moves.mapNotNull { id ->
            if (id == "flamethrower") "use flamethrower"
            else OfficialMoveCatalog.names[id]?.get(1)?.let(::spokenEnglish)
                ?.takeIf { name -> englishUnknown.none { it in name } }
                ?.let { "use $it" }
        }.distinct()
        val commands = (englishNamedCommands + extraMoves).distinct()
        return buildList {
            for (sp in active) for (cmd in commands) add("$sp $cmd")
        }.distinct()
    }

    private fun englishShortForPartners(species: Collection<String>): List<String> {
        val active = species.map(::key).filter { it in englishSpeciesInVocab }.distinct()
        if (active.isEmpty()) return emptyList()
        return buildList {
            for (sp in active) for (cmd in englishShortNamedCommands) add("$sp $cmd")
        }.distinct()
    }

    /** Full phrase list for [lang] (`"en"` or `"pt"`). */
    fun allFor(lang: String): List<String> = if (lang == "en") englishAll else all

    /** Short retry phrase list for [lang] (`"en"` or `"pt"`). */
    fun shortFor(lang: String): List<String> = if (lang == "en") englishShort else short

    /** The spelling in the English model's vocabulary: lowercase, without hyphens or apostrophes. */
    fun spokenEnglish(name: String): String {
        val plain = name.lowercase().replace('-', ' ').replace('’', '\'').replace("'", "")
        return englishParts[plain] ?: plain
    }
}
