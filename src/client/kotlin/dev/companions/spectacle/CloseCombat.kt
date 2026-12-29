package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.animation.PrimaryAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import dev.companions.CastFrame
import dev.companions.Phase
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Signature visual effect for Machamp's Close Combat.
 * The body animation (`animation.companions_machamp.closecombat`, plus `.hold`/`.release` while holding G)
 * is played and canceled automatically by [dev.companions.AttackMotion] and [ChargeUp].
 * Cobblemon's default `closecombat.actor` animation scales `root_part` to 0 for ~2.1 s; we strip that
 * generic hide animation client-side so Machamp stays solid and leads every beat.
 * Timed to the measured `FieldLab official start move=closecombat impact=29 end=77` log line.
 */
object CloseCombat {
    // Hard-pixel Cobblemon 1.8.4 sprite strips read directly from the installed mod, never copied.
    private val FIST = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/fist.png")
    private val BIG_FIST = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/bigfist.png")
    private val HOLLOW_FIST = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/hollowfist.png")
    private val IMPACT_FIGHT = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/impact/impact_fighting.png")
    private val HIT = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/hit.png")
    private val HIT_YELLOW = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/hit_yellow.png")
    private val DASH_BURST = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/dashburst.png")
    private val ROCK = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/large_rock.png")
    private val SMOKE = ResourceLocation.fromNamespaceAndPath("cobblemon", "textures/particle/generic/smoke/smoke.png")

    // Measured ticks from `CHARGE` (`official start move=closecombat impact=29 end=77`).
    private const val PLANT_TICK = 7.2        // 0.36 s: feet plant hard
    private const val COIL_TICK = 34.0        // 1.70 s: deep loaded windup
    private const val HAYMAKER_TICK = 37.2    // 1.86 s: all-body final blow (matches actor_2 beat 1.875 s)
    private const val CRACK_LIFE = 84.0       // ~4.2 s hold + clean fade after haymaker

    // Crack colors: stark dark stone fissure + crisp lighter stone-chip edge bevel (zero glow).
    private const val CRACK_CORE = 0x111114
    private const val CRACK_EDGE = 0x7A7A82
    private const val CRACK_INNER = 0x26262C

    // Accelerating 4-arm punch schedule (exact mirror of tools/blender/machamp_closecombat.py).
    private val PUNCHES = listOf(
        // Wave 1 — heavy readable setup
        Punch(10.0, "hand_primary1",   -0.28,  0.14, 1.00),
        Punch(12.8, "hand_primary2",    0.30,  0.08, 1.00),
        Punch(15.4, "hand_secondary1", -0.22,  0.40, 0.96),
        Punch(18.0, "hand_secondary2",  0.26,  0.34, 0.96),
        // Wave 2 — accelerating
        Punch(19.8, "hand_primary1",   -0.36, -0.06, 0.98),
        Punch(21.4, "hand_primary2",    0.34,  0.22, 0.98),
        Punch(23.0, "hand_secondary1", -0.14,  0.46, 0.95),
        Punch(24.6, "hand_secondary2",  0.38, -0.04, 0.95),
        // Wave 3 — peak barrage (fists remain large & bold so every hand reads clearly)
        Punch(25.8, "hand_primary1",   -0.20,  0.18, 1.00),
        Punch(26.8, "hand_primary2",    0.18,  0.12, 1.00),
        Punch(27.8, "hand_secondary1", -0.32,  0.30, 0.98),
        Punch(28.8, "hand_secondary2",  0.22,  0.26, 0.98),
    )

    // Extra barrage punches unlocked by holding G (more strikes, not bloated fist geometry).
    private val CHARGED_PUNCHES_MID = listOf(
        Punch(22.2, "hand_primary1",   -0.44,  0.36, 1.02),
        Punch(25.2, "hand_secondary2",  0.42,  0.38, 1.02),
        Punch(26.3, "hand_secondary1", -0.40, -0.10, 1.02),
        Punch(27.3, "hand_primary2",    0.40,  0.04, 1.02),
    )
    private val CHARGED_PUNCHES_MAX = listOf(
        Punch(28.3, "hand_primary1",   -0.12,  0.50, 1.05),
        Punch(29.3, "hand_primary2",    0.14, -0.12, 1.05),
    )

