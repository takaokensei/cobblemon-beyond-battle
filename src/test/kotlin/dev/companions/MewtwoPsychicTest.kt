package dev.companions

import com.google.gson.JsonParser
import java.util.zip.ZipFile
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MewtwoPsychicTest {
    @Test
    fun mewtwoPsychicClipMatchesRigAndCobblemonSpritesExist() {
        val jarPath = Path("local/cobblemon.jar")
        assertTrue(jarPath.toFile().exists(), "Expected pinned local/cobblemon.jar")

        ZipFile(jarPath.toFile()).use { zip ->
            val geoText = zip.getInputStream(
                zip.getEntry("assets/cobblemon/bedrock/pokemon/models/0150_mewtwo/mewtwo.geo.json"),
            ).reader().use { it.readText() }
            val bones = JsonParser.parseString(geoText).asJsonObject
                .getAsJsonArray("minecraft:geometry")[0].asJsonObject
                .getAsJsonArray("bones")
                .map { it.asJsonObject["name"].asString }
                .toSet()

            val animRes = javaClass.getResource("/assets/companions/bedrock/animations/companions_mewtwo.animation.json")
            assertNotNull(animRes, "Missing companions_mewtwo.animation.json")
            val root = JsonParser.parseString(animRes.readText()).asJsonObject
            assertEquals("1.8.0", root["format_version"].asString)
            val anim = root.getAsJsonObject("animations").getAsJsonObject("animation.companions_mewtwo.psychic")
            assertNotNull(anim, "Missing animation.companions_mewtwo.psychic")
            assertEquals(3.35, anim["animation_length"].asDouble, 0.001)
            assertEquals("companions_mewtwo:animation.companions_mewtwo.psychic", AttackMotion.own("mewtwo", "psychic"))

            val clipBones = anim.getAsJsonObject("bones")
            assertTrue(clipBones.size() >= 35, "Expected articulated Mewtwo rig (got ${clipBones.size()} bones)")
            for (bone in clipBones.keySet()) {
                assertTrue(bone in bones, "Unknown bone '$bone' in Mewtwo Psychic clip")
            }

            // Confirm every Cobblemon sprite strip reused by PsychicWave exists in the pinned jar.
            for (sprite in listOf(
                "assets/cobblemon/textures/particle/generic/psychic/psyring1.png",
                "assets/cobblemon/textures/particle/generic/psychic/psyring2.png",
                "assets/cobblemon/textures/particle/generic/psychic/psyspiral.png",
                "assets/cobblemon/textures/particle/generic/impact/impact_psychic.png",
                "assets/cobblemon/textures/particle/generic/sparkle/glowingsparkle_pink.png",
            )) {
                assertNotNull(zip.getEntry(sprite), "Missing Cobblemon sprite $sprite")
            }
        }
    }
}
