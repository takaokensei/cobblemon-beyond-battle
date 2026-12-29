package dev.companions

import dev.companions.action.OfficialMoveCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElementChargeTest {
    @Test fun onlySupportedLegacyOpeningsGetAnAccentWithoutTypeHint() {
        val moves = OfficialMoveCatalog.specs.mapNotNull { ElementCharge.opening(it.id, 24) }
        assertEquals(25, moves.size)
        assertNull(ElementCharge.opening("quickattack", 0))
        assertNull(ElementCharge.opening("shadowball", 24))
        assertNull(ElementCharge.opening("shadowball", 24, "ghost"))
        assertNull(ElementCharge.opening("watergun", 0))
        assertNull(ElementCharge.opening("watergun", 31))
    }

    @Test fun allEighteenTypesResolveWhenTypeNameIsProvided() {
        assertEquals(18, ElementCharge.Element.entries.size)
        for (el in ElementCharge.Element.entries) {
            val charge = checkNotNull(ElementCharge.opening("testmove_${el.name.lowercase()}", 20, el.name.lowercase()))
            assertEquals(el, charge.element)
            assertFalse(charge.soundOnly)
            val fast = checkNotNull(ElementCharge.opening("testmove_${el.name.lowercase()}", 10, el.name.lowercase()))
            assertTrue(fast.chargePitch(0) in 0.6f..2.0f)
            assertTrue(charge.chargePitch(0) in 0.6f..2.0f)
            assertTrue(fast.chargePitch(0) > charge.chargePitch(0), "Faster wind-up should pitch higher for $el")
        }
    }

    @Test fun signatureMovesWithCustomChargesStaySoundOnly() {
        for ((move, type) in listOf("thunderbolt" to "electric", "sludgebomb" to "poison", "psychic" to "psychic")) {
            val charge = checkNotNull(ElementCharge.opening(move, 22, type))
            assertTrue(charge.soundOnly, "$move must stay soundOnly")
        }
    }

    @Test fun fireAndWaterGatherCuesUseSmallPerCastPitchVariations() {
        for (move in listOf("ember", "watergun")) {
            val lower = checkNotNull(ElementCharge.opening(move, 20, pitchVariation = -0.02f))
            val higher = checkNotNull(ElementCharge.opening(move, 20, pitchVariation = 0.02f))
            assertEquals(0.04f, higher.chargePitch(0) - lower.chargePitch(0), 0.0001f)
            assertEquals(lower.chargePitch(0), lower.chargePitch(12))

            val varied = checkNotNull(ElementCharge.opening(move, 20))
            val center = varied.element.basePitch - 20 * 0.014f
            assertTrue(kotlin.math.abs(varied.chargePitch(0) - center) <= 0.0276f)
        }
    }

    @Test fun grassBugAndPoisonGatherCuesUseSmallPerCastPitchVariations() {
        for (type in listOf("grass", "bug", "poison")) {
            val lower = checkNotNull(ElementCharge.opening("testmove", 20, type, pitchVariation = -0.02f))
            val higher = checkNotNull(ElementCharge.opening("testmove", 20, type, pitchVariation = 0.02f))
            assertEquals(0.04f, higher.chargePitch(0) - lower.chargePitch(0), 0.0001f)
            assertEquals(lower.chargePitch(0), lower.chargePitch(12))

            val varied = checkNotNull(ElementCharge.opening("testmove", 20, type))
            val center = varied.element.basePitch - 20 * 0.014f
            assertTrue(kotlin.math.abs(varied.chargePitch(0) - center) <= 0.0276f)
        }
    }

    @Test fun rockGroundAndSteelGatherCuesSoundLowerForLargerPartners() {
        for (type in listOf("rock", "ground", "steel")) {
            val charge = checkNotNull(ElementCharge.opening("testmove", 20, type))
            val smallPitch = charge.chargePitch(0, 0.7f)
            val regularPitch = charge.chargePitch(0, 1f)
            val largePitch = charge.chargePitch(0, 2.5f)

            assertEquals(regularPitch, smallPitch)
            assertTrue(largePitch < regularPitch, "$type cue should lower for a large partner")
            assertTrue(largePitch >= 0.6f)
        }

        val fire = checkNotNull(ElementCharge.opening("ember", 20))
        assertEquals(fire.chargePitch(0), fire.chargePitch(0, 2.5f))
    }

    @Test fun eachAnimationFinishesGatheringBeforeItsOwnRelease() {
        for (delay in 8..30) {
            val charge = checkNotNull(ElementCharge.opening("watergun", delay))
            val pulses = (1 until delay).mapNotNull(charge::progress)
            assertTrue(pulses.size in 2..12)
            assertEquals(0.0, pulses.first())
            assertEquals(1.0, pulses.last())
            assertTrue(pulses.zipWithNext().all { (a, b) -> a < b })
            assertNull(charge.progress(0))
            assertNull(charge.progress(delay))
            assertNull(charge.progress(delay + 1))
        }
    }
}
