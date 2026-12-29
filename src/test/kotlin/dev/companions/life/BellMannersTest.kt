package dev.companions.life

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BellMannersTest {
    @Test fun aNearbyReadyPartnerTakesItsTurnForTheSound() {
        assertTrue(BellPolicy.shouldReact(ready = true, closeToSound = true, offCooldown = true, freeTurn = true))
    }

    @Test fun distantBusyCoolingOrOrderedPartnersStayOnTheirCurrentTurn() {
        assertFalse(BellPolicy.shouldReact(ready = false, closeToSound = true, offCooldown = true, freeTurn = true))
        assertFalse(BellPolicy.shouldReact(ready = true, closeToSound = false, offCooldown = true, freeTurn = true))
        assertFalse(BellPolicy.shouldReact(ready = true, closeToSound = true, offCooldown = false, freeTurn = true))
        assertFalse(BellPolicy.shouldReact(ready = true, closeToSound = true, offCooldown = true, freeTurn = false))
    }
}
