package dev.companions

import dev.companions.work.FarmRole
import dev.companions.work.FarmScythePolicy
import dev.companions.work.FarmTeam
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FarmScytheTest {

    @Test
    fun recognizesBladeSpeciesAndFastBladeMoveUsers() {
        assertTrue(FarmScythePolicy.isBladeHarvester("Scyther", emptyList(), 0))
        assertTrue(FarmScythePolicy.isBladeHarvester("scyther", listOf("wingattack"), 40))
        assertTrue(FarmScythePolicy.isBladeHarvester("Scizor", emptyList(), 0))
        assertTrue(FarmScythePolicy.isBladeHarvester("Pikachu", listOf("xscissor"), 90))
        assertTrue(FarmScythePolicy.isBladeHarvester("Meowth", listOf("Slash"), 70))

        // Slow non-blade species with a blade move should not qualify.
        assertFalse(FarmScythePolicy.isBladeHarvester("Paras", listOf("xscissor"), 25))
        assertFalse(FarmScythePolicy.isBladeHarvester("Snorlax", listOf("slash"), 30))
        // Fast species without a blade move should not qualify.
        assertFalse(FarmScythePolicy.isBladeHarvester("Eevee", listOf("tackle", "quickattack"), 90))
    }

    @Test
    fun choosesLongestHorizontalRowCappedAtMaxLength() {
        assertEquals(emptyList<Pair<Int, Int>>(), FarmScythePolicy.chooseBestRow(emptySet()))

        val ripe = setOf(
            // Short N/S run of length 2
            0 to 0, 0 to 1,
            // Long E/W run of length 7 (must be capped at MAX_ROW_LENGTH = 5)
            2 to 4, 3 to 4, 4 to 4, 5 to 4, 6 to 4, 7 to 4, 8 to 4,
            // Medium N/S run of length 3
            10 to 0, 10 to 1, 10 to 2,
        )
        val best = FarmScythePolicy.chooseBestRow(ripe)
        assertEquals(FarmScythePolicy.MAX_ROW_LENGTH, best.size)
        assertEquals(listOf(2 to 4, 3 to 4, 4 to 4, 5 to 4, 6 to 4), best)
    }

    @Test
    fun breaksRowTiesDeterministicallyBySmallestStart() {
        val ripe = setOf(
            5 to 2, 6 to 2, 7 to 2,
            1 to 5, 2 to 5, 3 to 5,
        )
        assertEquals(listOf(1 to 5, 2 to 5, 3 to 5), FarmScythePolicy.chooseBestRow(ripe))
    }

    @Test
    fun assignRolesGivesScytherHarvestEvenAlongsideGrassType() {
        val bulbasaur = UUID.randomUUID()
        val scyther = UUID.randomUUID()
        val roles = FarmTeam.assignRoles(
            listOf(
                FarmTeam.Companion.MemberSpec(bulbasaur, setOf("grass", "poison"), species = "Bulbasaur", speed = 45),
                FarmTeam.Companion.MemberSpec(scyther, setOf("bug", "flying"), species = "Scyther", speed = 105),
            ),
        )
        assertEquals(FarmRole.HARVEST, roles[scyther])
        assertEquals(FarmRole.SOW, roles[bulbasaur])
    }

    @Test
    fun assignRolesStillGivesGrassHarvestWhenNoBladeHarvesterPresent() {
        val bulbasaur = UUID.randomUUID()
        val eevee = UUID.randomUUID()
        val roles = FarmTeam.assignRoles(
            listOf(
                FarmTeam.Companion.MemberSpec(bulbasaur, setOf("grass", "poison"), species = "Bulbasaur", speed = 45),
                FarmTeam.Companion.MemberSpec(eevee, setOf("normal"), species = "Eevee", speed = 55),
            ),
        )
        assertEquals(FarmRole.HARVEST, roles[bulbasaur])
        assertEquals(FarmRole.CARRY, roles[eevee])
    }
}
