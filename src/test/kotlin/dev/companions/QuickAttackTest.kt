package dev.companions

import com.google.gson.JsonParser
import dev.companions.spectacle.QuickAttackPath
import net.minecraft.world.phys.Vec3
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QuickAttackTest {
    @Test fun threeBanksOneContactAndReturnBeforeThePose() {
        val target = Vec3(0.0, .35, 2.8)
        val path = QuickAttackPath(target, Vec3(.8, 0.0, 0.0))
        assertEquals(Vec3.ZERO, path.at(6.0))
        assertTrue(path.at(11.0).x > 0)
        assertTrue(path.at(16.0).x < 0)
        assertTrue(path.at(21.0).x > 0)
        assertTrue((60 until 270).all { path.at(it / 10.0).z < path.at((it + 1) / 10.0).z })
        assertTrue(target.distanceTo(path.at(27.0)) < 1e-6)
        assertEquals(Vec3.ZERO, path.at(33.0))
        assertEquals(Vec3.ZERO, path.at(39.0))
    }

    @Test fun pinnedTimelineStillMatchesTheStrike() {
        ZipFile("local/cobblemon.jar").use { jar ->
            val entry = jar.getEntry("data/cobblemon/action_effects/moves/quickattack.json")
            val steps = jar.getInputStream(entry).reader().use {
                JsonParser.parseReader(it).asJsonObject.getAsJsonArray("timeline").map { step -> step.asJsonObject }
            }
            val before = steps.takeWhile { it["type"].asString != "sequence" }
            assertTrue(before.any { "q.bedrock_stateful('quickattack', 'actor')" in it.toString() })
            val seconds = before.sumOf { (it["delay"] ?: it["pause"])?.asDouble ?: 0.0 }
            assertEquals(27L, Math.round(seconds * 20))
        }
        val chosen = AttackMotion.candidates(setOf("tackle"), "eevee", true, "quickattack").first()
        assertEquals("companions_eevee:animation.companions_eevee.quickattack", chosen)
        val path = "/assets/companions/bedrock/animations/companions_eevee.animation.json"
        val clips = checkNotNull(javaClass.getResourceAsStream(path)).reader().use {
            JsonParser.parseReader(it).asJsonObject.getAsJsonObject("animations")
        }
        for ((clip, seconds) in mapOf("hold" to 5.6, "release" to .35, "quickattack" to 2.05)) {
            val animation = clips.getAsJsonObject("animation.companions_eevee.$clip")
            assertEquals(seconds, animation["animation_length"].asDouble)
            assertTrue(animation.getAsJsonObject("bones").has("body"))
        }
    }

    @Test fun contactCannotRepeatOrFollowCancellation() {
        for (cancel in listOf(false, true)) {
            val playback = Playback()
            assertFalse(playback.update(Phase.CHARGE, 0, 0, false, false))
            if (cancel) playback.update(Phase.DONE, 0, 12, true, false)
            assertEquals(!cancel, playback.update(Phase.FIRE, 0, 27, false, true))
            assertFalse(playback.update(Phase.FIRE, 1, 28, false, true))
        }
    }
}