    private val casts = linkedMapOf<UUID, Cast>()
    private var level: ClientLevel? = null

    @JvmStatic
    fun register() {
        if (!Stage.enabled) return
        @Suppress("UNCHECKED_CAST")
        val previous = ClientPlayNetworking.unregisterGlobalReceiver(CastFrame.TYPE.id())
            as? ClientPlayNetworking.PlayPayloadHandler<CastFrame>
        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { frame, context ->
            previous?.receive(frame, context)
            if (frame.moveId != "closecombat") return@registerGlobalReceiver
            val world = context.client().level ?: return@registerGlobalReceiver
            if (world !== level) {
                casts.clear()
                level = world
            }
            if (!frame.end.lengthSqr().isFinite()) return@registerGlobalReceiver
            val existing = casts[frame.action]
            if (existing != null) {
                existing.update(frame)
            } else if (!frame.canceled && (frame.phase == Phase.AIM || frame.phase == Phase.CHARGE || frame.phase == Phase.FIRE)) {
                casts[frame.action] = Cast(world, frame)
                if (casts.size > 6) casts.remove(casts.keys.first())
            }
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (mc.level !== level) {
                casts.clear()
                level = mc.level
            }
            if (mc.isPaused) return@register
            casts.values.forEach { it.keepActorVisible() }
            casts.values.removeIf { !it.tick() }
        }
        // Strip Cobblemon's invisible `closecombat.actor` BEFORE entities render so not a single frame disappears.
        WorldRenderEvents.START.register {
            if (casts.isEmpty()) return@register
            casts.values.forEach { it.keepActorVisible() }
        }
        WorldRenderEvents.LAST.register draw@{ ctx ->
            if (casts.isEmpty()) return@draw
            val time = Stage.now + ctx.tickCounter().getGameTimeDeltaPartialTick(false)
            val eye = ctx.camera().position
            val active = casts.values.filter { it.world === ctx.world() && eye.distanceToSqr(it.frame.end) < 64.0 * 64.0 }
            if (active.isEmpty()) return@draw

            // 1. Visual-only stepped cracks radiating on backed blocks (zero block changes, fades cleanly).
            Painter.marks(ctx, light = false) {
                active.forEach { it.paintCracks(this, time) }
            }
            // 2. Hard-pixel Cobblemon sprites (solid depth-writing quads, no soft glow, no magic circles).
            drawStrip(ctx, SMOKE, 6, vertical = true) { put -> active.forEach { it.paintDust(time, put) } }
            drawStrip(ctx, ROCK, 6, vertical = true) { put -> active.forEach { it.paintRocks(time, put) } }
            drawStrip(ctx, HOLLOW_FIST, 6, vertical = false) { put -> active.forEach { it.paintAfterFists(time, put) } }
            drawStrip(ctx, FIST, 5, vertical = true) { put -> active.forEach { it.paintFlurryFists(time, put) } }
            drawStrip(ctx, BIG_FIST, 9, vertical = false) { put -> active.forEach { it.paintBigFist(time, put) } }
            drawStrip(ctx, DASH_BURST, 5, vertical = false) { put -> active.forEach { it.paintDashBurst(time, put) } }
            drawStrip(ctx, HIT, 5, vertical = true) { put -> active.forEach { it.paintHitStars(time, yellow = false, put) } }
            drawStrip(ctx, HIT_YELLOW, 5, vertical = true) { put -> active.forEach { it.paintHitStars(time, yellow = true, put) } }
            drawStrip(ctx, IMPACT_FIGHT, 7, vertical = true) { put -> active.forEach { it.paintFightingImpacts(time, put) } }
        }
    }

    private data class Punch(val tick: Double, val locator: String, val u: Double, val v: Double, val power: Double)
    private data class CrackSeg(val x0: Double, val y0: Double, val x1: Double, val y1: Double, val width: Double, val appearAt: Double)
    private data class Chip(val dir: Vec3, val speed: Double, val gravity: Double, val size: Double, val shade: Int)
    private data class Dust(val off: Vec3, val vel: Vec3, val delay: Double, val life: Double, val size: Double, val shade: Int)

