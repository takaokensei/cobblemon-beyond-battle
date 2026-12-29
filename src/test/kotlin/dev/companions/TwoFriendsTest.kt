package dev.companions

import dev.companions.life.TwoFriends
import dev.companions.life.TwoFriendsPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TwoFriendsTest {
    @Test fun startsOnlyForVisibleIdleFriendsInRange() {
        assertTrue(TwoFriendsPolicy.canStart(36.0, true, true, false))
        assertFalse(TwoFriendsPolicy.canStart(36.0, false, true, false))
        assertFalse(TwoFriendsPolicy.canStart(36.0, true, false, false))
        assertFalse(TwoFriendsPolicy.canStart(36.0, true, true, true))
        assertFalse(TwoFriendsPolicy.canStart(121.0, true, true, false))
    }

    @Test fun chaseEndsAndRestGivesWayToTheNextOrder() {
        assertEquals(TwoFriends.Phase.CHASE, TwoFriendsPolicy.phase(10))
        assertEquals(TwoFriends.Phase.REST, TwoFriendsPolicy.phase(50))
        assertNull(TwoFriendsPolicy.phase(75))
        assertFalse(TwoFriendsPolicy.canStart(36.0, false, true, false))
    }
}
