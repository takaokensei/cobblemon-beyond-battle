package dev.companions

import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MonsterImpactTest {
    @Test fun armorWinsOverBoneAndAllSurfacesHaveDistinctBursts() {
        assertEquals(HitMaterial.ARMOR, HitMaterial.of(true, true, false))
        assertEquals(HitMaterial.BONE, HitMaterial.of(false, true, false))
        assertEquals(HitMaterial.SLIME, HitMaterial.of(false, false, true))
        assertEquals(HitMaterial.BODY, HitMaterial.of(false, false, false))
        assertEquals(4, HitMaterial.entries.map { it.burst }.distinct().size)
        ZipFile("local/cobblemon.jar").use { jar ->
            for (kind in HitMaterial.entries) {
                assertNotNull(jar.getEntry("assets/cobblemon/bedrock/particles/generic/${kind.burst}.particle.json"))
            }
        }
    }

    @Test fun closeTextureFallsOffAndStopsEightBlocksAway() {
        assertEquals(0.36f, MonsterImpact.detailGain(0.0))
        assertEquals(0.27f, MonsterImpact.detailGain(4.0 * 4.0), 0.0001f)
        assertEquals(0f, MonsterImpact.detailGain(8.0 * 8.0))
        assertEquals(0f, MonsterImpact.detailGain(20.0 * 20.0))
    }
}
