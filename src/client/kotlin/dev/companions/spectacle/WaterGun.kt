package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.WaterPulse
import dev.companions.clipBlock
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** Water Gun travels for seven ticks, holds, then breaks away from the mouth. */
internal object WaterGun {
    private class Jet(val actor: PokemonEntity, val pulse: WaterPulse, val received: Double) {
        val bodyScale = actor.moveScale()
    }
    private val jets = mutableMapOf<Int, Jet>()

    // WaterPulse is renewed every other tick. Its actor and age locate the stream,
    // while the enclosing cast owns the pressure. Never carry it across actions.
    private class Pressure(val actor: PokemonEntity, val action: UUID, val power: Double, val updated: Double)
    private val pressure = mutableMapOf<Int, Pressure>()

    fun register() {
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (!Stage.enabled || frame.moveId != "watergun") return@registerGlobalReceiver
            val id = frame.actorId
            val old = pressure[id]
            if (frame.canceled || frame.phase == Phase.DONE) {
                if (old?.action == frame.action) {
                    pressure.remove(id)
                    if (frame.canceled) jets.remove(id)
                }
                return@registerGlobalReceiver
            }
            val actor = ctx.client().level?.getEntity(id) as? PokemonEntity ?: return@registerGlobalReceiver
            if (actor.uuid != frame.actorUuid || !frame.power.isFinite()) return@registerGlobalReceiver
            if (old?.action != frame.action) jets.remove(id)
            val held = if (old?.action == frame.action) old.power else 0.0
            pressure[id] = Pressure(actor, frame.action, maxOf(held, frame.power.toDouble().coerceIn(0.0, 1.0)), Stage.now)
        }
        ClientPlayNetworking.registerGlobalReceiver(WaterPulse.TYPE) { pulse, ctx ->
            if (!Stage.enabled || !pulse.target.lengthSqr().isFinite()) return@registerGlobalReceiver
            val actor = ctx.client().level?.getEntity(pulse.actor) as? PokemonEntity ?: return@registerGlobalReceiver
            if (actor.uuid == pulse.uuid && actor.distanceToSqr(pulse.target) < 32 * 32) {
                jets[pulse.actor] = Jet(actor, pulse, Stage.now)
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            pressure.values.removeIf {
                it.actor.level() !== client.level || !it.actor.isAlive || it.actor.isRemoved || Stage.now - it.updated > 160
            }
            jets.values.removeIf {
                it.actor.level() !== client.level || !it.actor.isAlive || Stage.now - it.received > 2
            }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (jets.isEmpty()) return@draw
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            Painter.sprites(ctx, Sprite.FOAM) {
                for (jet in jets.values) {
                    val actor = jet.actor
                    if (!actor.isAlive || actor.isInvisible) continue
                    val anchors = (actor.delegate as? PosableState)?.locatorStates ?: continue
                    val start = (anchors["special"] ?: anchors["mouth"])?.getOrigin() ?: continue
                    if (start.distanceToSqr(actor.eyePosition) > 4.5) continue
                    val target = jet.pulse.target
                    val hit = clipBlock(actor, start, target)
                    val end = if (hit.type == HitResult.Type.BLOCK) hit.location else target
                    val power = pressure[actor.id]?.takeIf { it.actor === actor }?.power ?: 0.0
                    paint(this, start, end, jet.pulse.age + now - jet.received, power, jet.bodyScale)
                }
            }
        }
    }

    private fun paint(to: Painter, start: Vec3, end: Vec3, age: Double, power: Double, bodyScale: Double) {
        val length = start.distanceTo(end)
        if (length !in 0.1..32.0 || age !in 0.0..19.0) return
        val (u, v) = Painter.basis(end.subtract(start).normalize())
        val steps = ceil(length / 0.07).toInt()
        val front = (age / 7).coerceAtMost(1.0)
        val tail = ((age - 12) / 7).coerceAtLeast(0.0)
        for (i in ceil(tail * steps).toInt()..(front * steps).toInt()) {
            val t = i.toDouble() / steps
            val x = length * t
            val center = start.lerp(end, t).add(0.0, 0.12 * (1.0 - power) * sin(PI * t), 0.0)
            val wave = 0.5 + 0.5 * cos(2 * PI * (x / 1.6 - age / 4))
            val radius = bodyScale * (0.09 + 0.11 * t) * (0.82 + 0.48 * wave) *
                (1.0 + power * (0.08 + 0.64 * minOf(1.0, x / 1.8)))
            // A compressed blue core under the two bright crests. Keep taps unchanged.
            if (power > 0.0) {
                to.sprite(Sprite.FOAM, center, radius * (1.2 + power * 0.2), 0.17, i, 0x368CEC)
            }
            to.sprite(Sprite.FOAM, center, radius * 1.2, 0.0, i, 0x82CFFF)
            // Two crests travel around the core, breaking into single white pixels near the leading edge.
            val angle = x * 2 - age * 0.38
            val side = u.scale(cos(angle) * radius).add(v.scale(sin(angle) * radius))
            to.sprite(Sprite.FOAM, center.add(side), radius, 0.43, i)
            to.sprite(Sprite.FOAM, center.subtract(side), radius, 0.25, i, 0xB4F8FF)
            // Peel off alternating bursts of white water near the advancing tip.
            if (power > 0.0 && i % 3 == 0 && x > 0.4) {
                val spread = 1.2 + power * (0.48 * wave + 0.38 * t)
                val spray = if (i % 2 == 0) side else side.scale(-1.0)
                to.sprite(Sprite.FOAM, center.add(spray.scale(spread)), radius * power * 0.44, 0.66, i, 0xE1FFFF)
            }
            if (i % 4 == 0 && wave > 0.55) {
                to.sprite(Sprite.FOAM, center.add(side.scale(1.8)), radius * 0.8, 0.66, i)
            }
        }
    }
}