    private class Cast(val world: ClientLevel, var frame: CastFrame) {
        private val bodyScale = actor().moveScale()
        private var startAt: Double? = null
        private var haymakerAt: Double? = null
        private val haymakerFired get() = haymakerAt != null
        private var peakPower: Float = frame.power.coerceIn(0f, 1f)
        private var activePunches: List<Punch> = punchesFor(peakPower)
        private var plantSounded = false
        private var lastPunchSounded = -1
        private var lastActorPos: Vec3 = frame.end
        private var normal = normalizeOrUp(frame.hitNormal)
        private var hasSurfaceNormal = frame.hitNormal.lengthSqr() > 0.05
        private var axes = Painter.basis(normal)
        private val seed = (frame.action.mostSignificantBits xor frame.action.leastSignificantBits).toInt()
        private var cracks = buildCracks(peakPower)
        private var chips = buildChips(peakPower)
        private val plantDust = buildPlantDust()
        private val finishDust = buildFinishDust()

        private fun normalizeOrUp(v: Vec3): Vec3 = if (v.lengthSqr() > 0.1) v.normalize() else Vec3(0.0, 1.0, 0.0)
        private val isWall get() = abs(normal.y) < 0.5

        private fun punchesFor(p: Float): List<Punch> = buildList {
            addAll(PUNCHES)
            if (p >= 0.35f) addAll(CHARGED_PUNCHES_MID)
            if (p >= 0.75f) addAll(CHARGED_PUNCHES_MAX)
        }

        private fun rand(idx: Int): Double {
            var x = seed xor (idx * 0x45D9F3B)
            x = ((x ushr 16) xor x) * 0x45D9F3B
            x = ((x ushr 16) xor x) * 0x45D9F3B
            x = (x ushr 16) xor x
            return (x and 0xFFFF).toDouble() / 65535.0
        }

        private fun isBackedByBlock(): Boolean {
            if (!hasSurfaceNormal) return false
            val behind = BlockPos.containing(frame.end.subtract(normal.scale(0.12)))
            return !world.getBlockState(behind).getCollisionShape(world, behind).isEmpty
        }

        private fun buildCracks(power: Float): List<CrackSeg> {
            val out = mutableListOf<CrackSeg>()
            val reach = 1.0 + 0.42 * power
            val arms = if (power >= 0.6f) 9 else 7
            for (i in 0 until arms) {
                val baseAngle = i * (2.0 * PI / arms) + (rand(10 + i) - 0.5) * 0.42
                val segs = if (power >= 0.6f) 5 else 4
                var cx = 0.0
                var cy = 0.0
                var ang = baseAngle
                for (s in 0 until segs) {
                    val len = (0.28 + rand(20 + i * 5 + s) * 0.24) * (if (s == 0) 0.85 else 1.05) * reach
                    ang += (rand(40 + i * 5 + s) - 0.5) * 0.62
                    val nx = cx + cos(ang) * len
                    val ny = cy + sin(ang) * len
                    val w = ((0.062 - s * 0.011) * (1.0 + 0.16 * power)).coerceAtLeast(0.020)
                    val appear = if (s == 0 && i % 2 == 0) 24.0 else HAYMAKER_TICK + s * 0.45
                    out += CrackSeg(cx, cy, nx, ny, w, appear)
                    if ((s == 1 || s == 2) && rand(70 + i * 3 + s) > (if (power >= 0.5f) 0.28 else 0.40)) {
                        val forkAng = ang + (if (rand(90 + i) > 0.5) 0.68 else -0.68)
                        val flen = (0.22 + rand(110 + i * 3 + s) * 0.18) * reach
                        out += CrackSeg(nx, ny, nx + cos(forkAng) * flen, ny + sin(forkAng) * flen, w * 0.72, HAYMAKER_TICK + 0.9)
                    }
                    cx = nx
                    cy = ny
                }
            }
            return out
        }

