package dev.companions.life

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PetCuriosityPolicyTest {
    @Test fun reactsOnlyWhenThePartnerIsFreeAndAOwnedPetIsNearby() {
        assertTrue(PetCuriosityPolicy.canStart(true, true, true, true, true))
        assertFalse(PetCuriosityPolicy.canStart(false, true, true, true, true))
        assertFalse(PetCuriosityPolicy.canStart(true, false, true, true, true))
        assertFalse(PetCuriosityPolicy.canStart(true, true, false, true, true))
        assertFalse(PetCuriosityPolicy.canStart(true, true, true, false, true))
        assertFalse(PetCuriosityPolicy.canStart(true, true, true, true, false))
    }
}
