package dev.companions

import dev.companions.action.MoveCatalog
import java.nio.file.Files
import kotlin.test.*

class ServerSettingsTest {
    @AfterTest
    fun restoreDefaults() {
        ServerSettings.reset()
    }

    @Test
    fun missingFileCreatesDocumentedDefaultAndRoundTripsWithoutWarnings() {
        val dir = Files.createTempDirectory("companions-server-settings")
        try {
            val file = dir.resolve(ServerSettings.FILE_NAME)
            val warnings = mutableListOf<String>()

            val created = ServerSettings.load(file) { warnings += it }
            assertEquals(ServerSettings.Values(), created)
            assertTrue(Files.exists(file), "default config file should be written on first load")
            assertTrue(warnings.isEmpty(), "expected no warnings on default creation, got: $warnings")

            val reloaded = ServerSettings.load(file) { warnings += it }
            assertEquals(created, reloaded)
            assertTrue(warnings.isEmpty(), "expected no warnings on clean reload, got: $warnings")
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun validSettingsOverrideReachCooldownsAndAllowedWork() {
        val warnings = mutableListOf<String>()
        val parsed = ServerSettings.read(
            """
            {
              "reach": {
                "trainerAimBlocks": 8.5,
                "partnerControlBlocks": 12.0
              },
              "cooldowns": {
                "moveScale": 2.0,
                "workScale": 0.5,
                "minTicks": 25
              },
              "work": {
                "allowed": true,
                "disabledTypes": ["CHOP", "Mine", "telekinesis"]
              }
            }
            """.trimIndent(),
            warn = { warnings += it },
        )

        assertTrue(warnings.isEmpty(), "valid config should not warn, got: $warnings")
        assertEquals(8.5, parsed.trainerAimBlocks, 1e-6)
        assertEquals(12.0, parsed.partnerControlBlocks, 1e-6)
        assertEquals(2.0, parsed.moveCooldownScale, 1e-6)
        assertEquals(0.5, parsed.workCooldownScale, 1e-6)
        assertEquals(25, parsed.minCooldownTicks)
        assertTrue(parsed.workAllowed)
        assertEquals(setOf("chop", "mine", "telekinesis"), parsed.disabledWorkTypes)

        ServerSettings.apply(parsed)
        assertEquals(8.5, RangePolicy.TRAINER_AIM_RANGE, 1e-6)
        assertEquals(12.0, RangePolicy.PARTNER_CONTROL_RANGE, 1e-6)
        assertEquals(
            RangeVerdict.TRAINER_TOO_FAR,
            RangePolicy.classify(6.0, 14.0, MoveCatalog.FLAMETHROWER, lineBlockedByTrainer = false, hasLineOfSight = true),
        )
        assertEquals(60, ServerSettings.cooldownTicks(30, isWork = false))
        assertEquals(25, ServerSettings.cooldownTicks(20, isWork = true))
        assertEquals(50, ServerSettings.cooldownTicks(100, isWork = true))
        assertFalse(ServerSettings.isWorkTypeAllowed("chop"))
        assertFalse(ServerSettings.isWorkTypeAllowed("MINE"))
        assertFalse(ServerSettings.isWorkTypeAllowed("telekinesis"))
        assertTrue(ServerSettings.isWorkTypeAllowed("fire"))
    }

    @Test
    fun badValuesFallBackToDefaultsWithOneWarningEachAndKeepValidPeers() {
        val warnings = mutableListOf<String>()
        val parsed = ServerSettings.read(
            """
            {
              "reach": {
                "trainerAimBlocks": -4,
                "partnerControlBlocks": 18.0
              },
              "cooldowns": {
                "moveScale": "fast",
                "workScale": 25.0,
                "minTicks": 12.5
              },
              "work": {
                "allowed": "nope",
                "disabledTypes": ["fire", "not_a_real_type", 99]
              }
            }
            """.trimIndent(),
            warn = { warnings += it },
        )

        assertEquals(ServerSettings.DEFAULT_TRAINER_AIM_BLOCKS, parsed.trainerAimBlocks, 1e-6)
        assertEquals(18.0, parsed.partnerControlBlocks, 1e-6)
        assertEquals(ServerSettings.DEFAULT_MOVE_COOLDOWN_SCALE, parsed.moveCooldownScale, 1e-6)
        assertEquals(ServerSettings.DEFAULT_WORK_COOLDOWN_SCALE, parsed.workCooldownScale, 1e-6)
        assertEquals(ServerSettings.DEFAULT_MIN_COOLDOWN_TICKS, parsed.minCooldownTicks)
        assertTrue(parsed.workAllowed)
        assertEquals(setOf("fire"), parsed.disabledWorkTypes)
        assertEquals(7, warnings.size, "expected 1 warning per invalid field/entry, got: $warnings")
        assertTrue(warnings.any { "reach.trainerAimBlocks" in it })
        assertTrue(warnings.any { "cooldowns.moveScale" in it })
        assertTrue(warnings.any { "cooldowns.workScale" in it })
        assertTrue(warnings.any { "cooldowns.minTicks" in it })
        assertTrue(warnings.any { "work.allowed" in it })
        assertTrue(warnings.any { "not_a_real_type" in it })
    }

    @Test
    fun brokenJsonAndWrongRootNeverThrowAndFallBackToDefaults() {
        val brokenWarnings = mutableListOf<String>()
        val broken = ServerSettings.read("{ not valid json", warn = { brokenWarnings += it })
        assertEquals(ServerSettings.Values(), broken)
        assertEquals(1, brokenWarnings.size)

        val arrayWarnings = mutableListOf<String>()
        val nonObject = ServerSettings.read("[1, 2, 3]", warn = { arrayWarnings += it })
        assertEquals(ServerSettings.Values(), nonObject)
        assertEquals(1, arrayWarnings.size)

        val sectionWarnings = mutableListOf<String>()
        val badSection = ServerSettings.read("""{"reach": 99, "work": {"allowed": false}}""", warn = { sectionWarnings += it })
        assertEquals(ServerSettings.DEFAULT_TRAINER_AIM_BLOCKS, badSection.trainerAimBlocks, 1e-6)
        assertFalse(badSection.workAllowed)
        assertEquals(1, sectionWarnings.size)
        assertTrue("reach" in sectionWarnings.single())
    }
}
