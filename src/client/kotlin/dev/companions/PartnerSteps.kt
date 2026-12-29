package dev.companions

/** Small pitch and weight shifts make body shape audible without adding audio assets. */
internal object PartnerSteps {
    internal enum class Body(val pitch: Float, val volume: Float) {
        PAW(1.28f, 0.82f),
        CLAW(1.12f, 0.96f),
        HOOF(0.82f, 1.12f),
        STONE(0.62f, 1.18f),
    }

    private val hooved = setOf(
        "ponyta", "rapidash", "blitzle", "zebstrika", "deerling", "sawsbuck", "stantler", "wyrdeer",
        "skiddo", "gogoat", "mudbray", "mudsdale", "keldeo", "glastrier", "spectrier",
    )
    private val clawed = setOf(
        "meowth", "persian", "growlithe", "arcanine", "vulpix", "ninetales", "eevee", "vaporeon",
        "jolteon", "flareon", "espeon", "umbreon", "leafeon", "glaceon", "sylveon", "lucario",
        "riolu", "rockruff", "lycanroc", "yamper", "boltund", "sprigatito", "floragato", "meowscarada",
    )

    fun body(species: String, types: Set<String>, shape: String): Body = when {
        species in hooved -> Body.HOOF
        species in clawed -> Body.CLAW
        "rock" in types || "steel" in types -> Body.STONE
        shape == "biped" -> Body.CLAW
        else -> Body.PAW
    }
}
