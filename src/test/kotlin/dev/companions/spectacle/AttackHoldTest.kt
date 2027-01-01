package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.animation.ActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.animation.PrimaryAnimation
import dev.companions.CastFrame
import dev.companions.Phase
import java.lang.reflect.Proxy
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.minecraft.world.phys.Vec3

class AttackHoldTest {
    private val actor = UUID.randomUUID()
    private fun frame(action: UUID, phase: Phase, canceled: Boolean = false) =
        CastFrame(action, 1, actor, "bite", phase, 0, 0, Vec3.ZERO, Vec3.ZERO, false, canceled)

    private fun primary(transition: Boolean): PrimaryAnimation {
        val clip = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(ActiveAnimation::class.java)) { _, method, _ ->
            if (method.returnType == Float::class.javaPrimitiveType) 1f else null
        } as ActiveAnimation
        return PrimaryAnimation(clip, { it }, emptySet(), transition)
    }

    @Test fun onlyAPoseChangeDuringTheAttackKeepsTheClips() {
        val cast = UUID.randomUUID()
        AttackHold.receive(frame(cast, Phase.APPROACH), 0.0)
        assertFalse(AttackHold.keeps(actor, primary(transition = true)))
        AttackHold.receive(frame(cast, Phase.CHARGE), 0.0)
        assertTrue(AttackHold.keeps(actor, primary(transition = true)))
        assertFalse(AttackHold.keeps(actor, primary(transition = false)), "a faint still replaces the attack")
        assertFalse(AttackHold.keeps(UUID.randomUUID(), primary(transition = true)))
        AttackHold.receive(frame(cast, Phase.DONE), 0.0)
        assertFalse(AttackHold.keeps(actor, primary(transition = true)))
    }

    @Test fun aCanceledOrLostAttackLetsGo() {
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        AttackHold.receive(frame(first, Phase.CHARGE), 0.0)
        AttackHold.receive(frame(second, Phase.CHARGE), 5.0)
        AttackHold.receive(frame(first, Phase.DONE), 6.0)
        assertTrue(AttackHold.attacking(actor, 7.0), "the end of an older attack does not end the new one")
        assertFalse(AttackHold.attacking(actor, 206.0), "no news for ten seconds")
        AttackHold.receive(frame(second, Phase.FIRE, canceled = true), 8.0)
        assertFalse(AttackHold.attacking(actor, 8.0))
    }
}
