package dev.companions

import com.google.gson.JsonParser
import dev.companions.work.FlightArchetype
import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FlightArchetypeTest {
    @Test
    fun allArchetypeClipsExistAndKeySpeciesClassifyCorrectly() {
        val animRes = javaClass.getResource("/assets/companions/bedrock/animations/companions_flight.animation.json")
        assertNotNull(animRes, "Missing companions_flight.animation.json")
        val root = JsonParser.parseString(animRes.readText()).asJsonObject
        assertEquals("1.8.0", root["format_version"].asString)
        val animations = root.getAsJsonObject("animations")

        for (arch in FlightArchetype.entries) {
            for (phase in listOf("takeoff", "boost", "landing")) {
                val key = "animation.companions_flight.${arch.clipPrefix}_$phase"
                assertTrue(key in animations.keySet(), "Missing clip $key")
                val clip = animations.getAsJsonObject(key)
                assertTrue(clip["animation_length"].asDouble > 0.0, "Non-positive length in $key")
                assertTrue("body" in clip.getAsJsonObject("bones").keySet(), "Missing core body bone in $key")
            }
        }

        // Hero species keep bespoke animation files.
        for (hero in listOf("charizard", "pidgeot", "dragonite", "dragonair")) {
            assertEquals(
                "q.bedrock_stateful('companions_$hero', 'takeoff')",
                FlightArchetype.animationRef(hero, listOf("flying"), "takeoff"),
            )
        }

        // Wingless levitators must never be classified as winged or play wing flaps.
        assertEquals(FlightArchetype.LEVITATE_PSYCHIC, FlightArchetype.of("mew", listOf("psychic")))
        assertEquals(FlightArchetype.LEVITATE_PSYCHIC, FlightArchetype.of("mewtwo", listOf("psychic")))
        assertEquals(FlightArchetype.LEVITATE_GHOST, FlightArchetype.of("haunter", listOf("ghost", "poison")))
        assertEquals(FlightArchetype.LEVITATE_GHOST, FlightArchetype.of("chandelure", listOf("ghost", "fire")))
        assertEquals(FlightArchetype.LEVITATE_TECH, FlightArchetype.of("magnemite", listOf("electric", "steel")))
        assertEquals(FlightArchetype.LEVITATE_FLOAT, FlightArchetype.of("weezing", listOf("poison")))
        assertEquals(FlightArchetype.LEVITATE_FLOAT, FlightArchetype.of("dragonair", listOf("dragon")))
        for (lev in listOf(
            FlightArchetype.LEVITATE_PSYCHIC,
            FlightArchetype.LEVITATE_GHOST,
            FlightArchetype.LEVITATE_TECH,
            FlightArchetype.LEVITATE_FLOAT,
        )) {
            assertFalse(lev.isWinged, "$lev must not be winged")
            assertFalse("wing_flap" in lev.soundId.path, "$lev must not use a wing flap sound")
        }

        // Winged species map to the right wing family and material flap sound.
        assertEquals(FlightArchetype.WINGED_BIRD, FlightArchetype.of("noctowl", listOf("normal", "flying")))
        assertEquals(FlightArchetype.WINGED_MEMBRANE, FlightArchetype.of("latias", listOf("dragon", "psychic")))
        assertEquals(FlightArchetype.WINGED_SIMPLE, FlightArchetype.of("butterfree", listOf("bug", "flying")))
        assertEquals("animation.chitin.wing_flap.medium", FlightArchetype.soundOf(FlightArchetype.WINGED_SIMPLE, listOf("bug", "flying")).path)
        assertEquals("animation.steel.wing_flap.medium", FlightArchetype.soundOf(FlightArchetype.WINGED_BIRD, listOf("flying", "steel")).path)
        assertEquals("animation.plumage.wing_flap.medium", FlightArchetype.soundOf(FlightArchetype.WINGED_BIRD, listOf("normal", "flying")).path)
        assertEquals("animation.plumage.wing_flap.small", FlightArchetype.soundOf(FlightArchetype.WINGED_BIRD, listOf("flying"), 0.6).path)
        assertEquals("animation.chitin.wing_flap.large", FlightArchetype.soundOf(FlightArchetype.WINGED_SIMPLE, listOf("bug"), 2.0).path)
        assertEquals("animation.plumage.wing_flap.medium", FlightArchetype.soundOf(FlightArchetype.WINGED_BIRD, listOf("flying"), 2.0).path)
        assertEquals(6, FlightArchetype.soundInterval(FlightArchetype.WINGED_BIRD, 0.6))
        assertEquals(9, FlightArchetype.soundInterval(FlightArchetype.WINGED_BIRD, 1.0))
        assertEquals(12, FlightArchetype.soundInterval(FlightArchetype.WINGED_BIRD, 2.0))
        assertEquals(18, FlightArchetype.soundInterval(FlightArchetype.LEVITATE_PSYCHIC, 2.0))
        assertTrue(FlightArchetype.soundPitch(FlightArchetype.WINGED_BIRD, 0.6) > 1f)
        assertTrue(FlightArchetype.soundPitch(FlightArchetype.WINGED_BIRD, 2.0) < 1f)
    }

    @Test
    fun everyCanFlySpeciesInCobblemonResolvesToValidClipAndSound() {
        val jarPath = Path("local/cobblemon.jar")
        assertTrue(jarPath.toFile().exists(), "Expected pinned local/cobblemon.jar")
        val animations = JsonParser.parseString(
            javaClass.getResource("/assets/companions/bedrock/animations/companions_flight.animation.json")!!.readText(),
        ).asJsonObject.getAsJsonObject("animations")

        ZipFile(jarPath.toFile()).use { zip ->
            val cobblemonSounds = JsonParser.parseString(
                zip.getInputStream(zip.getEntry("assets/cobblemon/sounds.json")).use {
                    it.readBytes().toString(StandardCharsets.UTF_8)
                },
            ).asJsonObject.keySet()

            var count = 0
            for (entry in zip.entries()) {
                val name = entry.name
                if (!name.startsWith("data/cobblemon/species/") || !name.endsWith(".json")) continue
                val data = JsonParser.parseString(
                    zip.getInputStream(entry).use { it.readBytes().toString(StandardCharsets.UTF_8) },
                ).asJsonObject
                val canFly = data.getAsJsonObject("behaviour")
                    ?.getAsJsonObject("moving")
                    ?.getAsJsonObject("fly")
                    ?.get("canFly")?.asBoolean == true
                if (!canFly) continue
                count++
                val sp = name.substringAfterLast('/').removeSuffix(".json")
                val types = listOfNotNull(
                    data.get("primaryType")?.asString,
                    data.get("secondaryType")?.asString,
                )
                val arch = FlightArchetype.of(sp, types)
                val sound = FlightArchetype.soundOf(arch, types)
                if (sound.namespace == "cobblemon") {
                    assertTrue(sound.path in cobblemonSounds, "Missing Cobblemon sound $sound for $sp ($arch)")
                }
                if (sp !in FlightArchetype.BESPOKE) {
                    for (phase in listOf("takeoff", "boost", "landing")) {
                        val key = "animation.companions_flight.${arch.clipPrefix}_$phase"
                        assertTrue(key in animations.keySet(), "Missing clip $key for $sp")
                    }
                }
            }
            assertTrue(count >= 250, "Expected at least 250 canFly species in Cobblemon 1.8.4, got $count")
        }
    }
}