        private fun buildChips(power: Float): List<Chip> {
            val count = 16 + (12 * power).toInt()
            return List(count) { i ->
                val a = i * (2.0 * PI / count) + rand(140 + i) * 0.35
                val tang = axes.first.scale(cos(a)).add(axes.second.scale(sin(a)))
                val out = normal.scale(0.65 + rand(160 + i) * 0.75)
                val dir = tang.scale(0.75 + rand(180 + i) * 0.55).add(out).normalize()
                val spd = (0.16 + rand(200 + i) * 0.22) * (1.0 + 0.28 * power)
                val shade = when (i % 3) {
                    0 -> 0xCFCAC4
                    1 -> 0x9C9892
                    else -> 0x7A7570
                }
                Chip(dir, spd, 0.032 + rand(220 + i) * 0.015, 0.17 + rand(240 + i) * 0.10, shade)
            }
        }

        private fun buildPlantDust(): List<Dust> = List(6) { i ->
            val a = i * (2.0 * PI / 6.0) + rand(260 + i) * 0.3
            Dust(
                Vec3(cos(a) * 0.35, 0.08, sin(a) * 0.35),
                Vec3(cos(a) * 0.07, 0.025 + rand(270 + i) * 0.02, sin(a) * 0.07),
                0.0 + rand(280 + i) * 1.2,
                10.0 + rand(290 + i) * 5.0,
                0.24 + rand(300 + i) * 0.08,
                if (i % 2 == 0) 0xD8D4CC else 0xB8B2A8,
            )
        }

        private fun buildFinishDust(): List<Dust> = List(10) { i ->
            val a = i * (2.0 * PI / 10.0) + rand(310 + i) * 0.3
            val tang = axes.first.scale(cos(a)).add(axes.second.scale(sin(a)))
            Dust(
                tang.scale(0.28).add(normal.scale(0.14)),
                tang.scale(0.085 + rand(320 + i) * 0.045).add(normal.scale(0.04)),
                0.0 + rand(330 + i) * 1.6,
                16.0 + rand(340 + i) * 8.0,
                0.30 + rand(350 + i) * 0.14,
                if (i % 3 == 0) 0xE2DDD5 else 0xBEB8AE,
            )
        }

        fun update(next: CastFrame) {
            val prevNormal = normal
            val prevPower = peakPower
            frame = next
            val np = next.power.coerceIn(0f, 1f)
            if (np > peakPower) {
                peakPower = np
                activePunches = punchesFor(peakPower)
                if (startAt == null || prevPower < 0.35f && np >= 0.35f || prevPower < 0.6f && np >= 0.6f) {
                    cracks = buildCracks(peakPower)
                    chips = buildChips(peakPower)
                }
            }
            if (next.hitNormal.lengthSqr() > 0.05) {
                hasSurfaceNormal = true
                val nextNormal = next.hitNormal.normalize()
                if (prevNormal.distanceToSqr(nextNormal) > 0.01) {
                    normal = nextNormal
                    axes = Painter.basis(normal)
                    chips = buildChips(peakPower)
                    cracks = buildCracks(peakPower)
                }
            }
            actor()?.let { lastActorPos = it.position() }
            if (next.phase == Phase.CHARGE && startAt == null && !next.canceled) {
                startAt = Stage.now - next.phaseAge
            }
            if (!next.canceled) keepActorVisible()
        }

        fun keepActorVisible() {
            val entity = actor() ?: return
            val state = entity.delegate as? PosableState ?: return
            // Cobblemon's `animation.closecombat.actor` shrinks `root_part` to [0,0,0] for 2.1 s.
            // Strip only that generic hide animation so our Blender clip stays 100% solid and visible.
            val current = state.activeAnimations
            val kept = current.filterNot(::isCobblemonActorHide)
            if (kept.size != current.size) {
                state.setActiveAnimations(*kept.toTypedArray())
            }
            val primary = state.primaryAnimation
            if (primary != null && isCobblemonActorHide(primary)) {
                state.primaryAnimation = null
            }
        }

        private fun isCobblemonActorHide(active: Any): Boolean {
            val inner = (active as? PrimaryAnimation)?.animation ?: active
            val bedrock = (inner as? BedrockActiveAnimation)?.animation ?: return false
            val name = bedrock.name
            if (name.contains("companions_machamp")) return false
            return name.contains("closecombat.actor") || (name.contains("closecombat") && bedrock.boneTimelines.containsKey("root_part"))
        }

