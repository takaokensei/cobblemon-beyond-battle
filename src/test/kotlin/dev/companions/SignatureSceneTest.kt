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
}
