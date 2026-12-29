package dev.companions

import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EmberTraceTest {
    @Test
    fun emitsForJumpsAndSharpGroundMovementOnly() {
        val still = Vec3.ZERO
        assertTrue(EmberTrace.shouldEmit(true, false, 0.3, still, still))
        assertFalse(EmberTrace.shouldEmit(true, false, 0.1, still, still))
        assertTrue(EmberTrace.shouldEmit(true, true, 0.0, Vec3(0.4, 0.0, 0.0), Vec3.ZERO))
        assertFalse(EmberTrace.shouldEmit(true, true, 0.0, Vec3(0.1, 0.0, 0.0), Vec3.ZERO))
        assertFalse(EmberTrace.shouldEmit(false, false, 0.4, still, Vec3(0.5, 0.0, 0.0)))
    }
}
