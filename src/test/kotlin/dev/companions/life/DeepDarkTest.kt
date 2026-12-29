package dev.companions.life

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.world.level.block.Blocks
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeepDarkTest {
    init {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
    }

    @Test
    fun `sculk family triggers and ordinary stone does not`() {
        assertTrue(DeepDarkPolicy.isSculk(Blocks.SCULK))
        assertTrue(DeepDarkPolicy.isSculk(Blocks.SCULK_VEIN))
        assertTrue(DeepDarkPolicy.isSculk(Blocks.SCULK_CATALYST))
        assertTrue(DeepDarkPolicy.isSculk(Blocks.SCULK_SENSOR))
        assertTrue(DeepDarkPolicy.isSculk(Blocks.CALIBRATED_SCULK_SENSOR))
        assertTrue(DeepDarkPolicy.isSculk(Blocks.SCULK_SHRIEKER))
        assertFalse(DeepDarkPolicy.isSculk(Blocks.STONE))
    }

    @Test
    fun `partners approach only when outside comfortable reach`() {
        assertFalse(DeepDarkPolicy.shouldApproach(6.25))
        assertTrue(DeepDarkPolicy.shouldApproach(6.26))
    }
}
