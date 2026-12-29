package dev.companions

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KitchenSniffTest {
    @Test fun onlyFoodThatCanStillCookAttractsAttention() {
        assertTrue(KitchenSniffPolicy.cooking(lit = true, edibleResult = true, roomForResult = true))
        assertFalse(KitchenSniffPolicy.cooking(lit = false, edibleResult = true, roomForResult = true))
        assertFalse(KitchenSniffPolicy.cooking(lit = true, edibleResult = false, roomForResult = true))
        assertFalse(KitchenSniffPolicy.cooking(lit = true, edibleResult = true, roomForResult = false))
    }
}
