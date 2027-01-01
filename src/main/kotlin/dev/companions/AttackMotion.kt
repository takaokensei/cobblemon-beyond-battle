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

    // All of them close the jaws 1.05 s after the order. Leech Life is later, so it is not here.
    private val bites = setOf("bite", "crunch", "firefang", "icefang", "thunderfang", "poisonfang", "hyperfang", "superfang")
    private val biters by lazy {
        val path = "/assets/companions/bedrock/animations/companions_bite.animation.json"
        checkNotNull(AttackMotion::class.java.getResourceAsStream(path)).reader().use {
            JsonParser.parseReader(it).asJsonObject.getAsJsonObject("animations").keySet().toSet()
        }
    }

    /** One bite fitted to each body by `tools/blender/retarget/bite.py`. */
    private fun shared(species: String, move: String): String? =
        "animation.companions_bite.$species".takeIf { move in bites && it in biters }?.let { "companions_bite:$it" }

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
        for (name in (attacks.intersect(categories) + categories + cries)) {
            // A physical clip made for the species beats ours. A special, a status or a cry does not.
            if (name != "physical") shared(species, move)?.let(::add)
            add(name)
            add("$species:animation.$species.$name")
        }
        val shape = body(species)
        val style = if (contact) "contact" else "ranged"
        add("companions_body:animation.companions_body.${shape}_$style")
    }
}
