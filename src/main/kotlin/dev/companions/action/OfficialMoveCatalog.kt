package dev.companions.action

/**
 * Moves whose official Cobblemon action effect works outside battle, as `id|English|Portuguese`.
 * The names are Cobblemon's own. Includes self-casting status and showcase moves whose effects play
 * on the partner itself. Flamethrower keeps the custom version from [MoveCatalog]. Timing comes from
 * the loaded effect, see `OfficialEffect`.
 */
object OfficialMoveCatalog {
    private const val RANGED = """
        absorb|Absorb|Absorção
        acid|Acid|Ácido
        acidspray|Acid Spray|Spray Ácido
        amnesia|Amnesia|Amnésia
        aurasphere|Aura Sphere|Esfera de Aura
        aurorabeam|Aurora Beam|Raio Aurora
        blizzard|Blizzard|Nevasca
        bubble|Bubble|Bolha
        bubblebeam|Bubble Beam|Jato de Bolhas
        bulldoze|Bulldoze|Tremor
        confusion|Confusion|Confusão
        cottonguard|Cotton Guard|Proteção de Algodão
        disarmingvoice|Disarming Voice|Voz Desarmante
        doubleteam|Double Team|Multiplicar
        dracometeor|Draco Meteor|Meteoro do Dragão
        dragonbreath|Dragon Breath|Sopro do Dragão
        dragonrage|Dragon Rage|Ira do Dragão
        eggbomb|Egg Bomb|Ovo Bomba
        ember|Ember|Brasa
        eruption|Eruption|Erupção
        fairywind|Fairy Wind|Vento de Fada
        fireblast|Fire Blast|Rajada de Fogo
        firespin|Fire Spin|Chama Furacão
        flameburst|Flame Burst|Rajada de Chamas
        frostbreath|Frost Breath|Respiração de Gelo
        gigadrain|Giga Drain|Gigadreno
        growl|Growl|Rosnadura
        gust|Gust|Lufada de Vento
        haze|Haze|Nevoeiro
        hiddenpower|Hidden Power|Poder Oculto
        hydropump|Hydro Pump|Jato d'Água
        hypnosis|Hypnosis|Hipnose
        icebeam|Ice Beam|Raio Congelante
        iceshard|Ice Shard|Caco de Gelo
        icywind|Icy Wind|Vento Congelante
        infestation|Infestation|Infestação
        kinesis|Kinesis|Cinese
        lavaplume|Lava Plume|Chuva de Lava
        leafage|Leafage|Folhagem
        leafstorm|Leaf Storm|Tempestade de Folhas
        leechseed|Leech Seed|Semente Sanguessuga
        leer|Leer|Encarar
        lightscreen|Light Screen|Tela de Luz
        magicalleaf|Magical Leaf|Folha Mágica
        megadrain|Mega Drain|Megadreno
        mist|Mist|Névoa
        mudbomb|Mud Bomb|Bomba de Lama
        mudsport|Mud Sport|Campo de Lama
        mysticalfire|Mystical Fire|Fogo Místico
        nastyplot|Nasty Plot|Trama Maldosa
        nightshade|Night Shade|Sombra Noturna
        poisongas|Poison Gas|Gás Venenoso
        poisonpowder|Poison Powder|Pó Venenoso
        powder|Powder|Pólvora Explosiva
        powdersnow|Powder Snow|Neve em Pó
        present|Present|Presente
        protect|Protect|Proteção
        psybeam|Psybeam|Raio Psíquico
        psychic|Psychic|Psíquico
        pyroball|Pyro Ball|Bola Incendiária
        ragepowder|Rage Powder|Pó de Fúria
        razorleaf|Razor Leaf|Folha Navalha
        reflect|Reflect|Refletir
        rockslide|Rock Slide|Deslize de Pedras
        rockthrow|Rock Throw|Lançamento de Rocha
        sandattack|Sand Attack|Ataque de Areia
        scaryface|Scary Face|Face Assustadora
        seedbomb|Seed Bomb|Bomba de Sementes
        shadowball|Shadow Ball|Bola Sombria
        sing|Sing|Canção
        sleeppowder|Sleep Powder|Pó do Sono
        sludge|Sludge|Lodo
        sludgebomb|Sludge Bomb|Bomba de Lodo
        smokescreen|Smokescreen|Cortina de Fumaça
        sonicboom|Sonic Boom|Explosão Sônica
        spore|Spore|Esporos
        stringshot|String Shot|Estilingada
        stunspore|Stun Spore|Esporos Atordoantes
        supersonic|Supersonic|Supersônico
        swordsdance|Swords Dance|Dança das Espadas
        tailwhip|Tail Whip|Cauda Chicote
        thunder|Thunder|Trovão
        thunderbolt|Thunderbolt|Choque do Trovão
        thundershock|Thunder Shock|Trovoada de Choques
        thunderwave|Thunder Wave|Onda de Trovão
        toxic|Toxic|Tóxico
        watergun|Water Gun|Revólver d'Água
        waterpulse|Water Pulse|Pulso d'Água
        watershuriken|Water Shuriken|Shuriken de Água
        watersport|Water Sport|Esporte Aquático
        willowisp|Will-O-Wisp|Fogo Fátuo
        withdraw|Withdraw|Retirada
    """

