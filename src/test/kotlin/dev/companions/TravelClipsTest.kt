package dev.companions

import com.google.gson.JsonParser
import java.util.zip.ZipFile
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TravelClipsTest {
    @Test
    fun flyerClipsExistAndMatchCobblemonBones() {
        val jarPath = Path("local/cobblemon.jar")
        assertTrue(jarPath.toFile().exists(), "Expected pinned local/cobblemon.jar")

        val flyers = listOf(
            "0018_pidgeot" to "pidgeot",
            "0149_dragonite" to "dragonite",
        )
        val requiredClips = listOf("takeoff", "boost", "landing")

        ZipFile(jarPath.toFile()).use { zip ->
            for ((folder, species) in flyers) {
                val geoPath = "assets/cobblemon/bedrock/pokemon/models/$folder/$species.geo.json"
                val geoText = zip.getInputStream(zip.getEntry(geoPath)).reader().use { it.readText() }
                val bones = JsonParser.parseString(geoText).asJsonObject
                    .getAsJsonArray("minecraft:geometry")[0].asJsonObject
                    .getAsJsonArray("bones")
                    .map { it.asJsonObject["name"].asString }
                    .toSet()

                val animRes = javaClass.getResource("/assets/companions/bedrock/animations/companions_$species.animation.json")
                assertNotNull(animRes, "Missing companions_$species.animation.json")
                val root = JsonParser.parseString(animRes.readText()).asJsonObject
                assertEquals("1.8.0", root["format_version"].asString)
                val animations = root.getAsJsonObject("animations")

                for (clip in requiredClips) {
                    val key = "animation.companions_$species.$clip"
                    assertTrue(key in animations.keySet(), "Missing clip $key")
                    val anim = animations.getAsJsonObject(key)
                    assertTrue(anim["animation_length"].asDouble > 0.0, "Non-positive length in $key")
                    val clipBones = anim.getAsJsonObject("bones")
                    assertTrue(clipBones.size() > 0, "Empty bones in $key")
                    for (bone in clipBones.keySet()) {
                        assertTrue(bone in bones, "Unknown bone '$bone' in $key for $species")
                    }
                }
            }
        }
    }
}