        fun tick(): Boolean {
            val actor = actor()
            if (actor != null) lastActorPos = actor.position()
            if (frame.phase == Phase.CHARGE && startAt == null && !frame.canceled) {
                startAt = Stage.now - frame.phaseAge
            }
            // Cancel mid-flurry (or while holding G) stops immediately: no haymaker, no bigfist, no cracks!
            // Note: on normal move completion (`Phase.DONE`), `Session` also sets `canceled = true`,
            // so once `haymakerFired == true` we intentionally keep the cast alive so cracks & dust fade cleanly.
            if (frame.canceled && !haymakerFired) return false

            val age = startAt?.let { Stage.now - it } ?: return true

            if (!plantSounded && !frame.canceled && age >= PLANT_TICK) {
                plantSounded = true
                world.playLocalSound(
                    lastActorPos.x, lastActorPos.y, lastActorPos.z,
                    SoundEvents.STONE_STEP, SoundSource.NEUTRAL,
                    0.9f, 0.55f, false,
                )
            }

            // Flurry punch hits + micro camera shake.
            if (!frame.canceled) {
                for (i in activePunches.indices) {
                    if (i > lastPunchSounded && age >= activePunches[i].tick) {
                        lastPunchSounded = i
                        val p = targetSpot(activePunches[i])
                        Stage.shake(p, 0.14 + (i / activePunches.size.toDouble()) * 0.12 + 0.08 * peakPower, 2.2)
                        world.playLocalSound(
                            p.x, p.y, p.z,
                            SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.NEUTRAL,
                            0.45f, 0.85f + i * 0.04f, false,
                        )
                    }
                }
            }

            // All-body haymaker boom!
            if (!haymakerFired && !frame.canceled && age >= HAYMAKER_TICK) {
                haymakerAt = Stage.now
                val e = frame.end
                Stage.shake(e, 0.56 + 0.34 * peakPower, 8.0 + 4.0 * peakPower)
                world.playLocalSound(
                    e.x, e.y, e.z,
                    SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL,
                    0.55f + 0.2f * peakPower, 0.52f - 0.08f * peakPower, false,
                )
                world.playLocalSound(
                    e.x, e.y, e.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL,
                    0.65f + 0.25f * peakPower, 0.65f - 0.10f * peakPower, false,
                )
            }

            val sinceBoom = haymakerAt?.let { Stage.now - it } ?: return true
            return sinceBoom <= CRACK_LIFE
        }

        private fun actor(): PokemonEntity? {
            val e = world.getEntity(frame.actorId) as? PokemonEntity ?: return null
            return if (e.uuid == frame.actorUuid && e.isAlive && !e.isInvisible) e else null
        }

        private fun handOrigin(locator: String): Vec3 {
            val a = actor()
            if (a != null) {
                val state = a.delegate as? PosableState
                val loc = state?.locatorStates?.get(locator)?.getOrigin()
                if (loc != null) return loc
                return a.position().add(0.0, a.bbHeight * 0.62, 0.0).add(a.lookAngle.scale(0.5))
            }
            return lastActorPos.add(0.0, 1.15, 0.0)
        }

        private fun targetSpot(p: Punch): Vec3 {
            val lift = if (isBackedByBlock()) normal.scale(0.28) else Vec3.ZERO
            return if (isWall) {
                frame.end.add(axes.first.scale(p.u)).add(axes.second.scale(p.v)).add(lift)
            } else {
                frame.end.add(p.u, 0.42 + p.v * 0.65, p.u * 0.35).add(lift)
            }
        }

        private fun flurryPos(p: Punch, age: Double): Vec3? {
            val start = p.tick - 3.6
            if (age < start || age > p.tick + 1.8) return null
            val t = ((age - start) / 3.6).coerceIn(0.0, 1.0)
            val origin = handOrigin(p.locator)
            val end = targetSpot(p)
            return origin.lerp(end, t * t * (3.0 - 2.0 * t))
        }

