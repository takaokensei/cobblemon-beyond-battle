package dev.companions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.minecraft.world.phys.Vec3

class HideBehindTest {
    @Test
    fun `only timid or low health partners hide`() {
        assertTrue(HideBehindPolicy.shouldHide("timid", 100, 100))
        assertTrue(HideBehindPolicy.shouldHide("hardy", 20, 60))
        assertFalse(HideBehindPolicy.shouldHide("hardy", 21, 60))
        assertFalse(HideBehindPolicy.shouldHide("brave", 0, 0))
    }

    @Test
    fun `creepers strong monsters and focused attackers count as threats`() {
        assertTrue(HideBehindPolicy.isThreat(creeper = true, maxHealth = 20f, targetsTrainer = false))
        assertTrue(HideBehindPolicy.isThreat(creeper = false, maxHealth = 30f, targetsTrainer = false))
        assertTrue(HideBehindPolicy.isThreat(creeper = false, maxHealth = 20f, targetsTrainer = true))
        assertFalse(HideBehindPolicy.isThreat(creeper = false, maxHealth = 20f, targetsTrainer = false))
    }

    @Test
    fun `hide point is opposite the threat and falls back for overlap`() {
        assertEquals(Vec3(0.0, 0.0, -1.8), HideBehindPolicy.hidePoint(Vec3.ZERO, Vec3(0.0, 0.0, 5.0)))
        assertEquals(Vec3(0.0, 0.0, 1.8), HideBehindPolicy.hidePoint(Vec3.ZERO, Vec3.ZERO))
    }
}
