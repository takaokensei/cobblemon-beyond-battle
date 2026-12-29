package dev.companions

import dev.companions.work.FarmRole
import dev.companions.work.FarmTeam
import dev.companions.work.Farmhand
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class FarmCarryTest {

    @Test
    fun prefersFreeHandedPartnerOverSerpentineAndQuadrupedForCarry() {
        val dragonair = UUID.randomUUID()
        val bulbasaur = UUID.randomUUID()
        val pikachu = UUID.randomUUID()
        val squirtle = UUID.randomUUID()

        val roles = FarmTeam.assignRoles(
            listOf(
                FarmTeam.Companion.MemberSpec(dragonair, setOf("dragon"), hasFreeHands = false),
                FarmTeam.Companion.MemberSpec(bulbasaur, setOf("grass", "poison"), hasFreeHands = false),
                FarmTeam.Companion.MemberSpec(pikachu, setOf("electric"), hasFreeHands = true),
                FarmTeam.Companion.MemberSpec(squirtle, setOf("water"), hasFreeHands = true),
            ),
        )
        assertEquals(FarmRole.WATER, roles[squirtle])
        assertEquals(FarmRole.HARVEST, roles[bulbasaur])
        assertEquals(FarmRole.CARRY, roles[pikachu])
    }

    @Test
    fun freeHandedFallbackWinsEvenWhenListedAfterQuadruped() {
        val eevee = UUID.randomUUID()
        val meowth = UUID.randomUUID()

        val roles = FarmTeam.assignRoles(
            listOf(
                FarmTeam.Companion.MemberSpec(eevee, setOf("normal"), hasFreeHands = false),
                FarmTeam.Companion.MemberSpec(meowth, setOf("normal"), hasFreeHands = true),
            ),
        )
        assertEquals(FarmRole.CARRY, roles[meowth])
    }

    @Test
    fun specialistsKeepPrimaryRolesEvenIfAlsoBiped() {
        val squirtle = UUID.randomUUID()
        val decidueye = UUID.randomUUID()
        val golem = UUID.randomUUID()

        val roles = FarmTeam.assignRoles(
            listOf(
                FarmTeam.Companion.MemberSpec(squirtle, setOf("water"), hasFreeHands = true),
                FarmTeam.Companion.MemberSpec(decidueye, setOf("grass", "ghost"), hasFreeHands = true),
                FarmTeam.Companion.MemberSpec(golem, setOf("rock", "ground"), hasFreeHands = true),
            ),
        )
        assertEquals(FarmRole.WATER, roles[squirtle])
        assertEquals(FarmRole.HARVEST, roles[decidueye])
        assertEquals(FarmRole.TILL, roles[golem])
    }

    @Test
    fun planInsertMergesMatchingStacksBeforeEmptySlotsAndKeepsOverflow() {
        val existing = intArrayOf(60, 0, 10)
        val matching = booleanArrayOf(true, false, false)
        val (deltas, left) = Farmhand.planInsert(existing, matching, maxPerSlot = 64, incoming = 70)
        assertEquals(4, deltas[0])
        assertEquals(64, deltas[1])
        assertEquals(0, deltas[2])
        assertEquals(2, left)
    }
}
