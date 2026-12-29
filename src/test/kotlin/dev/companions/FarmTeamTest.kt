package dev.companions

import dev.companions.work.FarmRole
import dev.companions.work.FarmTeam
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class FarmTeamTest {

    @Test
    fun twoGrassPartnersCanHarvestAndSowWithoutACarrier() {
        val first = FarmTeam.Companion.MemberSpec(UUID.randomUUID(), setOf("grass"))
        val second = FarmTeam.Companion.MemberSpec(UUID.randomUUID(), setOf("grass"))
        assertEquals(listOf(FarmRole.HARVEST, FarmRole.SOW), FarmTeam.assignRoles(listOf(first, second)).values.toList())
    }

    @Test
    fun assignsDistinctRolesByType() {
        val squirtle = UUID.randomUUID()
        val bulbasaur = UUID.randomUUID()
        val golem = UUID.randomUUID()
        val eevee = UUID.randomUUID()

        val roles = FarmTeam.assignRoles(
            listOf(
                FarmTeam.Companion.MemberSpec(squirtle, setOf("water")),
                FarmTeam.Companion.MemberSpec(bulbasaur, setOf("grass", "poison")),
                FarmTeam.Companion.MemberSpec(golem, setOf("rock", "ground")),
                FarmTeam.Companion.MemberSpec(eevee, setOf("normal")),
            ),
        )
        assertEquals(FarmRole.WATER, roles[squirtle])
        assertEquals(FarmRole.HARVEST, roles[bulbasaur])
        assertEquals(FarmRole.TILL, roles[golem])
        assertEquals(FarmRole.CARRY, roles[eevee])
    }

    @Test
    fun spreadsDuplicateTypesAcrossDistinctRoles() {
        val firstWater = UUID.randomUUID()
        val secondWater = UUID.randomUUID()
        val firstGrass = UUID.randomUUID()
        val secondGrass = UUID.randomUUID()

        val roles = FarmTeam.assignRoles(
            listOf(
                FarmTeam.Companion.MemberSpec(firstWater, setOf("water")),
                FarmTeam.Companion.MemberSpec(secondWater, setOf("water")),
                FarmTeam.Companion.MemberSpec(firstGrass, setOf("grass")),
                FarmTeam.Companion.MemberSpec(secondGrass, setOf("grass")),
            ),
        )
        assertEquals(FarmRole.WATER, roles[firstWater])
        assertEquals(FarmRole.CARRY, roles[secondWater])
        assertEquals(FarmRole.HARVEST, roles[firstGrass])
        assertEquals(FarmRole.SOW, roles[secondGrass])
    }
}
