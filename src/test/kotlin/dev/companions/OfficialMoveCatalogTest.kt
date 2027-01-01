package dev.companions

import dev.companions.action.OfficialMoveCatalog
import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile
import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OfficialMoveCatalogTest {
    private val addedShowcaseMoves = listOf(
        "amnesia", "cottonguard", "doubleteam", "haze", "kinesis",
        "lightscreen", "mist", "mudsport", "nastyplot", "powder", "protect",
        "ragepowder", "reflect", "scaryface", "swordsdance",
        "watersport", "withdraw",
    )

    @Test
    fun `all official catalog moves have unique ids, bilingual names, and pinned action effects`() {
        val ids = OfficialMoveCatalog.specs.map { it.id }
        assertEquals(ids.size, ids.toSet().size, "Duplicate move IDs in OfficialMoveCatalog")
        for (move in addedShowcaseMoves) {
            assertTrue(move in ids, "Missing showcase move '$move'")
        }
        val jarPath = Path("local/cobblemon.jar")
        assertTrue(jarPath.toFile().exists(), "Expected pinned local/cobblemon.jar")
        ZipFile(jarPath.toFile()).use { zip ->
            val entries = zip.entries().asSequence().map { it.name }.toSet()
            val particleByName = entries
                .filter { it.endsWith(".particle.json") }
                .associateBy { it.substringAfterLast('/').removeSuffix(".particle.json") }
            val animGroups = entries
                .filter { it.startsWith("assets/cobblemon/bedrock/generic/animations/") && it.endsWith(".animation.json") }
                .map { it.substringAfterLast('/').removeSuffix(".animation.json") }
                .toSet()
            val effectPattern = Regex("cobblemon:([a-z0-9_]+)")
            val statefulPattern = Regex("bedrock_stateful\\('([^']+)'")
            for (spec in OfficialMoveCatalog.specs) {
                val aePath = "data/cobblemon/action_effects/moves/${spec.id}.json"
                val own = javaClass.getResource("/data/companions/action_effects/${spec.id}.json") != null
                assertTrue(aePath in entries || own, "Missing Cobblemon action effect for '${spec.id}'")
                val names = OfficialMoveCatalog.names[spec.id]
                assertTrue(names != null && names.size == 3 && names.all { it.isNotBlank() }, "Invalid names for '${spec.id}'")
                if (spec.id in addedShowcaseMoves) {
                    val aeText = zip.getInputStream(zip.getEntry(aePath)).use {
                        it.readBytes().toString(StandardCharsets.UTF_8)
                    }
                    for (match in effectPattern.findAll(aeText)) {
                        val eff = match.groupValues[1]
                        val particlePath = particleByName[eff]
                        assertTrue(particlePath != null, "Missing particle '$eff' referenced by '${spec.id}'")
                        val pText = zip.getInputStream(zip.getEntry(particlePath)).use {
                            it.readBytes().toString(StandardCharsets.UTF_8)
                        }
                        assertTrue("math.random()" !in pText, "Crashing 0-arg math.random() in particle '$eff' (move '${spec.id}')")
                    }
                    for (match in statefulPattern.findAll(aeText)) {
                        val group = match.groupValues[1]
                        assertTrue(group in animGroups, "Missing generic animation group '$group' referenced by '${spec.id}'")
                    }
                }
            }
        }
    }
}
