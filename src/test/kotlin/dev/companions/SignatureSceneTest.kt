package dev.companions

import com.google.gson.JsonParser
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

class SignatureSceneTest {
    /** The last page of an Ogg file counts the samples of the whole. */
    private fun samples(ogg: ByteArray): Long {
        val page = (ogg.size - 14 downTo 0).first { String(ogg, it, 4, Charsets.ISO_8859_1) == "OggS" }
        return ByteBuffer.wrap(ogg, page + 6, 8).order(ByteOrder.LITTLE_ENDIAN).long
    }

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
            // The recording that leads up to the hit ends exactly at it.
            val lead = checkNotNull(javaClass.getResource("/assets/companions/sounds/scene/${species}_prep.ogg")).readBytes()
            assertEquals(hit / 20.0, samples(lead) / 44100.0, 0.02, species)
            checkNotNull(javaClass.getResource("/assets/companions/sounds/scene/${species}_hit.ogg"))
        }
    }
}
