package dev.companions

import dev.companions.life.CatchFallPolicy
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CatchFallTest {

    @Test
    fun recognizesFlyersAndPsychicTypesAsRescuers() {
        assertTrue(CatchFallPolicy.isRescuer(canFly = true, types = setOf("normal", "flying")))
        assertTrue(CatchFallPolicy.isRescuer(canFly = false, types = setOf("psychic")))
        assertTrue(CatchFallPolicy.isRescuer(canFly = false, types = setOf("Psychic")))
        assertFalse(CatchFallPolicy.isRescuer(canFly = false, types = setOf("normal")))
        assertFalse(CatchFallPolicy.isRescuer(canFly = false, types = setOf("fire", "fighting")))
    }

    @Test
    fun deadlyFallRequiresRealHeightSpeedAndUnprotectedAirState() {
        assertTrue(CatchFallPolicy.isDeadlyFall(6.0f, -0.6, onGround = false, inWater = false, isFallFlying = false, isCreativeOrSpectator = false))
        assertFalse(CatchFallPolicy.isDeadlyFall(3.0f, -0.6, onGround = false, inWater = false, isFallFlying = false, isCreativeOrSpectator = false))
        assertFalse(CatchFallPolicy.isDeadlyFall(6.0f, -0.1, onGround = false, inWater = false, isFallFlying = false, isCreativeOrSpectator = false))
        assertFalse(CatchFallPolicy.isDeadlyFall(6.0f, -0.6, onGround = true, inWater = false, isFallFlying = false, isCreativeOrSpectator = false))
        assertFalse(CatchFallPolicy.isDeadlyFall(6.0f, -0.6, onGround = false, inWater = true, isFallFlying = false, isCreativeOrSpectator = false))
        assertFalse(CatchFallPolicy.isDeadlyFall(6.0f, -0.6, onGround = false, inWater = false, isFallFlying = true, isCreativeOrSpectator = false))
        assertFalse(CatchFallPolicy.isDeadlyFall(6.0f, -0.6, onGround = false, inWater = false, isFallFlying = false, isCreativeOrSpectator = true))
    }

    @Test
    fun rescueHonorsCooldownDistanceAndRole() {
        assertTrue(CatchFallPolicy.canRescue(cooldownReady = true, distance = 8.0, isRescuer = true))
        assertFalse(CatchFallPolicy.canRescue(cooldownReady = false, distance = 8.0, isRescuer = true))
        assertFalse(CatchFallPolicy.canRescue(cooldownReady = true, distance = 16.0, isRescuer = true))
        assertFalse(CatchFallPolicy.canRescue(cooldownReady = true, distance = 8.0, isRescuer = false))
    }
}
