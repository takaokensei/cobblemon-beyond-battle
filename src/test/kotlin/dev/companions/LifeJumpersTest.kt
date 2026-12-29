package dev.companions

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.world.entity.EntityType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LifeJumpersTest {
    init {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
    }

    @Test fun onlyNearbyFrogsRabbitsAndSlimesPromptTheBounce() {
        assertTrue(LifeJumpersPolicy.isJumper(EntityType.FROG))
        assertTrue(LifeJumpersPolicy.isJumper(EntityType.RABBIT))
        assertTrue(LifeJumpersPolicy.isJumper(EntityType.SLIME))
        assertFalse(LifeJumpersPolicy.isJumper(EntityType.COW))
        assertTrue(LifeJumpersPolicy.isHopping(0.1))
        assertFalse(LifeJumpersPolicy.isHopping(0.0))
    }

    @Test fun aTrainerOrderOrOtherBusyStateWinsAndCooldownIsTwentyToFortyFiveSeconds() {
        assertTrue(LifeJumpersPolicy.shouldMirror(true, true, true, true, true))
        assertFalse(LifeJumpersPolicy.shouldMirror(true, false, true, true, true))
        assertFalse(LifeJumpersPolicy.shouldMirror(true, true, false, true, true))
        assertFalse(LifeJumpersPolicy.shouldMirror(true, true, true, false, true))
        assertFalse(LifeJumpersPolicy.shouldMirror(true, true, true, true, false))
        assertEquals(500, LifeJumpersPolicy.nextAt(100, 0))
        assertEquals(1000, LifeJumpersPolicy.nextAt(100, 500))
        assertEquals(1000, LifeJumpersPolicy.nextAt(100, 900))
    }
}
