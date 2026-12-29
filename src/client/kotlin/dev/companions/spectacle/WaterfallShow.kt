package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.AttackMotion
import dev.companions.CastFrame
import dev.companions.Phase
import dev.companions.Playback
import dev.companions.action.MoveCatalog
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import org.slf4j.LoggerFactory
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom spectacle renderer for Waterfall (`1.4 s` = 28-tick hit timing).
 *
 * Cobblemon 1.8.4 ships no Waterfall action effect. This renders the full rising hard-pixel
 * column of water using Cobblemon's own [Sprite.FOAM] sprite and stepped [Painter] quads —
 * no rune circles, neon rings, smooth ribbons, or soft glow. Reuses the species-specific
 * Blender clip (`animation.companions_<species>.waterfall`) automatically when present, and
 * falls back cleanly to the matching `companions_body` contact clip otherwise.
 */
object WaterfallShow {
    private val spec = MoveCatalog.WATERFALL
    private val trace = java.lang.Boolean.getBoolean("companions.trace")
    private val log = LoggerFactory.getLogger("companions/waterfall")

    private const val DEEP = 0x0B3F8A
    private const val MID = 0x1F6FE0
    private const val BRIGHT = 0x54BFFF
    private const val LIGHT = 0x9BE8FF
    private const val FOAM = 0xF0FCFF
    private const val PUDDLE_TICKS = 36.0

    private val active = linkedMapOf<UUID, Column>()
    private var world: ClientLevel? = null

    private fun switchWorld(level: ClientLevel?) {
        if (world === level) return
        active.values.forEach { it.detach() }
        active.clear()
        world = level
    }

