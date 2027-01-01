package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.animation.PoseTransitionAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.animation.PrimaryAnimation
import dev.companions.CastFrame
import dev.companions.Phase
import java.util.UUID

/**
 * A partner that runs up to its target still walks on the client for a few ticks after the server starts the attack.
 * When it then stands, Cobblemon blends the two poses and drops every clip, the attack too. Keep the clips until the
 * attack ends. A faint or any other main animation still replaces them.
 */
object AttackHold {
    private class Cast(val action: UUID, val seen: Double)

    private const val LOST = 200.0
    private val casts = HashMap<UUID, Cast>()

    fun receive(frame: CastFrame, now: Double = Stage.now) {
        casts.values.removeIf { now - it.seen > LOST }
        val over = frame.canceled || frame.phase == Phase.DONE
        when {
            over -> if (casts[frame.actorUuid]?.action == frame.action) casts.remove(frame.actorUuid)
            frame.phase == Phase.CHARGE || frame.phase == Phase.FIRE || frame.phase == Phase.REST ->
                casts[frame.actorUuid] = Cast(frame.action, now)
        }
    }

    @JvmStatic
    fun keeps(actor: UUID?, next: PrimaryAnimation): Boolean =
        (next.isTransition || next.animation is PoseTransitionAnimation) && attacking(actor)

    fun attacking(actor: UUID?, now: Double = Stage.now) = casts[actor]?.let { now - it.seen <= LOST } == true
}
