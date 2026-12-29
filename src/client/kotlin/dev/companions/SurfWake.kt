package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.spectacle.Painter
import dev.companions.spectacle.Sprite
import dev.companions.spectacle.Stage
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.tags.FluidTags
import net.minecraft.world.entity.MoverType
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sin

/** Mount travel belongs to the driver. Observers only draw the crest and the two arms of the wake. */
internal object SurfWake {
    private class Wake(val actor: PokemonEntity, val frame: CastFrame) {
        val received = Stage.now
        var pending = frame.phase == Phase.FIRE
    }
    private val wakes = mutableMapOf<UUID, Wake>()

    fun receive(world: ClientLevel, frame: CastFrame) {
        if (frame.canceled || frame.phase == Phase.DONE) {
            wakes.remove(frame.action)
            return
        }
        val actor = world.getEntity(frame.actorId) as? PokemonEntity ?: return
        if (actor.uuid != frame.actorUuid || frame.hitNormal.lengthSqr() !in 0.0..0.25) return
        wakes[frame.action] = Wake(actor, frame)
    }

    fun register() {
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> wakes.clear() }
        ClientTickEvents.START_CLIENT_TICK.register { mc ->
            if (mc.isPaused) return@register
            wakes.values.removeIf { wake ->
                val actor = wake.actor
                actor.level() !== mc.level || !actor.isAlive || !actor.isVehicle ||
                    actor.beamMode != 0 || Stage.now - wake.received > 4
            }
            for (wake in wakes.values) {
                if (!wake.pending) continue
                // One step per server frame. Coalesce a burst of late packets instead of catching up.
                wake.pending = false
                val actor = wake.actor
                if (mc.player?.vehicle !== actor || actor.controllingPassenger !== mc.player ||
                    !actor.isControlledByLocalInstance) continue
                val step = wake.frame.hitNormal
                if (SurfCourse.clear(actor, step)) actor.move(MoverType.SELF, step)
            }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (!Stage.enabled || wakes.isEmpty()) return@draw
            val partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            Painter.marks(ctx, false) { wakes.values.forEach { paint(this, it, partial, false) } }
            Painter.sprites(ctx, Sprite.FOAM) { wakes.values.forEach { paint(this, it, partial, true) } }
        }
    }

    private fun paint(p: Painter, wake: Wake, partial: Float, foam: Boolean) {
        val actor = wake.actor
        val feet = actor.getPosition(partial)
        if (!p.near(feet, 48.0)) return
        // A boat-style mount can sit low enough to hide the foam beneath the water.
        val pos = BlockPos.containing(feet)
        val fluid = actor.level().getFluidState(pos)
        val origin = if (fluid.`is`(FluidTags.WATER))
            Vec3(feet.x, maxOf(feet.y, pos.y + fluid.getHeight(actor.level(), pos).toDouble()), feet.z)
        else feet
        val frame = wake.frame
        val running = frame.phase == Phase.FIRE
        val forward = if (running) frame.hitNormal.normalize() else Vec3.directionFromRotation(0f, actor.yRot)
        val side = Vec3(-forward.z, 0.0, forward.x)
        val radius = actor.bbWidth.coerceIn(0.6f, 3f) * 0.55 + 0.35 + frame.power * 0.45
        val time = Stage.now + partial
        val height = (0.48 + frame.power * 0.42) * if (running) 1.0 else 0.5
        val center = origin.add(forward.scale(radius * 0.68))
        for (i in -8..8) {
            val u = i / 8.0
            val base = center.add(side.scale(radius * u)).subtract(forward.scale(radius * u * u))
            val lip = base.add(0.0, height * (0.88 + 0.1 * sin(time * 0.7 + i)), 0.0)
            if (foam) {
                val t = (time * 0.13 + (i + 8) * 0.61) % 1.0
                p.sprite(Sprite.FOAM, lip, 0.24, t, i + 8)
                if (running && abs(i) >= 5) {
                    val spray = lip.add(side.scale(t * u)).subtract(forward.scale(2.2 * t))
                    p.sprite(Sprite.FOAM, spray.add(0.0, t * (1 - 2 * t), 0.0), 0.32, t)
                }
            } else {
                val edge = side.scale(radius / 16)
                val foot = base.add(forward.scale(0.19))
                val tail = base.subtract(forward.scale(if (running) 0.6 + abs(u) else 0.35))
                fun band(a: Vec3, b: Vec3, tint: Int) =
                    p.quad(a.subtract(edge), a.add(edge), b.add(edge), b.subtract(edge), tint, 0.78)
                band(tail, lip, 0x146aba)
                band(foot, lip, 0x2abce9)
                band(lip, lip.add(forward.scale(0.13)).add(0.0, -0.09, 0.0), 0xb6f7ff)
            }
        }
    }
}
