package dev.companions

import dev.companions.life.WelcomeGate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerWelcomeTest {
    @Test fun firstJoinAndLongReturnWelcomeButQuickReconnectDoesNot() {
        val gate = WelcomeGate()
        val player = UUID.randomUUID()

        gate.joined(player, 100)
        assertTrue(gate.pending(player, 100), "first join should welcome")
        assertTrue(gate.claim(player, 100), "one partner should claim the welcome")
        assertFalse(gate.pending(player, 100), "welcome should be one-shot")

        gate.left(player, 200)
        gate.joined(player, 200 + 20L * 60 * 4)
        assertFalse(gate.pending(player, 10_000), "a quick reconnect should stay quiet")

        gate.left(player, 10_000)
        gate.joined(player, 10_000 + 20L * 60 * 5)
        assertTrue(gate.pending(player, 16_000), "a long return should welcome")
    }

    @Test fun welcomeExpiresIfThePartnerNeverLoads() {
        val gate = WelcomeGate()
        val player = UUID.randomUUID()
        gate.joined(player, 500, pendingTicks = 20)
        assertTrue(gate.pending(player, 520), "pending window includes its last tick")
        assertFalse(gate.pending(player, 521), "late party loading must not trigger a stale welcome")
    }
}
