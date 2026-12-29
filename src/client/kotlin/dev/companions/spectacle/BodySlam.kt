package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.animation.PrimaryAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.*

/** The ground reacts only to confirmed contact. All debris and fractures are visual. */
object BodySlam {
    private val casts = linkedMapOf<UUID, Slam>()

    @JvmStatic fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (!frame.canceled && frame.phase != Phase.DONE) {
                casts.forEach { (id, cast) -> if (id != frame.action) cast.interrupt(frame.actorUuid) }
            }
            if (frame.moveId != "bodyslam" || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val world = ctx.client().level ?: return@registerGlobalReceiver
            val cast = casts[frame.action]
            if (cast != null && cast.world === world) cast.receive(frame)
            else if (!frame.canceled && (frame.phase == Phase.CHARGE || frame.phase == Phase.AIM && frame.power > 0f)) {
                casts[frame.action] = Slam(world, frame).also { it.receive(frame) }
                if (casts.size > 8) casts.remove(casts.keys.first())
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            casts.values.removeIf { it.world !== mc.level || !it.tick() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (casts.isEmpty()) return@draw
            val time = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val visible = casts.values.filter { it.world === ctx.world() && ctx.camera().position.distanceToSqr(it.end) < 4096 }
            if (visible.isEmpty()) return@draw
            Painter.sprites(ctx, Sprite.PUFF) { visible.forEach { it.dust(this, time) } }
            Painter.marks(ctx, false) { visible.forEach { it.ground(this, time) } }
        }
    }

    private class Slam(val world: ClientLevel, private val first: CastFrame) {
        private val bodyScale = actor().moveScale()
        private val playback = Playback()
        private val born = Stage.now - first.phaseAge
        private var contactAge: Int? = null
        private var impact: Double? = null
        private var strength = 0.0
        private var bounced = false
        private var brace: BedrockActiveAnimation? = null
        private var recovery: BedrockActiveAnimation? = null
        private var finished = false
        var end = first.end
            private set

        private fun actor() = (world.getEntity(first.actorId) as? PokemonEntity)?.takeIf {
            it.uuid == first.actorUuid && it.isAlive && !it.isRemoved && !it.isInvisible
        }

        // As in Close Combat, keep the species clip. The generic actor timeline would add a second jump.
        private fun ownMotion(source: PokemonEntity) {
            if (source.pokemon.species.showdownId() != "snorlax") return
            val state = source.delegate as? PosableState ?: return
            fun conflicts(active: Any): Boolean {
                val inner = (active as? PrimaryAnimation)?.animation ?: active
                val clip = (inner as? BedrockActiveAnimation)?.animation ?: return false
                // Snorlax's six-second sleep transition can outlive a nap interrupted by an order.
                if (clip.name.endsWith("snorlax.sleep_intro")) return source.getCurrentPoseType() != PoseType.SLEEP
                return clip.name.endsWith("bodyslam.actor") && clip.boneTimelines.containsKey("root_part")
            }
            state.activeAnimations.removeIf(::conflicts)
            if (state.primaryAnimation?.let(::conflicts) == true) state.primaryAnimation = null
        }

        fun interrupt(actorUuid: UUID) {
            if (first.actorUuid != actorUuid) return
            val playing = recovery ?: brace ?: return
            brace = null
            (actor()?.delegate as? PosableState)?.activeAnimations?.remove(playing)
            recovery = null
        }

        fun receive(frame: CastFrame) {
            if (frame.actorUuid != first.actorUuid || frame.totalAge < playback.totalAge) return
            val hitAge = contactAge
            if (hitAge != null) {
                // Normal DONE also sets canceled. FieldClient removes the clip at tick 38, before
                // Snorlax gets up. Keep the same running instance and its original clock only
                // after all 6 fire and 8 rest ticks. A new order can interrupt the recovery.
                if (!finished && frame.phase == Phase.DONE) {
                    finished = true
                    val playing = recovery ?: return
                    val state = actor()?.delegate as? PosableState ?: return
                    if (frame.totalAge - hitAge >= 14 && playing !in state.activeAnimations) {
                        state.activeAnimations.add(playing)
                    }
                }
                return
            }
            val hit = playback.update(frame.phase, frame.phaseAge, frame.totalAge, frame.canceled, frame.contact)
            val source = actor() ?: return
            if (playback.ended) return
            if (frame.phase == Phase.AIM) {
                // ChargeUp starts the hold. Cobblemon can clear it when the approach walk
                // changes to idle. Retain that exact instance so it keeps the original time.
                if (brace == null && source.pokemon.species.showdownId() == "snorlax") {
                    val state = source.delegate as? PosableState ?: return
                    val hold = BedrockAnimationRepository.tryGetAnimation("companions_snorlax", "animation.companions_snorlax.hold")
                    brace = state.activeAnimations.filterIsInstance<BedrockActiveAnimation>().firstOrNull { it.animation === hold }
                }
                return
            }
            brace = null
            ownMotion(source)
            if (!hit) return
            contactAge = frame.totalAge
            val state = source.delegate as? PosableState
            val own = BedrockAnimationRepository.tryGetAnimation("companions_snorlax", "animation.companions_snorlax.bodyslam")
            recovery = state?.activeAnimations?.filterIsInstance<BedrockActiveAnimation>()?.firstOrNull { it.animation === own }
            strength = frame.power.toDouble().coerceIn(0.0, 1.0)
            // A contact move may be aimed at a wall. Center the wave under the belly, never in the wall.
            val feet = source.position()
            val delta = frame.end.subtract(feet)
            val forward = Vec3(delta.x, 0.0, delta.z)
            val landing = feet.add(forward.normalize().scale(min(.95, forward.length() * .6)))
            end = Vec3(landing.x, round(feet.y), landing.z)
            if (abs(feet.y - end.y) > .12 || !supported(end)) {
                end = Vec3(feet.x, round(feet.y), feet.z)
                if (abs(feet.y - end.y) > .12 || !supported(end)) return
            }
            impact = Stage.now
            Stage.shake(end, .44 + .48 * strength, 5.0 + 3 * strength)
        }

        fun tick(): Boolean {
            val hit = impact
            if (hit == null) {
                if (contactAge != null) return !finished && Stage.now - born < 165
                if (playback.ended || Stage.now - born > 165) return false
                val source = actor() ?: return false
                ownMotion(source)
                if (playback.phase == Phase.AIM) {
                    val playing = brace ?: return true
                    val state = source.delegate as? PosableState ?: return false
                    if (playing !in state.activeAnimations) state.activeAnimations.add(playing)
                }
                return true
            }
            if (!bounced && Stage.now - hit >= 8) {
                bounced = true
                if (actor() != null) Stage.shake(end, .11 + .15 * strength, 3.0)
            }
            return Stage.now - hit < 52
        }

        private fun supported(at: Vec3): Boolean {
            val block = BlockPos.containing(at.add(0.0, -.02, 0.0))
            return world.hasChunkAt(block) && world.getBlockState(block).isCollisionShapeFullBlock(world, block) &&
                world.getBlockState(block.above()).isAir
        }

        fun dust(p: Painter, time: Double) {
            val age = time - (impact ?: return)
            if (age !in 0.0..24.0) return
            val count = 32 + (strength * 24).toInt()
            for (i in 0 until count) {
                val angle = i * 2.39996
                val delay = if (i % 4 == 0) 8.0 else (i % 5) * .47
                val t = (age - delay) / (11 + i % 6)
                if (t !in 0.0..1.0) continue
                val reach = if (delay == 8.0) 1.1 else 2.0 + strength * 1.55
                val r = .7 * bodyScale + reach * (1 - (1 - t).pow(3)) * (.75 + .05 * (i % 7))
                val base = end.add(cos(angle) * r, 0.0, sin(angle) * r)
                if (!supported(base)) continue
                val width = bodyScale * (.29 + .055 * (i % 5) + .16 * strength) * (1 - .45 * t)
                val color = when {
                    t < .24 -> 0xFFF0C9
                    t < .55 -> 0xC6AC8D
                    else -> 0x897668
                }
                p.sprite(Sprite.PUFF, base.add(0.0, width + t * (.28 + .08 * (i % 4)), 0.0), width, t, i, color)
            }
        }

        fun ground(p: Painter, time: Double) {
            val age = time - (impact ?: return)
            if (age < 0) return
            val alpha = ((52 - age) / 23).coerceIn(0.0, 1.0)
            // Each fracture steps along the block grid, kinks and narrows at its tip.
            for (i in 0 until 7 + (5 * strength).toInt()) {
                val angle = i * 2.39996
                val steps = 12 + (strength * 11).toInt() + i % 4
                var point = end
                for (j in 0 until min(steps, (age * 5).toInt())) {
                    val dir = angle + .54 * sin(i * 17.0 + j / 3 * 4.0)
                    point = point.add(.146 * cos(dir), 0.0, .146 * sin(dir))
                    if (!supported(point)) break
                    val tip = 1 - j.toDouble() / steps
                    val x = Vec3(.0625 + .055 * tip, 0.0, 0.0)
                    val z = Vec3(0.0, 0.0, .0625 + .055 * tip)
                    val c = Vec3(round(point.x * 16) / 16, end.y + .006, round(point.z * 16) / 16)
                    p.quad(c.subtract(x).subtract(z), c.add(x).subtract(z), c.add(x).add(z),
                        c.subtract(x).add(z), if (j % 4 == 0) 0x514437 else 0x302823, alpha * (.52 + .45 * tip))
                }
            }
            if (age > 18) return
            for (i in 0 until 24 + (30 * strength).toInt()) {
                val t = age / (9 + i % 10)
                if (t >= 1) continue
                val a = i * 2.39996
                val r = .56 + t * (1.5 + strength + .16 * (i % 6))
                val base = end.add(cos(a) * r, 0.0, sin(a) * r)
                if (!supported(base)) continue
                val w = (.036 + .014 * (i % 4) + .022 * strength) * (1 - .65 * t)
                val chip = base.add(0.0, w + 4 * t * (1 - t) * (.38 + .18 * (i % 5) + .56 * strength), 0.0)
                p.pixel(chip, w, 0x594E48)
                p.pixel(chip.add(0.0, w * .67, 0.0), w * .54, 0xB4A18E)
            }
        }
    }
}