        fun paintDust(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            val s = startAt ?: return
            val age = time - s
            if ((haymakerFired || !frame.canceled) && age >= PLANT_TICK) {
                val base = actor()?.position() ?: lastActorPos
                for (d in plantDust) {
                    val da = age - PLANT_TICK - d.delay
                    if (da !in 0.0..d.life) continue
                    val f = (da / d.life).coerceIn(0.0, 0.99)
                    val at = base.add(d.off).add(d.vel.scale(da))
                    val r = d.size * (0.65 + f * 0.7)
                    put(at, r, r, f, 0, d.shade)
                }
            }
            val imp = haymakerAt?.let { time - it } ?: return
            if (imp < 0.0) return
            for (d in finishDust) {
                val da = imp - d.delay
                if (da !in 0.0..d.life) continue
                val f = (da / d.life).coerceIn(0.0, 0.99)
                val at = frame.end.add(d.off).add(d.vel.scale(da))
                val r = d.size * (0.7 + f * 0.75 + 0.15 * peakPower)
                put(at, r, r, f, 0, d.shade)
            }
        }

        fun paintRocks(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (!isBackedByBlock()) return
            val imp = haymakerAt?.let { time - it } ?: return
            if (imp !in 0.0..20.0) return
            val f = (imp / 20.0).coerceIn(0.0, 0.99)
            for (c in chips) {
                val at = frame.end
                    .add(normal.scale(0.18))
                    .add(c.dir.scale(c.speed * imp * 3.6))
                    .subtract(0.0, 0.5 * c.gravity * imp * imp * 1.9, 0.0)
                val r = c.size * (1.0 - f * 0.35)
                put(at, r, r, f, (imp.toInt() + c.shade) and 3, c.shade)
            }
        }

        fun paintFlurryFists(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (frame.canceled && !haymakerFired) return
            val s = startAt ?: return
            val age = time - s
            if (age < 6.0 || age > COIL_TICK) return
            for ((i, p) in activePunches.withIndex()) {
                val at = flurryPos(p, age) ?: continue
                val life = ((age - (p.tick - 3.6)) / 5.4).coerceIn(0.0, 0.99)
                val r = bodyScale * (0.33 + 0.07 * p.power)
                val tint = if (i >= 12) 0xFFE6A8 else if (i >= 8) 0xFFF2D4 else 0xFFFFFF
                put(at, r, r, life, 0, tint)
            }
        }

        fun paintAfterFists(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (frame.canceled && !haymakerFired) return
            val s = startAt ?: return
            val age = time - s
            if (age < 6.0 || age > COIL_TICK) return
            for (p in activePunches) {
                // Crisp white-outlined afterimage trailing 1.5 ticks behind the solid fist.
                val at = flurryPos(p, age - 1.5) ?: continue
                val life = ((age - 1.5 - (p.tick - 3.6)) / 5.4).coerceIn(0.0, 0.99)
                val r = bodyScale * (0.30 + 0.05 * p.power)
                put(at, r, r, (life * 0.9).coerceIn(0.0, 0.95), 0, 0xE8EEF8)
            }
        }

        fun paintBigFist(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (frame.canceled && !haymakerFired) return
            val s = startAt ?: return
            val imp = haymakerAt?.let { time - it } ?: (time - s - HAYMAKER_TICK)
            val end = frame.end.add(normal.scale(if (isBackedByBlock()) 0.34 else 0.16))
            if (imp in -1.6..10.5) {
                val at = if (imp < 0.0) {
                    val t = ((imp + 1.6) / 1.6).coerceIn(0.0, 1.0)
                    handOrigin("hand_primary1").lerp(end, t * t)
                } else {
                    end
                }
                val f = when {
                    imp < 0.0 -> 0.0
                    imp < 1.8 -> 0.05
                    imp < 3.8 -> 0.14
                    else -> (0.22 + (imp - 3.8) / 6.7 * 0.77).coerceIn(0.0, 0.99)
                }
                val r = bodyScale * (if (imp < 0.0) 0.66 else 0.86 + imp / 10.5 * 0.26)
                put(at, r, r, f, 0, 0xFFFFFF)
            }
            // Charged double-impact echo blow (staggered comic shock fist instead of inflating one sprite).
            if (peakPower >= 0.6f) {
                val echo = imp - 2.4
                if (echo in 0.0..8.5) {
                    val f = when {
                        echo < 1.5 -> 0.14
                        else -> (0.22 + (echo - 1.5) / 7.0 * 0.77).coerceIn(0.0, 0.99)
                    }
                    val offset = axes.first.scale(0.32).add(axes.second.scale(0.28)).add(normal.scale(0.10))
                    val r = 0.74 + (echo / 8.5) * 0.24
                    put(end.add(offset), r, r, f, 0, 0xFFE8A6)
                }
            }
        }

