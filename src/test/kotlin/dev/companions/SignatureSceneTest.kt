package dev.companions

import com.google.gson.JsonParser
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

class SignatureSceneTest {
    @Test fun `the partner is busy for as long as the clip lasts`() {
        val file = javaClass.getResourceAsStream("/assets/companions/bedrock/animations/companions_lucario.animation.json")!!
        val clip = JsonParser.parseReader(file.reader()).asJsonObject.getAsJsonObject("animations")
            .getAsJsonObject("animation.companions_lucario.aurasphere")
        assertEquals(SignatureScene.ticks("lucario", "aurasphere"), (clip["animation_length"].asDouble * 20).roundToInt())
    }

    @Test fun `other partners and moves keep the timing of the effect`() {
        assertEquals(0, SignatureScene.ticks("blastoise", "aurasphere"))
        assertEquals(0, SignatureScene.ticks("lucario", "closecombat"))
    }

    @Test
    fun `every scene is as long as its clip and lands its hit before the end`() {
        val hits = mapOf(("gengar" to "shadowball") to 68, ("mewtwo" to "psychic") to 72, ("dragonite" to "dracometeor") to 78, ("articuno" to "blizzard") to 76)
        for ((scene, hit) in hits) {
            val (species, move) = scene
            val file = checkNotNull(javaClass.getResource("/assets/companions/bedrock/animations/companions_$species.animation.json")).readText()
            val clip = JsonParser.parseString(file).asJsonObject.getAsJsonObject("animations").getAsJsonObject("animation.companions_$species.$move")
            assertEquals(SignatureScene.ticks(species, move), (clip["animation_length"].asDouble * 20).roundToInt(), species)
            // The steps before the first one on the target add up to the tick the shader waits for.
            val steps = JsonParser.parseString(checkNotNull(javaClass.getResource("/data/companions/action_effects/${move}_$species.json")).readText())
                .asJsonObject.getAsJsonArray("timeline").map { it.asJsonObject }
            val before = steps.takeWhile { "is_user == false" !in (it["entityCondition"]?.asString ?: "") }
            val seconds = before.sumOf { (it["pause"] ?: it["delay"])?.asDouble ?: 0.0 }
            assertEquals(hit, (seconds * 20).roundToInt(), species)
        }
    }
}
