package dev.companions

import com.google.gson.JsonParser
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SignatureSceneTest {
    @Test fun `the partner is busy for as long as the clip lasts`() {
        val scene = assertNotNull(SignatureScene.of("garchomp", "dragonclaw"))
        val file = javaClass.getResourceAsStream("/assets/companions/bedrock/animations/companions_garchomp.animation.json")!!
        val clip = JsonParser.parseReader(file.reader()).asJsonObject.getAsJsonObject("animations")
            .getAsJsonObject("animation.companions_garchomp.dragonclaw")
        assertEquals(scene.ticks, (clip["animation_length"].asDouble * 20).roundToInt())
    }

    @Test fun `other partners keep the plain lunge`() {
        assertNull(SignatureScene.of("haxorus", "dragonclaw"))
        assertNull(SignatureScene.of("garchomp", "slash"))
    }
}