        fun paintDashBurst(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            val imp = haymakerAt?.let { time - it } ?: return
            if (imp !in 0.0..7.5) return
            val f = (imp / 7.5).coerceIn(0.0, 0.99)
            val at = frame.end.add(normal.scale(if (isBackedByBlock()) 0.22 else 0.10))
            val r = 1.15 + f * (0.90 + 0.35 * peakPower)
            put(at, r, r, f, 0, 0xFFFFFF)
        }

        fun paintHitStars(time: Double, yellow: Boolean, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (frame.canceled && !haymakerFired) return
            val s = startAt ?: return
            val age = time - s
            for ((i, p) in activePunches.withIndex()) {
                if ((i % 2 == 1) != yellow) continue
                val da = age - p.tick
                if (da !in 0.0..4.5) continue
                val f = (da / 4.5).coerceIn(0.0, 0.99)
                val at = targetSpot(p).add(normal.scale(0.08))
                val r = 0.36 + f * 0.24
                put(at, r, r, f, i and 3, 0xFFFFFF)
            }
        }

        fun paintFightingImpacts(time: Double, put: (Vec3, Double, Double, Double, Int, Int) -> Unit) {
            if (frame.canceled && !haymakerFired) return
            val s = startAt ?: return
            val age = time - s
            for ((i, p) in activePunches.withIndex()) {
                if (i % 3 != 0) continue
                val da = age - p.tick
                if (da !in 0.0..5.5) continue
                val f = (da / 5.5).coerceIn(0.0, 0.99)
                val at = targetSpot(p).add(normal.scale(0.12))
                val r = 0.32 + f * 0.22
                put(at, r, r, f, 0, 0xFFFFFF)
            }
            val imp = haymakerAt?.let { time - it } ?: return
            if (imp in 0.0..9.0) {
                val f = (imp / 9.0).coerceIn(0.0, 0.99)
                val at = frame.end.add(normal.scale(if (isBackedByBlock()) 0.26 else 0.14))
                val r = 0.85 + f * (0.55 + 0.25 * peakPower)
                put(at, r, r, f, 0, 0xFFFFFF)
            }
        }

        fun paintCracks(p: Painter, time: Double) {
            // Never float cracks in mid-air on a mob hit, and never show cracks on a canceled flurry.
            if (!isBackedByBlock() || (!haymakerFired && frame.canceled)) return
            val s = startAt ?: return
            val age = time - s
            if (age < 24.0) return
            val imp = haymakerAt?.let { time - it }
            if (imp != null && imp > CRACK_LIFE) return
            val alpha = when {
                imp == null -> 0.60
                imp < 36.0 -> 1.0
                else -> (1.0 - (imp - 36.0) / (CRACK_LIFE - 36.0)).coerceIn(0.0, 1.0)
            }
            if (alpha <= 0.01) return
            val out = frame.end.add(normal.scale(0.028))
            val u = axes.first
            val v = axes.second

            if (imp != null && imp >= 0.0) {
                val pitR = 0.26 + 0.08 * peakPower
                paintStepBox(p, out, u, v, pitR, CRACK_CORE, 0.92 * alpha)
                paintStepBox(p, out.add(normal.scale(0.001)), u, v, pitR * 0.62, 0x09090B, 0.96 * alpha)
            }

            // Jagged hard-pixel radiating crack segments (dark fissure + crisp stone-chip edge bevel).
            for (seg in cracks) {
                if (age < seg.appearAt && imp == null) continue
                val a = out.add(u.scale(seg.x0)).add(v.scale(seg.y0))
                val b = out.add(u.scale(seg.x1)).add(v.scale(seg.y1))
                val dx = seg.x1 - seg.x0
                val dy = seg.y1 - seg.y0
                val len = hypot(dx, dy).coerceAtLeast(0.001)
                val perp = u.scale(-dy / len).add(v.scale(dx / len))
                val ew = perp.scale(seg.width * 1.55)
                val cw = perp.scale(seg.width * 0.88)
                p.quad(a.subtract(ew), a.add(ew), b.add(ew.scale(0.75)), b.subtract(ew.scale(0.75)), CRACK_EDGE, 0.70 * alpha)
                val coreOff = normal.scale(0.002)
                p.quad(
                    a.add(coreOff).subtract(cw),
                    a.add(coreOff).add(cw),
                    b.add(coreOff).add(cw.scale(0.72)),
                    b.add(coreOff).subtract(cw.scale(0.72)),
                    CRACK_CORE, 0.96 * alpha,
                )
            }
            if (imp != null && imp >= 0.0) {
                paintStepBox(p, out.add(normal.scale(0.003)).add(u.scale(0.11)).add(v.scale(-0.08)), u, v, 0.09, CRACK_INNER, 0.88 * alpha)
            }
        }

