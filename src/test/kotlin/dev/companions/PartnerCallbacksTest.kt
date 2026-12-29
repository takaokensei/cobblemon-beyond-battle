package dev.companions

import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PartnerCallbacksTest {
    private val expectedCallbacks = listOf(
        "data/cobblemon/callbacks/pokemon_sent_post/companions_send_out.molang",
        "data/cobblemon/callbacks/level_up/companions_level_up.molang",
        "data/cobblemon/callbacks/evolution_completed/companions_evolution.molang",
        "data/cobblemon/callbacks/shoulder_mount/companions_shoulder.molang",
        "data/cobblemon/callbacks/battle_victory/companions_victory.molang",
        "data/cobblemon/callbacks/pokemon_captured/companions_capture.molang",
    )

    @Test
    fun `all callback scripts load cleanly and guard party entities`() {
        val loader = javaClass.classLoader
        for (path in expectedCallbacks) {
            val stream = loader.getResourceAsStream(path)
            assertNotNull(stream, "Missing callback resource: $path")
            val text = stream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
            assertTrue(text.isNotBlank(), "Callback must not be blank: $path")
            assertEquals(text.count { it == '{' }, text.count { it == '}' }, "Unbalanced braces in $path")
            assertEquals(text.count { it == '(' }, text.count { it == ')' }, "Unbalanced parens in $path")
            assertTrue(" + " !in text, "Use q.replace instead of '+' string concat in $path")
        }

        val sendOut = loader.getResourceAsStream(expectedCallbacks[0])!!.use {
            it.readBytes().toString(StandardCharsets.UTF_8)
        }
        assertTrue("q.pokemon.is_in_party" in sendOut, "Send-out must only run for party partners")
        // Common send-out stays subtle: avoid firing impact bursts or duplicating Cobblemon's native shiny_ring sparkles.
        assertTrue("impact_" !in sendOut, "Common send-out must not spam impact bursts")
        assertTrue("shine_sparkle" !in sendOut, "Shiny send-out must not duplicate shiny_ring sparkles")
        assertTrue("q.pokemon.is_shiny" in sendOut, "Send-out must add sparkles for shiny partners")
        assertTrue("cobblemon:protect-sparkle" in sendOut, "Shiny send-out should use protect-sparkle")
        assertTrue("q.pokemon.is_alpha" in sendOut, "Send-out must add sparks for alpha partners")
        assertTrue("play_animation('cry')" !in sendOut, "Send-out must not duplicate Cobblemon's native cry()")
    }

    @Test
    fun `capture cheers only sent-out living party partners`() {
        val capture = javaClass.classLoader.getResourceAsStream(expectedCallbacks.last())!!.use {
            it.readBytes().toString(StandardCharsets.UTF_8)
        }
        assertTrue("t.player != 0 ? for_each(t.mon, t.player.party.pokemon" in capture)
        assertTrue("t.mon.is_in_party && t.mon.current_hp > 0 && t.ent != 0" in capture)
        assertTrue("t.ent.play_animation('cry')" in capture)
        assertTrue("cobblemon:statup_actor" in capture)
        assertTrue("cobblemon:shine_sparkle1" in capture)
    }

    @Test
    fun `all referenced Cobblemon particles exist in pinned jar without shadowing files`() {
        val jarPath = Path("local/cobblemon.jar")
        assertTrue(jarPath.exists(), "Expected pinned local/cobblemon.jar")
        ZipFile(jarPath.toFile()).use { zip ->
            val entries = zip.entries().asSequence().map { it.name }.toSet()
            // Never shadow any existing Cobblemon callback file.
            for (cb in expectedCallbacks) {
                assertTrue(cb !in entries, "Must not overwrite Cobblemon file: $cb")
            }
            val particlesByName = entries
                .filter { it.startsWith("assets/cobblemon/bedrock/particles/") && it.endsWith(".particle.json") }
                .associateBy { it.substringAfterLast('/').removeSuffix(".particle.json") }
            for (effect in listOf(
                "protect-sparkle",
                "shine_sparkle1",
                "shine_sparkle2",
                "alphaboost_actorsparks",
                "alphaboost_actorburst",
                "statup_actor",
            )) {
                val entry = particlesByName[effect]
                assertNotNull(entry, "Missing Cobblemon particle '$effect'")
                val body = zip.getInputStream(zip.getEntry(entry)).use {
                    it.readBytes().toString(StandardCharsets.UTF_8)
                }
                // Cobblemon 1.8.4 crashes Snowstorm on zero-arg math.random() (seen with heal_sparkles).
                assertTrue("math.random()" !in body, "Cobblemon particle '$effect' contains crashing math.random()")
            }
        }
    }
}
