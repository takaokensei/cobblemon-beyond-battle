package dev.companions.life

import dev.companions.Needs
import dev.companions.Pastime
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class PartnerFlowersTest {
    @Test
    fun bugAndGrassPartnersNoticeFlowersAndBeesMoreOften() {
        val choices = setOf(Pastime.NAP, Pastime.BEE)
        val ordinary = Needs(UUID.randomUUID()).choose(0, "relaxed", 70, false, choices)
        val flowerType = Needs(UUID.randomUUID()).choose(0, "relaxed", 70, false, choices,
            PartnerFlowers.typeBias(listOf("grass")))

        assertEquals(Pastime.NAP, ordinary)
        assertEquals(Pastime.BEE, flowerType)
    }

    @Test
    fun onlyBugAndGrassTypesGetTheFlowerBias() {
        assertEquals(PartnerFlowers.TYPE_BIAS, PartnerFlowers.typeBias(listOf("bug", "flying")))
        assertEquals(PartnerFlowers.TYPE_BIAS, PartnerFlowers.typeBias(listOf("grass")))
        assertEquals(0, PartnerFlowers.typeBias(listOf("normal")))
        assertEquals(0, PartnerFlowers.typeBias(emptyList()))
    }
}
