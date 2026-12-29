package dev.companions

import dev.companions.action.MoveCatalog
import kotlin.test.*

class SurfTest {
    @Test fun enabledFromWheelAndOrders() {
        val spec = MoveCatalog.SURF
        assertEquals(spec, MoveCatalog.loadResourceOrDefault("surf"))
        assertFalse(spec.officialEffect || spec.breaksBlocksWhenEnabled || spec.causesFireWhenEnabled)
        for (phrase in listOf(WheelMoves.phrase("surf"), "use surf", "usa surfe")) {
            assertEquals("surf", Orders.parseOrder(phrase).moveId, phrase)
        }
        assertNotEquals(Intent.EXECUTE, Orders.parseOrder("do not use surf").intent)
    }

    @Test fun chargeScalesTheFrontWithoutExtendingHitsBehindIt() {
        val levels = listOf(0f, 0.5f, 1f)
        assertTrue(SurfProfile.height(0f) < 0.6)
        assertTrue(SurfProfile.height(1f) > 2)
        for ((a, b) in levels.zipWithNext()) {
            assertTrue(SurfProfile.height(a) < SurfProfile.height(b))
            assertTrue(SurfProfile.radius(a) < SurfProfile.radius(b))
        }
        assertFalse(SurfProfile.reaches(0.0, 2.5, 0.6, 0f))
        assertTrue(SurfProfile.reaches(0.0, -2.5, 0.6, 1f))
        assertFalse(SurfProfile.reaches(-1.0, 0.0, 0.6, 1f))
    }

    @Test fun stepsButNoWallsOrCliffs() {
        assertTrue(SurfProfile.stepAllowed(1.0))
        assertTrue(SurfProfile.stepAllowed(-1.0))
        assertFalse(SurfProfile.stepAllowed(1.05))
        assertFalse(SurfProfile.stepAllowed(-3.0))
    }

    @Test fun bodiesReturnToIdleAtTheEndOfTheCast() {
        for (species in listOf("lapras", "blastoise")) {
            val group = "companions_$species"
            val path = "/assets/companions/bedrock/animations/$group.animation.json"
            val clips = com.google.gson.JsonParser.parseString(javaClass.getResource(path)!!.readText())
                .asJsonObject.getAsJsonObject("animations")
            for (name in listOf("hold", "release", "surf"))
                assertTrue(clips.has("animation.$group.$name"))
            val clip = clips.getAsJsonObject("animation.$group.surf")
            assertEquals(MoveCatalog.SURF.castDurationTicks / 20.0, clip["animation_length"].asDouble)
            for (bone in clip.getAsJsonObject("bones").entrySet()) {
                val keys = bone.value.asJsonObject.getAsJsonObject("rotation")
                for (stamp in listOf("0.0", "2.0")) assertTrue(keys[stamp].asJsonArray.all { it.asDouble == 0.0 })
            }
        }
    }
}