        private fun paintStepBox(p: Painter, c: Vec3, u: Vec3, v: Vec3, r: Double, col: Int, alpha: Double) {
            val w = r * 0.65
            p.quad(
                c.subtract(u.scale(r)).subtract(v.scale(w)),
                c.add(u.scale(r)).subtract(v.scale(w)),
                c.add(u.scale(r)).add(v.scale(w)),
                c.subtract(u.scale(r)).add(v.scale(w)),
                col, alpha,
            )
            p.quad(
                c.subtract(u.scale(w)).subtract(v.scale(r)),
                c.add(u.scale(w)).subtract(v.scale(r)),
                c.add(u.scale(w)).add(v.scale(r)),
                c.subtract(u.scale(w)).add(v.scale(r)),
                col, alpha,
            )
        }
    }

    private fun drawStrip(
        ctx: WorldRenderContext,
        texture: ResourceLocation,
        frames: Int,
        vertical: Boolean,
        emit: ((Vec3, Double, Double, Double, Int, Int) -> Unit) -> Unit,
    ) {
        val cam = ctx.camera()
        val eye = cam.position
        val u = Vec3(cam.leftVector).scale(-1.0)
        val v = Vec3(cam.upVector)
        val out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
        var any = false
        emit { at, rx, ry, age, turn, rgb ->
            if (age !in 0.0..1.0 || eye.distanceToSqr(at) < 0.25) return@emit
            any = true
            val frame = (age * frames).toInt().coerceAtMost(frames - 1)
            val rr = rgb shr 16 and 255
            val gg = rgb shr 8 and 255
            val bb = rgb and 255
            for (i in 0..3) {
                val k = (i + turn) and 3
                val x = if (i == 1 || i == 2) 1 else 0
                val y = if (i >= 2) 1 else 0
                val tx = if (k == 1 || k == 2) 1f else 0f
                val ty = if (k >= 2) 0f else 1f
                val p = at.add(u.scale((x * 2 - 1) * rx)).add(v.scale((y * 2 - 1) * ry))
                val vert = out.addVertex((p.x - eye.x).toFloat(), (p.y - eye.y).toFloat(), (p.z - eye.z).toFloat())
                    .setColor(rr, gg, bb, 255)
                if (vertical) vert.setUv(tx, (frame + ty) / frames)
                else vert.setUv((frame + tx) / frames, ty)
            }
        }
        if (!any) return
        val mesh = out.build() ?: return
        val view = RenderSystem.getModelViewStack()
        view.pushMatrix()
        view.identity().mul(ctx.positionMatrix())
        RenderSystem.applyModelViewMatrix()
        RenderSystem.disableBlend()
        RenderSystem.depthMask(true)
        RenderSystem.enableDepthTest()
        RenderSystem.disableCull()
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader)
        RenderSystem.setShaderTexture(0, texture)
        BufferUploader.drawWithShader(mesh)
        RenderSystem.enableCull()
        view.popMatrix()
        RenderSystem.applyModelViewMatrix()
    }
}
