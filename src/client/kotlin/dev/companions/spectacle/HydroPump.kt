package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.clipBlock
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * The official timeline still owns the sounds and contact. HydroSpray draws the splash and wet face.
 * Quick taps (power == 0) render identically to before; holding G drips water from both shaking cannons
 * and scales the released twin beams and wall splash from server-authoritative [CastFrame.power].
 */
object HydroPump {
    private const val RELEASE = 25.0
    private const val CONTACT = 31.0
    private const val CUTOFF = 42.0
    private val pumps = linkedMapOf<UUID, Pump>()

    @JvmStatic fun register() {
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (frame.moveId != "hydropump") return@registerGlobalReceiver
            val world = ctx.client().level ?: return@registerGlobalReceiver
            if (frame.canceled || frame.phase == Phase.DONE) {
                pumps.remove(frame.action)
                return@registerGlobalReceiver
            }
            val actor = world.getEntity(frame.actorId) as? PokemonEntity ?: return@registerGlobalReceiver
            if (actor.uuid != frame.actorUuid || actor.pokemon.species.showdownId() != "blastoise" ||
                !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val current = pumps[frame.action]
            if (current != null && current.actor === actor) {
                current.receive(frame)
            } else if (frame.phase == Phase.CHARGE || frame.phase == Phase.FIRE || (frame.phase == Phase.AIM && frame.power > 0f)) {
                pumps[frame.action] = Pump(actor, frame)
                if (pumps.size > 8) pumps.remove(pumps.keys.first())
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            pumps.values.removeIf {
                it.actor.level() !== client.level || !it.actor.isAlive ||
                    it.actor.isRemoved || it.expired()
            }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (pumps.isEmpty()) return@draw
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            Painter.sprites(ctx, Sprite.FOAM) {
                for (pump in pumps.values) {
                    if (pump.actor.level() === ctx.world() && pump.actor.isAlive && !pump.actor.isInvisible)
                        pump.paint(this, now)
                }
            }
        }
    }

    private class Pump(val actor: PokemonEntity, var frame: CastFrame) {
        private val createdAt = Stage.now
        private var chargeBorn: Double? = if (frame.phase == Phase.AIM) null
        else Stage.now - frame.phaseAge - if (frame.phase == Phase.FIRE) CONTACT else 0.0
        private var holdPower: Double = frame.power.toDouble().coerceIn(0.0, 1.0)

        // Each drop detaches once. The recovering barrel must not pull falling water back up.
        private val drops = Array(2) { arrayOfNulls<Vec3>(3) }

        fun receive(next: CastFrame) {
            if (next.totalAge < frame.totalAge) return
            if (next.phase != Phase.FIRE) {
                val p = next.power.toDouble().coerceIn(0.0, 1.0)
                if (p > holdPower) holdPower = p
            }
            if (chargeBorn == null && (next.phase == Phase.CHARGE || next.phase == Phase.FIRE)) {
                chargeBorn = Stage.now - next.phaseAge - if (next.phase == Phase.FIRE) CONTACT else 0.0
            }
            frame = next
        }

        fun expired(): Boolean {
            val cb = chargeBorn
            return if (cb != null) Stage.now - cb > 57.0 else Stage.now - createdAt > 180.0
        }

        fun paint(p: Painter, now: Double) {
            val anchors = (actor.delegate as? PosableState)?.locatorStates ?: return
            val size = (actor.bbWidth / 1.5).coerceIn(0.65, 1.6)
            val cb = chargeBorn
            if (cb == null) {
                // Holding G: cannons shake under pressure, misting and dripping water straight down.
                if (holdPower <= 0.0) return
                val holdAge = now - createdAt
                val dripCount = 3 + (5 * holdPower).toInt()
                for (i in 1..2) {
                    val tip = anchors["cannon$i"]?.getOrigin() ?: continue
                    if (tip.distanceToSqr(actor.eyePosition) > 16.0) continue
                    for (k in 0 until dripCount) {
                        val cycle = 11.0 - 4.0 * holdPower
                        val t = (holdAge + k * (cycle / dripCount) + i * 2.1) % cycle
                        val fall = 0.045 * t * t
                        val at = tip.add(0.0, -fall, 0.0)
                        if (at.y <= actor.y) continue
                        val dropSize = size * (0.08 + 0.09 * holdPower) * (1.0 - 0.35 * (t / cycle))
                        p.sprite(Sprite.FOAM, at, dropSize, 0.14, k + i, if (k % 2 == 0) 0x78D8FF else 0xC6F6FF)
                    }
                    // Pressurized mist wisps puff around the trembling barrel mouths.
                    val wisps = 4 + (6 * holdPower).toInt()
                    for (k in 0 until wisps) {
                        val f = (holdAge * (0.14 + 0.12 * holdPower) + k * 0.43 + i) % 1.0
                        val a = k * 2.1 + holdAge * 0.25
                        val r = size * (0.06 + 0.22 * holdPower * f)
                        val at = tip.add(cos(a) * r, sin(a) * r, 0.0)
                        p.sprite(Sprite.FOAM, at, size * (0.06 + 0.10 * holdPower), 0.38 + 0.3 * f, k, 0xA3EFFF)
                    }
                }
                return
            }

            val age = now - cb
            if (age !in 12.0..56.0) return
            val girth = 1.0 + 0.78 * holdPower
            val sprayBoost = 1.0 + 0.65 * holdPower
            for (i in 1..2) {
                val tip = anchors["cannon$i"]?.getOrigin() ?: continue
                if (tip.distanceToSqr(actor.eyePosition) > 16.0) continue
                val target = clipBlock(actor, tip, frame.end).location
                val length = target.distanceTo(tip)
                if (length !in 0.1..40.0) continue
                val axis = target.subtract(tip).normalize()
                val (u, v) = Painter.basis(axis)
                if (age < RELEASE) {
                    val pressure = (age - 12) / (RELEASE - 12)
                    val ringCount = 11 + (7 * holdPower).toInt()
                    for (k in 0 until ringCount) {
                        val f = (age + k * 2.3) % 6 / 6
                        val a = k * 2.4 + f
                        val r = size * (0.08 + (1 - f) * 0.35) * (1.0 + 0.45 * holdPower)
                        val at = tip.add(u.scale(cos(a) * r)).add(v.scale(sin(a) * r))
                        p.sprite(Sprite.FOAM, at, pressure * size * 0.11 * (1.0 + 0.5 * holdPower), 0.44, k, 0xA3EFFF)
                    }
                    continue
                }
                // Pressure drops at the socket first. The last slug keeps travelling to the surface.
                val flight = CONTACT - RELEASE
                val front = if (frame.phase == Phase.CHARGE) ((age - RELEASE) / flight).coerceAtMost(0.97) else 1.0
                val tail = ((age - CUTOFF) / flight).coerceAtLeast(0.0)
                val steps = ceil(length * 10 * (1.0 + 0.3 * holdPower)).toInt().coerceIn(6, 200)
                for (k in ceil(tail * steps).toInt()..(front * steps).toInt()) {
                    val f = k.toDouble() / steps
                    val crest = f * length * 3.5 - age * 1.35 + i
                    val radius = size * (0.12 + 0.16 * f) * (1 + 0.15 * sin(crest)) * girth
                    val center = tip.lerp(target, f)
                    p.sprite(Sprite.FOAM, center, radius * 1.25, 0.04, k, 0x368DF5)
                    val lobes = if (holdPower > 0.4) 4 else 3
                    for (j in 0 until lobes) {
                        val a = crest * 0.47 + j * (2.0 * PI / lobes)
                        val side = u.scale(cos(a)).add(v.scale(sin(a)))
                        val edge = center.add(side.scale(radius * 0.78))
                        p.sprite(Sprite.FOAM, edge, radius * 0.76, 0.24, k + j,
                            if (sin(a) > 0) 0xACF6FF else 0x56CCFF)
                        if ((k + j) % 4 == 0 && cos(crest) > 0)
                            p.sprite(Sprite.FOAM, edge.add(side.scale(radius * 0.6)), radius, 0.51, k)
                    }
                }
                // Charged impact splash ring rolling wide off the wall (only when holdPower > 0).
                if (holdPower > 0.0 && age >= CONTACT && age < CUTOFF + 10.0) {
                    val normal = frame.hitNormal.let { if (it.lengthSqr() > 0.1) it.normalize() else axis.scale(-1.0) }
                    val (su, sv) = Painter.basis(normal)
                    val impAge = age - CONTACT
                    val burst = (10 + (14 * holdPower).toInt())
                    for (b in 0 until burst) {
                        val phase = ((impAge * 0.12 + b.toDouble() / burst) % 1.0)
                        val ang = b * (2.0 * PI / burst) + impAge * 0.08
                        val out = size * (0.4 + 1.4 * holdPower) * (0.4 + 0.9 * phase) * sprayBoost
                        val at = target.add(normal.scale(0.18 + 0.25 * phase))
                            .add(su.scale(cos(ang) * out))
                            .add(sv.scale(sin(ang) * out))
                            .add(0.0, 0.35 * phase - 0.55 * phase * phase, 0.0)
                        p.sprite(Sprite.FOAM, at, size * (0.20 + 0.22 * holdPower) * (1.0 - 0.4 * phase), 0.25 + 0.6 * phase, b,
                            if (b % 2 == 0) 0xD4FAFF else 0x45ADFF)
                    }
                }
                if (age >= CUTOFF) for (k in 0..2) {
                    val t = age - CUTOFF - 3.4 * k - i * 0.7
                    if (t !in 0.0..7.0) continue
                    val origin = drops[i - 1][k] ?: tip.also { drops[i - 1][k] = it }
                    val at = origin.add(0.0, -0.033 * t * t, 0.0)
                    if (at.y <= actor.y) continue
                    p.sprite(Sprite.FOAM, at, size * 0.105 * (1.0 + 0.35 * holdPower), 0.12, k, 0x78D8FF)
                    p.sprite(Sprite.FOAM, at.add(0.0, t * 0.014, 0.0), size * 0.065 * (1.0 + 0.35 * holdPower), 0.05, k)
                }
            }
        }
    }
}
