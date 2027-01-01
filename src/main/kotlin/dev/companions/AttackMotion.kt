package dev.companions

import com.google.gson.JsonParser
import java.util.concurrent.ConcurrentHashMap

/** Cobblemon resolves the first available name on each viewer's current pose and model. */
object AttackMotion {
    private val shapes = buildMap {
        for (shape in listOf("quadruped", "flying", "floating", "serpentine")) {
            val path = "/data/companions/companions/motion/$shape.txt"
            val names = checkNotNull(AttackMotion::class.java.getResourceAsStream(path)).bufferedReader().use { it.readText() }
            for (name in names.trim().split(Regex("\\s+"))) {
                check(put(name, shape) == null) { "Duplicate attack body for $name" }
            }
        }
    }

    fun body(species: String) = shapes[species] ?: "biped"

    private val made = ConcurrentHashMap<String, Set<String>>()

    /** The clip we made in Blender for this species and move, if there is one. */
    fun own(species: String, move: String): String? {
        val clips = made.getOrPut(species) {
            val path = "/assets/companions/bedrock/animations/companions_$species.animation.json"
            AttackMotion::class.java.getResourceAsStream(path)?.reader()?.use {
                JsonParser.parseReader(it).asJsonObject.getAsJsonObject("animations").keySet().toSet()
            }.orEmpty()
        }
        // Thunder is the same strike with more power, and it is the one a wild Zapdos knows.
        return listOfNotNull(move, "thunderbolt".takeIf { move == "thunder" })
            .map { "animation.companions_$species.$it" }.firstOrNull { it in clips }?.let { "companions_$species:$it" }
    }

    /** The motion fitted to this body for this move, hitting or releasing at the tick of the move. */
    private fun shared(species: String, move: String): String? = SharedMotion.of(move)?.let { it.name(species) }

    /** Overloaded for the Java probe. */
    @JvmOverloads
    fun candidates(original: Set<String>, species: String, contact: Boolean, move: String = ""): Set<String> = buildSet {
        own(species, move)?.let(::add)
        // Keep move-specific choices and category order, even for a physical ranged move.
        val cries = listOf("cry", "battle_cry")
        val categories = if (contact) listOf("physical", "special", "status") else listOf("special", "physical", "status")
        val attacks = original - cries
        addAll(attacks)
        // Some models have the Bedrock clip but no poser alias for it.
        val asked = attacks.intersect(categories)
        val better = asked + if (SharedMotion.of(move)?.kind?.contact == false) "special" else "physical"
        for (name in (asked + categories + cries)) {
            // A clip that the species has for this category beats ours. Another category or a cry does not.
            if (name !in better) shared(species, move)?.let(::add)
            add(name)
            add("$species:animation.$species.$name")
        }
        val shape = body(species)
        val style = if (contact) "contact" else "ranged"
        add("companions_body:animation.companions_body.${shape}_$style")
    }
}
