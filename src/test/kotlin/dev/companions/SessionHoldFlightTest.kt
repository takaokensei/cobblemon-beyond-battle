package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionHoldFlightTest {
    @Test
    fun airborneFlyerStaysAirborneWhileHoldingOrCharging() {
        assertTrue(Session.shouldHoldAirborne(isFlyingPose = true, onGround = false, canFly = true, holding = true, phase = Phase.AIM))
        assertTrue(Session.shouldHoldAirborne(isFlyingPose = true, onGround = false, canFly = true, holding = false, phase = Phase.CHARGE))
        assertTrue(Session.shouldHoldAirborne(isFlyingPose = true, onGround = true, canFly = true, holding = true, phase = Phase.APPROACH))
        assertTrue(Session.shouldHoldAirborne(isFlyingPose = false, onGround = false, canFly = true, holding = true, phase = Phase.AIM))
    }

    @Test
    fun groundedOrNonFlyingOrIdlePartnerIsNotHeldInAir() {
        assertFalse(Session.shouldHoldAirborne(isFlyingPose = false, onGround = true, canFly = true, holding = true, phase = Phase.AIM))
        assertFalse(Session.shouldHoldAirborne(isFlyingPose = false, onGround = false, canFly = false, holding = true, phase = Phase.AIM))
        assertFalse(Session.shouldHoldAirborne(isFlyingPose = true, onGround = false, canFly = true, holding = false, phase = Phase.APPROACH))
        assertFalse(Session.shouldHoldAirborne(isFlyingPose = true, onGround = false, canFly = true, holding = false, phase = Phase.RETURN))
        assertFalse(Session.shouldHoldAirborne(isFlyingPose = true, onGround = false, canFly = true, holding = false, phase = Phase.DONE))
    }
}
