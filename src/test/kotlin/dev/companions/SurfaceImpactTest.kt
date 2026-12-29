package dev.companions

import dev.companions.action.OfficialMoveCatalog
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurfaceImpactTest {
    @Test
    fun nearbyDetailFadesOutAtEightBlocks() {
        val gain = listOf(0, 2, 4, 6, 8, 12).map { SurfaceImpact.closeGain((it * it).toDouble()) }
        assertTrue(gain.first() in 0.01f..0.4f)
        assertTrue(gain.take(5).zipWithNext().all { (a, b) -> a > b })
        assertEquals(listOf(0f, 0f), gain.takeLast(2))
    }

    @Test
    fun allEighteenElementBurstsExistInCobblemonAndMatchType() {
        ZipFile("local/cobblemon.jar").use { jar ->
            for (el in ElementCharge.Element.entries) {
                val type = el.name.lowercase()
                val plan = SurfaceImpact.plan(type, ImpactSurface.ROCK)
                val burst = assertNotNull(plan.burst, "Missing burst for $type")
                assertEquals("impact_$type", burst)
                assertNotNull(
                    jar.getEntry("assets/cobblemon/bedrock/particles/generic/$burst.particle.json"),
                    "Burst $burst missing from local/cobblemon.jar",
                )
            }
        }
    }

    @Test
    fun elementAndMaterialInteractionsAreDistinct() {
        val fireSnow = SurfaceImpact.plan("fire", ImpactSurface.SNOW)
        assertNull(fireSnow.burst)
        assertEquals(FleckKind.STEAM, fireSnow.fleckKind)
        assertEquals(DetailSoundKind.EXTINGUISH, fireSnow.detailKind)

        val poisonStone = SurfaceImpact.plan("poison", ImpactSurface.ROCK)
        assertEquals("impact_poison", poisonStone.burst)
        assertEquals(FleckKind.SLIME, poisonStone.fleckKind)
        assertEquals(DetailSoundKind.SQUISH, poisonStone.detailKind)

        val fairyWood = SurfaceImpact.plan("fairy", ImpactSurface.WOOD)
        assertEquals("impact_fairy", fairyWood.burst)
        assertEquals(FleckKind.END_ROD, fairyWood.fleckKind)
        assertEquals(DetailSoundKind.CHIME, fairyWood.detailKind)

        val electricMetal = SurfaceImpact.plan("electric", ImpactSurface.METAL)
        assertEquals("impact_electric", electricMetal.burst)
        assertEquals(FleckKind.SPARK, electricMetal.fleckKind)
        assertEquals(DetailSoundKind.RESONATE, electricMetal.detailKind)

        val waterRock = SurfaceImpact.plan("water", ImpactSurface.ROCK)
        assertEquals("impact_water", waterRock.burst)
        assertEquals(FleckKind.SPLASH, waterRock.fleckKind)
        assertEquals(DetailSoundKind.SPLASH, waterRock.detailKind)
    }

    @Test
    fun impactPitchAndGainDropSmoothlyWithDistance() {
        val distances = listOf(0.0, 16.0, 64.0, 144.0)
        val pitches = distances.map {
            SurfaceImpact.impactPitch(ImpactSurface.ROCK, 1.0f, 0f, melee = false, strength = 0.5, distanceSquared = it, variation = 0f)
        }
        val gains = distances.map {
            SurfaceImpact.impactGain(ImpactSurface.ROCK, melee = false, strength = 0.5, distanceSquared = it)
        }
        assertTrue(pitches.zipWithNext().all { (a, b) -> a > b })
        assertTrue(gains.zipWithNext().all { (a, b) -> a > b })
        assertTrue(pitches.all { it in 0.55f..1.75f })
        assertTrue(gains.all { it in 0.15f..1.0f })
    }

    @Test
    fun officialImpactOnlyRunsOnContactAndNeverAfterEarlyCancel() {
        val move = OfficialMoveCatalog.specs.single { it.id == "thunderbolt" }
        for (cancel in listOf(false, true)) {
            val cast = FieldAction(null, 0L, move)
            cast.enterPhase(Phase.CHARGE, 0L)
            val hits = mutableListOf<Int>()
            for (tick in 0..move.castDurationTicks) {
                if (cancel && tick == move.chargeTicks - 1) cast.cancel()
                cast.stepCast(tick.toLong(), null, true) { hits.add(tick) }
            }
            assertEquals(if (cancel) emptyList() else listOf(move.chargeTicks), hits)
        }
    }
}