    @JvmStatic
    fun register() {
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, ctx ->
            previous?.receive(frame, ctx)
            if (frame.moveId != spec.id) return@registerGlobalReceiver
            val level = ctx.client().level ?: return@registerGlobalReceiver
            switchWorld(level)
            if (!Stage.enabled || !frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            if (frame.canceled || frame.phase == Phase.DONE) {
                val column = active[frame.action] ?: return@registerGlobalReceiver
                column.detach()
                if (!column.completed(frame)) active.remove(frame.action)
                return@registerGlobalReceiver
            }
            val actor = level.getEntity(frame.actorId) as? PokemonEntity ?: return@registerGlobalReceiver
            if (actor.uuid != frame.actorUuid || !actor.isAlive) return@registerGlobalReceiver
            val existing = active[frame.action]
            if (existing != null && existing.actor === actor) {
                existing.receive(frame)
            } else if (frame.phase == Phase.CHARGE || frame.phase == Phase.FIRE || (frame.phase == Phase.AIM && frame.power > 0f)) {
                active[frame.action] = Column(actor, level, frame)
                if (active.size > 8) {
                    val first = active.keys.first()
                    active.remove(first)?.detach()
                }
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            switchWorld(mc.level)
            if (!mc.isPaused) active.values.removeIf { !it.tick() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (active.isEmpty() || ctx.world() !== world || !Stage.enabled) return@draw
            val now = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            Painter.marks(ctx, light = false) {
                for (column in active.values) {
                    if (column.actor.level() === ctx.world() && !column.actor.isInvisible) {
                        column.paintMarks(this, now)
                    }
                }
            }
            Painter.sprites(ctx, Sprite.FOAM) {
                for (column in active.values) {
                    if (column.actor.level() === ctx.world() && !column.actor.isInvisible) {
                        column.paintFoam(this, now)
                    }
                }
            }
        }
    }

    private class Column(val actor: PokemonEntity, val level: ClientLevel, initial: CastFrame) {
        private val playback = Playback()
        private val createdAt = Stage.now
        private var phaseStart = Stage.now - initial.phaseAge
        private var contactAt: Double? = null
        private var end: Vec3 = initial.end
        private var groundY: Double = findGroundY(level, initial.end)
        private var holdPower: Double = initial.power.toDouble().coerceIn(0.0, 1.0)
        private var clip: BedrockActiveAnimation? = null
        private var pose: PosableState? = null
        private var finished = false
        private var playedChargeSound = false
        private var playedLaunchSound = false
        private val phase get() = playback.phase

        init {
            receive(initial)
        }

        private fun findGroundY(world: ClientLevel, target: Vec3): Double {
            val base = BlockPos.containing(target)
            for (dy in 0..4) {
                val below = base.below(dy)
                val state = world.getBlockState(below)
                if (state.isCollisionShapeFullBlock(world, below)) {
                    return below.y + 1.02
                }
            }
            return target.y - 0.5
        }

        fun receive(frame: CastFrame) {
            if (finished || frame.totalAge < playback.totalAge) return
            val old = phase
            if (frame.phase != Phase.FIRE) {
                val p = frame.power.toDouble().coerceIn(0.0, 1.0)
                if (p > holdPower) holdPower = p
            }
            val hit = playback.update(frame.phase, frame.phaseAge, frame.totalAge, false, frame.contact)
            end = frame.end
            groundY = findGroundY(level, end)
            if (old != phase) {
                phaseStart = Stage.now - frame.phaseAge
                if (phase == Phase.CHARGE && !playedChargeSound) {
                    playedChargeSound = true
                    level.playLocalSound(
                        actor.x, actor.y + 0.8, actor.z,
                        SoundEvents.WATER_AMBIENT, SoundSource.NEUTRAL, 0.7f, 0.9f + (0.25f * holdPower.toFloat()), false,
                    )
                }
                if (phase == Phase.FIRE && !playedLaunchSound) {
                    playedLaunchSound = true
                    level.playLocalSound(
                        actor.x, actor.y + 1.0, actor.z,
                        SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.NEUTRAL, 0.85f, 0.95f, false,
                    )
                    Stage.shake(actor.position(), 0.35 + 0.2 * holdPower, 5.0)
                }
            }
            if (hit && contactAt == null) {
                contactAt = Stage.now
                Stage.shake(end, 0.68 + 0.34 * holdPower, 7.0)
                level.playLocalSound(
                    end.x, groundY + 0.5, end.z,
                    SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.95f, 0.8f - (0.12f * holdPower.toFloat()), false,
                )
                level.playLocalSound(
                    end.x, groundY + 1.0, end.z,
                    SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.75f, 0.9f, false,
                )
                if (trace) {
                    log.info(
                        "FieldLab waterfall hit totalAge={} power={} height={}",
                        frame.totalAge, "%.2f".format(holdPower), "%.2f".format(columnHeight()),
                    )
                }
            }
        }

        fun completed(frame: CastFrame): Boolean =
            contactAt != null && frame.phase == Phase.DONE && !frame.canceled

        fun detach() {
            clip?.let { pose?.activeAnimations?.remove(it) }
            pose = null
            clip = null
            finished = true
        }

        fun tick(): Boolean {
            if (finished) {
                val hit = contactAt ?: return false
                return Stage.now - hit < spec.emitTicks + spec.restTicks + PUDDLE_TICKS
            }
            if (actor.isRemoved || !actor.isAlive || Stage.now - createdAt > 200.0) {
                detach()
                return false
            }
            if (phase == Phase.CHARGE || phase == Phase.FIRE) {
                attachClipIfReady()
            }
            return true
        }

        private fun attachClipIfReady() {
            if (clip != null) return
            val current = actor.delegate as? PosableState ?: return
            if (current.currentModel == null) return
            val species = actor.pokemon.species.showdownId()
            val own = BedrockAnimationRepository.tryGetAnimation("companions_$species", "animation.companions_$species.waterfall")
            val body = if (own == null) {
                val shape = AttackMotion.body(species)
                BedrockAnimationRepository.tryGetAnimation("companions_body", "animation.companions_body.${shape}_contact")
            } else {
                null
            }
            val anim = own ?: body ?: return
            // For the generic contact clip, delay it so the lunge hits near the 1.4 s impact.
            if (own == null && phase == Phase.CHARGE && Stage.now - phaseStart < spec.chargeTicks - 4) return
            val activeAnim = BedrockActiveAnimation(anim)
            current.addActiveAnimation(activeAnim)
            pose = current
            clip = activeAnim
            if (trace) {
                log.info("FieldLab waterfall clip species={} own={}", species, own != null)
            }
        }

        private fun sizeScale(): Double = (actor.bbWidth / 1.4).coerceIn(0.75, 1.55)
        private fun columnHeight(): Double = (4.0 + 2.8 * holdPower) * sizeScale()
        private fun columnRadius(): Double = (0.65 + 0.45 * holdPower) * sizeScale()

        fun paintMarks(p: Painter, now: Double) {
            if (!p.near(end, 64.0)) return
            val hit = contactAt
            val base = Vec3(end.x, groundY, end.z)

            // Phase 1: telegraph boiling base ring under the target during CHARGE.
            if (!finished && phase == Phase.CHARGE) {
                val chargeAge = (now - phaseStart).coerceAtLeast(0.0)
                val progress = (chargeAge / spec.chargeTicks).coerceIn(0.0, 1.0)
                if (progress > 0.35) {
                    val grow = ((progress - 0.35) / 0.65).coerceIn(0.0, 1.0)
                    val r = columnRadius() * (0.45 + 0.6 * grow)
                    drawSteppedRing(p, base, r, if (progress > 0.8) LIGHT else MID, 0.55 + 0.35 * grow)
                }
                return
            }

            // Phase 2 & 3: towering rising column during FIRE / REST.
            val colAge = when {
                hit != null -> (now - hit).coerceAtLeast(0.0)
                !finished && phase == Phase.FIRE -> 0.0
                else -> return
            }
            val totalColLife = spec.emitTicks + spec.restTicks
            if (colAge < totalColLife) {
                val rise = if (hit == null) 0.45 else ((colAge + 2.5) / 4.0).coerceIn(0.0, 1.0)
                val collapse = ((totalColLife - colAge) / 11.0).coerceIn(0.0, 1.0)
                val height = columnHeight() * rise * collapse
                val radius = columnRadius() * (0.85 + 0.25 * sin(colAge * 0.65)) * (0.7 + 0.3 * collapse)
                if (height > 0.25) {
                    drawColumn(p, base, radius, height, colAge, (0.82 + 0.14 * collapse).coerceIn(0.0, 0.96))
                }
            }

            // Phase 4: lingering stepped wet puddle beneath the target (zero real blocks changed).
            if (hit != null) {
                val puddleAge = now - hit
                val maxAge = spec.emitTicks + spec.restTicks + PUDDLE_TICKS
                val fade = ((maxAge - puddleAge) / PUDDLE_TICKS).coerceIn(0.0, 1.0)
                if (fade > 0.0) {
                    drawPuddle(p, base.add(0.0, 0.03, 0.0), columnRadius() * (1.28 + 0.28 * (1.0 - fade)), fade * 0.78)
                }
            }
        }

        fun paintFoam(p: Painter, now: Double) {
            if (!p.near(end, 64.0)) return
            val hit = contactAt
            val base = Vec3(end.x, groundY, end.z)
            val s = sizeScale()

            // Holding G / CHARGE: water beads swirl tightly around the partner without hiding the silhouette.
            if (!finished && (phase == Phase.AIM || phase == Phase.CHARGE)) {
                val age = now - createdAt
                val count = if (phase == Phase.AIM) 6 + (8 * holdPower).toInt() else 10 + (10 * holdPower).toInt()
                val progress = if (phase == Phase.CHARGE) ((now - phaseStart) / spec.chargeTicks).coerceIn(0.0, 1.0) else holdPower
                val orbit = (0.95 + 0.45 * actor.bbWidth) * (1.15 - 0.35 * progress)
                for (i in 0 until count) {
                    val a = i * (2.0 * PI / count) + age * (0.22 + 0.14 * progress)
                    val h = ((age * 0.12 + i.toDouble() / count) % 1.0) * (actor.bbHeight * 0.85 + 0.6)
                    val at = Vec3(actor.x + cos(a) * orbit, actor.y + h, actor.z + sin(a) * orbit)
                    p.sprite(Sprite.FOAM, at, (0.14 + 0.09 * progress) * s, 0.2 + 0.5 * ((age * 0.15 + i * 0.2) % 1.0), i,
                        if (i % 3 == 0) FOAM else if (i % 2 == 0) LIGHT else BRIGHT)
                }
                if (phase == Phase.CHARGE && progress > 0.35) {
                    val boilCount = 6 + (6 * holdPower).toInt()
                    for (i in 0 until boilCount) {
                        val a = i * (2.0 * PI / boilCount) + age * 0.35
                        val r = columnRadius() * (0.55 + 0.3 * sin(age * 0.5 + i))
                        val at = base.add(cos(a) * r, 0.12 + 0.18 * ((age * 0.2 + i * 0.3) % 1.0), sin(a) * r)
                        p.sprite(Sprite.FOAM, at, 0.22 * s, 0.35, i, if (i % 2 == 0) FOAM else LIGHT)
                    }
                }
                return
            }

            // Launch stream plunging from the partner straight into the rising column base.
            if (!finished && phase == Phase.FIRE) {
                val fireAge = (now - phaseStart).coerceAtLeast(0.0)
                if (fireAge <= spec.contactDelayTicks + 4.0) {
                    val start = actor.eyePosition
                    val progress = (fireAge / spec.contactDelayTicks).coerceIn(0.0, 1.0)
                    val segs = 14 + (8 * holdPower).toInt()
                    for (i in 0..segs) {
                        val f = i.toDouble() / segs
                        if (f > progress + 0.15) continue
                        val arc = sin(f * PI) * 0.65
                        val at = start.lerp(base.add(0.0, 0.35, 0.0), f).add(0.0, arc, 0.0)
                        p.sprite(Sprite.FOAM, at, (0.28 + 0.14 * holdPower) * s, 0.18 + 0.55 * f, i,
                            if (i % 3 == 0) FOAM else if (i % 2 == 0) LIGHT else MID)
                    }
                }
            }

            // Churning crown, rising spray, and cascading parabolic fall arcs on the erupted column.
            val colAge = when {
                hit != null -> (now - hit).coerceAtLeast(0.0)
                !finished && phase == Phase.FIRE -> 0.0
                else -> return
            }
            val totalColLife = spec.emitTicks + spec.restTicks
            if (colAge >= totalColLife) return
            val rise = if (hit == null) 0.45 else ((colAge + 2.5) / 4.0).coerceIn(0.0, 1.0)
            val collapse = ((totalColLife - colAge) / 11.0).coerceIn(0.0, 1.0)
            val height = columnHeight() * rise * collapse
            val radius = columnRadius() * (0.9 + 0.2 * collapse)

            // Base boil foam.
            val baseDrops = 10 + (8 * holdPower).toInt()
            for (i in 0 until baseDrops) {
                val a = i * (2.0 * PI / baseDrops) + colAge * 0.3
                val r = radius * (1.05 + 0.28 * ((colAge * 0.16 + i * 0.23) % 1.0))
                val at = base.add(cos(a) * r, 0.18 + 0.35 * ((colAge * 0.18 + i * 0.31) % 1.0), sin(a) * r)
                p.sprite(Sprite.FOAM, at, (0.28 + 0.12 * holdPower) * s * collapse, 0.3 + 0.45 * ((colAge * 0.1 + i * 0.19) % 1.0), i,
                    if (i % 2 == 0) FOAM else LIGHT)
            }

            // Rising helical foam sheets climbing the column walls.
            val climbDrops = 14 + (10 * holdPower).toInt()
            for (i in 0 until climbDrops) {
                val f = (colAge * 0.18 + i.toDouble() / climbDrops) % 1.0
                val a = i * 1.9 + colAge * 0.25 + f * 3.2
                val r = radius * (0.95 + 0.18 * sin(f * PI))
                val at = base.add(cos(a) * r, f * height, sin(a) * r)
                p.sprite(Sprite.FOAM, at, (0.26 + 0.14 * holdPower) * s, 0.15 + 0.65 * f, i,
                    if (f > 0.72 || i % 3 == 0) FOAM else if (i % 2 == 0) LIGHT else BRIGHT)
            }

            // Mushrooming crest & falling arcs splashing out from the top of the column.
            val crestDrops = 12 + (10 * holdPower).toInt()
            for (i in 0 until crestDrops) {
                val t = (colAge * 0.14 + i.toDouble() / crestDrops) % 1.0
                val a = i * (2.0 * PI / crestDrops) + colAge * 0.12
                val out = radius * (0.85 + 1.45 * t)
                val dropY = height + 0.55 * s * sin(t * PI) - (height * 0.65) * t * t
                val at = base.add(cos(a) * out, dropY.coerceAtLeast(0.15), sin(a) * out)
                p.sprite(Sprite.FOAM, at, (0.34 + 0.16 * holdPower) * s * (1.0 - 0.35 * t), 0.28 + 0.62 * t, i,
                    if (t < 0.4) FOAM else if (i % 2 == 0) LIGHT else MID)
            }
        }

        private fun drawColumn(p: Painter, base: Vec3, radius: Double, height: Double, age: Double, alpha: Double) {
            val sides = 8
            val bands = 5
            val stepH = height / bands
            for (b in 0 until bands) {
                val y0 = base.y + b * stepH
                val y1 = y0 + stepH + 0.03
                val f = b.toDouble() / bands
                val r0 = radius * (1.08 - 0.16 * f + 0.08 * sin(age * 0.7 + b))
                val r1 = radius * (1.04 - 0.12 * f + 0.08 * sin(age * 0.7 + b + 1))
                for (i in 0 until sides) {
                    val a0 = i * (2.0 * PI / sides) + age * 0.08
                    val a1 = (i + 1) * (2.0 * PI / sides) + age * 0.08
                    val c0 = Vec3(base.x + cos(a0) * r0, y0, base.z + sin(a0) * r0)
                    val c1 = Vec3(base.x + cos(a1) * r0, y0, base.z + sin(a1) * r0)
                    val c2 = Vec3(base.x + cos(a1) * r1, y1, base.z + sin(a1) * r1)
                    val c3 = Vec3(base.x + cos(a0) * r1, y1, base.z + sin(a0) * r1)
                    val scroll = (b + (age * 0.9).toInt() + i) % 4
                    val color = when {
                        b == bands - 1 && scroll >= 2 -> FOAM
                        scroll == 0 -> DEEP
                        scroll == 1 -> MID
                        scroll == 2 -> BRIGHT
                        else -> LIGHT
                    }
                    p.quad(c0, c1, c2, c3, color, alpha)
                }
            }
        }

        private fun drawSteppedRing(p: Painter, base: Vec3, radius: Double, color: Int, alpha: Double) {
            val sides = 8
            val inner = (radius - 0.28).coerceAtLeast(0.1)
            for (i in 0 until sides) {
                val a0 = i * (2.0 * PI / sides)
                val a1 = (i + 1) * (2.0 * PI / sides)
                p.quad(
                    Vec3(base.x + cos(a0) * inner, base.y, base.z + sin(a0) * inner),
                    Vec3(base.x + cos(a0) * radius, base.y, base.z + sin(a0) * radius),
                    Vec3(base.x + cos(a1) * radius, base.y, base.z + sin(a1) * radius),
                    Vec3(base.x + cos(a1) * inner, base.y, base.z + sin(a1) * inner),
                    if (i % 2 == 0) color else FOAM,
                    alpha,
                )
            }
        }

        private fun drawPuddle(p: Painter, base: Vec3, radius: Double, alpha: Double) {
            val step = 0.25
            val span = (radius / step).toInt().coerceIn(2, 8)
            for (gx in -span..span) {
                for (gz in -span..span) {
                    val dist = kotlin.math.hypot(gx * step, gz * step)
                    val edgeNoise = 0.85 + 0.2 * sin(gx * 1.7 + gz * 2.3)
                    if (dist > radius * edgeNoise) continue
                    val x0 = base.x + gx * step - step * 0.5
                    val z0 = base.z + gz * step - step * 0.5
                    val x1 = x0 + step
                    val z1 = z0 + step
                    val color = when {
                        dist > radius * edgeNoise * 0.78 -> BRIGHT
                        (gx + gz) and 1 == 0 -> MID
                        else -> DEEP
                    }
                    // CCW from above (+Y normal) so backface culling keeps the puddle visible.
                    p.quad(
                        Vec3(x0, base.y, z0),
                        Vec3(x0, base.y, z1),
                        Vec3(x1, base.y, z1),
                        Vec3(x1, base.y, z0),
                        color,
                        alpha,
                    )
                }
            }
        }
    }
}