    private const val CONTACT = """
        aerialace|Aerial Ace|Ás dos Ares
        bite|Bite|Mordida
        bodyslam|Body Slam|Pancada Corporal
        bulletpunch|Bullet Punch|Soco Projétil
        closecombat|Close Combat|Corpo-a-corpo
        crunch|Crunch|Mastigada
        dragonclaw|Dragon Claw|Garra de Dragão
        drainpunch|Drain Punch|Soco Dreno
        firefang|Fire Fang|Presas de Fogo
        firepunch|Fire Punch|Soco de Fogo
        flamecharge|Flame Charge|Ataque de Chamas
        flamewheel|Flame Wheel|Roda de Fogo
        frustration|Frustration|Frustração
        hornattack|Horn Attack|Ataque de Chifre
        horndrill|Horn Drill|Chifre Broca
        hyperfang|Hyper Fang|Hiperpresa
        icefang|Ice Fang|Presa de Gelo
        icepunch|Ice Punch|Soco de Gelo
        leechlife|Leech Life|Suga-vidas
        lick|Lick|Lambida
        playrough|Play Rough|Jogo Duro
        poisonfang|Poison Fang|Presa Venenosa
        pound|Pound|Pancada
        pursuit|Pursuit|Perseguição
        quickattack|Quick Attack|Ataque Rápido
        return|Return|Retorno
        scratch|Scratch|Arranhão
        seismictoss|Seismic Toss|Arremesso Sísmico
        shadowclaw|Shadow Claw|Garra Sombria
        stomp|Stomp|Pisotear
        suckerpunch|Sucker Punch|Soco Enganador
        superfang|Super Fang|Superpresa
        tackle|Tackle|Investida
        thunderfang|Thunder Fang|Presa Trovejante
        thunderpunch|Thunder Punch|Soco Trovoada
    """

    /** Every spoken or typed name, already normalized by the caller, points to a move id. */
    val names: Map<String, List<String>>
    val specs: List<MoveSpec>

    init {
        val names = linkedMapOf<String, List<String>>()
        fun read(table: String, contact: Boolean) = table.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { row ->
            val (id, english, portuguese) = row.split('|')
            names[id] = listOf(id, english, portuguese)
            spec(id, portuguese, contact)
        }
        specs = read(RANGED, contact = false) + read(CONTACT, contact = true)
        // The wheel and the Portuguese parser share aliases, even for custom moves.
        names["solarbeam"] = listOf("solarbeam", "Solar Beam", "Raio Solar")
        names["surf"] = listOf("surf", "Surf", "Surfe")
        names["waterfall"] = listOf("waterfall", "Waterfall", "Cachoeira")
        names["hyperbeam"] = listOf("hyperbeam", "Hyper Beam", "Hiper Raio")
        this.names = names
    }

    private fun spec(id: String, portuguese: String, contact: Boolean) = MoveSpec(
        id = id,
        displayNamePtBr = portuguese,
        mechanism = if (contact) MoveMechanism.CONTACT else MoveMechanism.PROJECTILE,
        minRange = 0.75,
        maxRange = if (contact) 3.5 else 12.0,
        sustainRange = if (contact) 5.0 else 14.0,
        approachMaxRange = 18.0,
        supportedTargets = setOf(TargetKind.BLOCK, TargetKind.ENTITY),
        allowedGatherKinds = emptySet(),
        allowedBlockTags = emptySet(),
        // Placeholder timing. The server replaces it with the timing of the loaded effect.
        chargeTicks = 20,
        emitTicks = 20,
        contactDelayTicks = 0,
        restTicks = 8,
        cooldownTicks = 30,
        causesFireWhenEnabled = false,
        breaksBlocksWhenEnabled = false,
        cobblemonMoveNames = setOf(id),
        officialEffect = true,
    )
}
