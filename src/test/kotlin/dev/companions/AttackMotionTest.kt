package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AttackMotionTest {
    @Test fun preservesMoveAndPosePriorityWithoutEditingTheTemplate() {
        val names = linkedSetOf("watergun", "spray", "beam", "special")
        val result = AttackMotion.candidates(names, "squirtle", false).toList()
        assertEquals(listOf("watergun", "spray", "beam", "special"), result.take(4))
        assertEquals(4, names.size)
        assertTrue(result.indexOf("squirtle:animation.squirtle.special") in 4 until result.indexOf("cry"))
        assertTrue(result.indexOf("battle_cry") in result.indexOf("cry") until result.lastIndex)
    }

    @Test fun ourOwnClipComesFirstAndOnlyForItsMove() {
        for (species in listOf("pikachu", "zapdos")) {
            val names = AttackMotion.candidates(setOf("thunderbolt", "special"), species, false, "thunderbolt")
            assertEquals("companions_$species:animation.companions_$species.thunderbolt", names.first())
            // Thunder is the same strike, so it shares the clip. The weaker shock does not.
            assertEquals(names.first(), AttackMotion.candidates(setOf("special"), species, false, "thunder").first())
            assertEquals("special", AttackMotion.candidates(setOf("special"), species, false, "thundershock").first())
        }
        assertEquals("special", AttackMotion.candidates(setOf("special"), "dedenne", false, "thunderbolt").first())
    }

    @Test fun eachBodyHasTwoShippedFallbacks() {
        val path = "/assets/companions/bedrock/animations/companions_body.animation.json"
        val clips = checkNotNull(javaClass.getResourceAsStream(path)).bufferedReader().use { it.readText() }
        val bodies = mapOf("scraggy" to "biped", "shinx" to "quadruped", "mothim" to "flying",
            "solosis" to "floating", "huntail" to "serpentine", "unknown" to "biped")
        for ((species, shape) in bodies) for (contact in listOf(false, true)) {
            val names = AttackMotion.candidates(emptySet(), species, contact)
            val style = if (contact) "contact" else "ranged"
            val key = "animation.companions_body.${shape}_$style"
            assertEquals("companions_body:$key", names.last())
            assertTrue("\"$key\"" in clips)
        }
    }
}
