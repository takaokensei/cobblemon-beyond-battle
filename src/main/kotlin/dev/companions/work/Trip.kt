package dev.companions.work

import net.minecraft.world.level.block.state.BlockState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.AwayPartners
import dev.companions.CarriedDrop
import dev.companions.Gather
import dev.companions.PartnerOrder
import dev.companions.Stride
import dev.companions.action.MoveSpec
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A partner goes to a far target by itself, works there and comes back with the result. Flyers fly over the land and
 * the others run. Only the server moves it. The items stay real entities in the world the whole time.
 */
class Trip(
    val owner: ServerPlayer,
    val actor: PokemonEntity,
    val what: Gather,
    val job: FieldPlan.Ready,
    place: Place,
    /** Targets of this same order that could not be reached. */
    val skipped: List<BlockPos> = emptyList(),
) {
    /** Where the partner works. It floats there when there is no ground to stand on. */
    class Place(val at: Vec3, val inAir: Boolean)

    enum class Leg { GO, WORK, PICK, BACK }

    private enum class Flight { GROUND, CROUCH, AIR }

    var leg = Leg.GO
        private set
    private var stand = place.at
    private var hovers = place.inAir
    private val world = owner.serverLevel()
    private val bag = mutableListOf<ItemEntity>()
    private var ticks = 0
    private var flight = Flight.GROUND
    private var flightTicks = 0
    private var speed = 0.0
    private var climb = 0.0
    private var landing = false
    /** Where a runner passed on the way out. It goes home along the same places. */
    private val trail = ArrayDeque<Vec3>()
    private val kicksDust = actor.pokemon.species.resourceIdentifier.path in CLIPS
    private var clipUntil = 0
    private var stride: Stride? = null
    private var pushedOff = false
    private var braked = false
    private var braking = 0
    private var beat = 0
    private var missed = 0
    private var boosted = false
    private var best = Double.MAX_VALUE
    private var stuck = 0
    private var ended = false
    /** It could not get to the target. Another one may be easier. */
    var lost = false
        private set
    private val target = Vec3.atCenterOf(job.work.hit.blockPos)

    init {
        dev.companions.PartnerMind.yieldToOrder(actor)
        AwayPartners.set(actor.uuid, true)
        if (java.lang.Boolean.getBoolean("companions.trace")) dev.companions.LOG.info("FieldLab trip {} to {} stand {}", what, job.work.hit.blockPos, stand)
    }

    /** Fast species are faster. About 14 to 24 blocks per second. */
    private val topSpeed = (0.7 + actor.pokemon.speed / 500.0).coerceAtMost(1.2)

    /** False once the trip is over. Called on the server thread before entity AI. */
    fun tick(startWork: (Trip) -> Boolean): Boolean {
        if (ended) return false
        // Any monster close by made Cobblemon's own melee take over and end the trip. A trainer in danger still comes first.
        val alarm = leg == Leg.GO && owner.distanceTo(actor) < ALARM_RANGE && dev.companions.Defense.inDanger(owner)
        if (!alarm) dev.companions.Defense.holdBack(actor)
        if (alarm || owner.level() !== world || !PartnerOrder.ready(owner, actor)) return finish("trip_stopped")
        ticks++
        if (kicksDust && (leg == Leg.GO || leg == Leg.BACK)) groundContact()
        bag.removeIf { !it.isAlive || it.item.isEmpty }
        bag.forEachIndexed(::carry)
        when (leg) {
            Leg.GO -> if (remember() || closeEnough() || travel(stand, 1.2)) {
                next(Leg.WORK)
                if (!startWork(this)) {
                    lost = true // The move could not start from here, so another tree or rock is next.
                    trace("could not start the move")
                    return finish(null)
                }
            }
            Leg.WORK -> if (flight == Flight.AIR) float() else hold(actor)
            Leg.PICK -> {
                val drops = drops()
                if (ticks < 12) { if (flight == Flight.AIR) float() else hold(actor); return true } // The items have to land first.
                val closest = drops.minByOrNull { it.distanceToSqr(actor) }
                if (flight == Flight.AIR && closest != null && ticks <= 60 && closest.distanceTo(actor) > 2.2 + actor.bbWidth / 2) {
                    // Down to what fell off the ledge.
                    fly(closest.position(), hypot(closest.x - actor.x, closest.z - actor.z))
                    return true
                }
                if (closest == null) next(Leg.BACK)
                else if (what != Gather.WOOD || closest.distanceTo(actor) < 1.6 + actor.bbWidth / 2 || ticks > 60) {
                    // It never steps into the hole that it dug.
                    halt()
                    for (item in drops) { (item as CarriedDrop).companionsCarry(true); bag += item }
                    next(Leg.BACK)
                } else walk(closest.position())
            }
            Leg.BACK -> {
                val step = if (actor.canFly() || owner.distanceTo(actor) < 14) null else trail.lastOrNull()
                if (step != null) {
                    val here = actor.position().distanceTo(step) < 2.5
                    if (here || stuck > 60) {
                        trail.removeLast()
                        best = Double.MAX_VALUE
                        stuck = 0
                        if (!here && ++missed == 2) goHome()
                    }
                    else travel(step, 1.0)
                } else if (travel(beside(), 1.6)) return deliver()
            }
        }
        // Apply after the path refresh. Keep the same navigator and collision handling.
        if (kicksDust && !ended && (leg == Leg.GO || leg == Leg.BACK) && !actor.navigation.isDone) {
            val pace = if (actor.onGround() && !actor.isInWater && stuck < 8) runPace() else 1.6
            actor.navigation.setSpeedModifier(pace)
        }
        return true
    }

    private fun remember(): Boolean {
        if (actor.onGround() && (trail.isEmpty() || trail.last().distanceTo(actor.position()) > 6)) trail += actor.position()
        return false
    }

    /** The exact spot does not matter when the target is in reach and in sight, such as when a path ends on a ledge. */
    private fun closeEnough(): Boolean {
        val far = actor.position().distanceTo(target)
        if (flight != Flight.GROUND || stuck < 15 || !actor.onGround() || far > minOf(6.5, job.spec.maxRange - 0.3) || far < maxOf(1.5, job.spec.minRange + 0.4)) return false
        return sees(world, actor, actor.position(), job.work.hit).also { if (it) halt() }
    }

    /** The move at the target is over. */
    fun worked(done: Boolean) {
        if (done) next(Leg.PICK)
        else { lost = true; stop() }
    }

    private fun next(to: Leg) {
        stride = null
        braking = 0
        beat = 0
        clipUntil = 0
        pushedOff = false
        braked = false
        if (flight == Flight.AIR) { landing = false; boosted = false; flightTicks = 0 }
        leg = to
        ticks = 0
        best = Double.MAX_VALUE
        stuck = 0
    }

    private fun drops() = world.getEntitiesOfClass(ItemEntity::class.java, AABB(target, target).inflate(4.5).expandTowards(0.0, -16.0, 0.0)) { // Down a ravine too.
        it.isAlive && !it.item.isEmpty && !(it as CarriedDrop).companionsCarried() && (it as CarriedDrop).companionsAllows(owner.uuid) &&
            it.tickCount < 200
    }

    /** A spot next to the trainer, on the side the partner comes from, so it never lands on their head. */
    private fun beside(): Vec3 {
        val from = actor.position().subtract(owner.position()).multiply(1.0, 0.0, 1.0)
        val gap = 1.4 + actor.bbWidth / 2
        if (from.lengthSqr() < 0.01) return actor.position()
        val spot = owner.position().add(from.normalize().scale(gap))
        val floor = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.x.toInt(), spot.z.toInt()).toDouble()
        return if (kotlin.math.abs(floor - owner.y) < 3 && owner.onGround()) Vec3(spot.x, floor, spot.z) else Vec3(spot.x, owner.y, spot.z)
    }

    private fun trace(what: String) {
        if (java.lang.Boolean.getBoolean("companions.trace")) dev.companions.LOG.info("FieldLab trip {} {}", leg, what)
    }

    // ---- moving ----

    private fun openSky(at: Vec3) = world.canSeeSky(BlockPos.containing(at.x, at.y + 0.5, at.z))

    /** Nothing but leaves overhead. A tree's crown does not keep a flyer on the ground, a roof or a cave does. */
    private fun canRise(at: Vec3): Boolean {
        val spot = BlockPos.containing(at.x, at.y + 0.5, at.z)
        return world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.x, spot.z) <= spot.y
    }

    /** True on arrival. */
    private fun travel(goal: Vec3, near: Double): Boolean {
        val flat = hypot(goal.x - actor.x, goal.z - actor.z)
        val patience = if (leg == Leg.GO && flight == Flight.GROUND) 100 else 200
        if (!watch(actor.position().distanceTo(goal), patience)) {
            lost = leg == Leg.GO
            if (!lost && !ended) {
                goHome()
                return true
            }
            stop()
            return false
        }
        val floats = leg == Leg.GO && hovers
        if (leg == Leg.GO && !hovers && actor.canFly() && stuck == (if (flight == Flight.AIR) 30 else 60)) {
            // It cannot get down to that place. Work from the air instead.
            hoverNear(world, actor, job.work.hit, job.spec)?.let {
                trace("no way down, hovers at $it")
                stand = it
                hovers = true
                best = Double.MAX_VALUE
                stuck = 0
                return false
            }
        }
        if (flight == Flight.GROUND && stuck in 30..90 && stuck % 20 == 10 && (actor.onGround() || actor.isInWater)) hop(goal)
        if (flight == Flight.GROUND) {
            if (!floats && flat <= near + actor.bbWidth / 2 && kotlin.math.abs(goal.y - actor.y) < 1.3 && (leg != Leg.GO || settled(flat))) { halt(); return true }
            if (flat < 7 && !floats || !actor.canFly() || !canRise(actor.position()) || !canRise(goal)) {
                if (ticks % 10 == 1) trace("walk flat=%.1f riseHere=%s riseThere=%s".format(flat, canRise(actor.position()), canRise(goal)))
                walk(if (flat > 14) onTheWay(goal, flat) else goal)
                return false
            }
            halt()
            flight = Flight.CROUCH
            flightTicks = 0
            landing = false
            boosted = false
            trace("rises flat=%.1f sky here=%s there=%s".format(flat, openSky(actor.position()), openSky(goal)))
            play("takeoff")
        }
        return fly(goal, flat, floats)
    }

    /** Below a ledge, behind a corner or in the middle of a hop it is near its place, but still has to take the last steps. */
    private fun settled(flat: Double) = (actor.onGround() || actor.isInWater) &&
        (flat < 0.5 || stuck > 20 || actor.eyePosition.distanceTo(target) > job.spec.minRange + 0.3 && sees(world, actor, actor.position(), job.work.hit))

    /** Stays in the air at the place where it works. */
    private fun float() {
        still()
        actor.setFlying(true)
        actor.isNoGravity = true
        actor.fallDistance = 0f
        speed = 0.0
        climb = 0.0
        if (ticks % archetype().soundInterval == 0) sound(archetype().cruiseVolume, 0.95f + world.random.nextFloat() * 0.15f)
    }

    /** Like Cobblemon does with a partner that fell behind. What it carries is never left there. */
    private fun goHome() {
        val home = beside()
        trace("teleport home")
        if (flight != Flight.GROUND) land()
        actor.teleportTo(home.x, home.y, home.z)
        bag.forEachIndexed(::carry)
    }

    /** Over a ledge that the path does not cross. */
    private fun hop(goal: Vec3) {
        val to = goal.subtract(actor.position()).multiply(1.0, 0.0, 1.0)
        val push = if (to.lengthSqr() < 0.01) Vec3.ZERO else to.normalize().scale(0.32)
        actor.navigation.stop()
        actor.deltaMovement = Vec3(push.x, 0.58, push.z)
        actor.hasImpulse = true
    }

    /** A point 14 blocks ahead, on the ground when the partner is under the sky. After a while without progress, more to one side. */
    private fun onTheWay(goal: Vec3, flat: Double): Vec3 {
        val side = when { stuck < 25 -> 0.0; stuck < 55 -> 0.9; else -> -0.9 }
        val turn = atan2(goal.z - actor.z, goal.x - actor.x) + side
        val x = actor.x + cos(turn) * minOf(14.0, flat)
        val z = actor.z + sin(turn) * minOf(14.0, flat)
        val y = if (openSky(actor.position())) world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, kotlin.math.floor(x).toInt(), kotlin.math.floor(z).toInt()).toDouble()
        else actor.y + (goal.y - actor.y) * 14 / flat
        return Vec3(x, y, z)
    }

    /** Gives up when it has not come closer for this many ticks. */
    private fun watch(distance: Double, patience: Int): Boolean {
        if (distance < best - 0.5) { best = distance; stuck = 0 } else stuck++
        return stuck < patience
    }

    private fun fly(goal: Vec3, flat: Double, floats: Boolean = false): Boolean {
        flightTicks++
        still()
        val dir = Vec3(goal.x - actor.x, 0.0, goal.z - actor.z).let { if (it.lengthSqr() > 1e-4) it.normalize() else Vec3.ZERO }
        turn(dir, if (flight == Flight.CROUCH) 22f else 12f)
        if (flight == Flight.CROUCH) {
            if (flightTicks < CROUCH_TICKS) return false
            flight = Flight.AIR
            flightTicks = 0
            climb = 0.55
            speed = 0.1
            wind(0.8)
        }
        actor.setFlying(true)
        actor.isNoGravity = true
        actor.fallDistance = 0f
        // Push off, gather height, then beat the wings hard and shoot forward.
        if (!boosted && flightTicks >= BOOST_AT && flat > 8) {
            boosted = true
            play("boost")
            wind(1.0)
        }
        val top = if (flat < 14 && !boosted) 0.45 else if (boosted) topSpeed else 0.4
        val brake = 0.10 + flat * 0.085
        val wanted = minOf(top, brake)
        speed += (wanted - speed).coerceIn(-0.10, if (boosted) 0.16 else 0.05)
        val archetype = archetype()
        val wingWidth = actor.bbWidth.toDouble()
        if (flightTicks % FlightArchetype.soundInterval(archetype, wingWidth) == 0) {
            val pitch = FlightArchetype.soundPitch(archetype, wingWidth)
            sound(archetype.cruiseVolume, pitch * (0.95f + world.random.nextFloat() * 0.15f))
        }

        val cruise = maxOf(ridge(dir, flat) + 4.5, goal.y + 2)
        val height = when {
            flat < 1.0 -> goal.y
            flat < 7.0 -> minOf(cruise, goal.y + flat * 0.9)
            else -> cruise
        }
        if (!floats && !landing && flightTicks > 10 && flat < 6.0) { landing = true; play("landing") }
        val rise = ((height - actor.y) * 0.16).coerceIn(-0.42, 0.55)
        climb += (rise - climb).coerceIn(-0.09, 0.09)
        // Wedged between trunks and branches. Only leaves are over its middle, so it can always leave straight up.
        val wedged = stuck > WEDGED && height > actor.y + 0.5 && canRise(actor.position())
        val step = if (wedged) Vec3(0.0, 0.3, 0.0) else Vec3(dir.x * minOf(speed, flat), climb, dir.z * minOf(speed, flat))
        val leaves = wedged || throughLeaves(step)
        actor.noPhysics = leaves
        actor.move(MoverType.SELF, if (actor.horizontalCollision && !leaves) step.with(Direction.Axis.Y, 0.4) else step)
        actor.noPhysics = false
        settle()
        actor.hasImpulse = true
        if (floats) return (flat < 0.6 && kotlin.math.abs(actor.y - goal.y) < 0.4).also { if (it) { trace("hovers"); float() } }
        val down = !leaves && actor.onGround() || actor.y - goal.y < 0.25
        if (flat < 1.0 && down || flightTicks > 20 && flat < 3.0 && !leaves && actor.onGround()) {
            land()
            // On a ledge above the place, the rest of the way is on foot.
            return leg == Leg.BACK || kotlin.math.abs(goal.y - actor.y) < 1.3
        }
        return false
    }

    /** Leaves do not stop a big flyer, and its wings may brush a trunk. Its body never goes through anything but leaves. */
    private fun throughLeaves(step: Vec3): Boolean {
        val slim = ((actor.bbWidth - 0.7) / 2).coerceAtLeast(0.0)
        fun reach(margin: Double) = actor.boundingBox.inflate(-margin, 0.0, -margin).expandTowards(step).inflate(0.05)
            .let { if (step.y > 0) it.setMinY(actor.y + 0.1) else it } // The ground it leaves is not in the way.
        val box = reach(slim)
        val wide = reach(0.0)
        // A wing that touches leaves stops the whole body, long before the middle of it gets there.
        val leaf = BlockPos.betweenClosed(BlockPos.containing(wide.minX, wide.minY, wide.minZ), BlockPos.containing(wide.maxX, wide.maxY, wide.maxZ))
            .firstOrNull { world.getBlockState(it).`is`(BlockTags.LEAVES) }?.let(world::getBlockState) ?: return false
        for (at in BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            val state = world.getBlockState(at)
            if (!state.`is`(BlockTags.LEAVES) && !state.getCollisionShape(world, at).isEmpty) return false
        }
        world.sendParticles(BlockParticleOption(ParticleTypes.BLOCK, leaf), actor.x, actor.y + actor.bbHeight / 2, actor.z, 6, 0.8, 0.6, 0.8, 0.05)
        return true
    }

    /** The highest ground on the next part of the way, trees included. */
    private fun ridge(dir: Vec3, flat: Double): Double {
        var top = Double.NEGATIVE_INFINITY
        var ahead = 0.0
        while (ahead <= minOf(flat, 18.0)) {
            val x = (actor.x + dir.x * ahead).toInt()
            val z = (actor.z + dir.z * ahead).toInt()
            top = maxOf(top, world.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z).toDouble())
            ahead += 3.0
        }
        return top
    }

    private fun land() {
        if (flight == Flight.AIR) wind(0.5)
        flight = Flight.GROUND
        actor.setFlying(false)
        actor.isNoGravity = false
        actor.fallDistance = 0f
        actor.deltaMovement = Vec3.ZERO
        speed = 0.0
    }

    private fun turn(dir: Vec3, step: Float) {
        if (dir == Vec3.ZERO) return
        val yaw = Math.toDegrees(atan2(-dir.x, dir.z)).toFloat()
        val next = dev.companions.AimGeometry.stepAngle(actor.yBodyRot, yaw, step)
        actor.yRot = next
        actor.yBodyRot = next
        actor.yHeadRot = next
        actor.xRot = 0f
    }

    /** An old goal of its own move control would pull it back there on every tick. */
    private fun settle() {
        if (actor.moveControl.hasWanted()) actor.moveControl.setWantedPosition(actor.x, actor.y, actor.z, 0.0)
    }

    private fun still() {
        actor.navigation.stop()
        settle()
        hold(actor)
        actor.brain.eraseMemory(MemoryModuleType.LOOK_TARGET)
        actor.deltaMovement = Vec3.ZERO
        actor.zza = 0f
        actor.xxa = 0f
    }

    private fun walk(goal: Vec3) {
        if (ticks % 8 != 1 && !actor.navigation.isDone) return
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.6f, 0), 12L)
        actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.6)
        PartnerOrder.passTrainer(actor, owner)
    }

    private fun halt() {
        still()
        actor.speed = 0f
    }

    // ---- what others see and hear ----

    // Measure from the arrival radius, never from an intermediate breadcrumb on the way back.
    private fun runGap(): Double = if (leg == Leg.GO)
        actor.position().distanceTo(stand) - 1.2 - actor.bbWidth / 2
    else actor.distanceTo(owner) - 3.0 - actor.bbWidth

    /** A short push into the run, then ease out over the last few blocks. No attribute changes. */
    private fun runPace(): Double {
        val launch = (ticks / 8.0).coerceAtMost(1.0)
        val approach = (runGap() / 4.5).coerceIn(0.0, 1.0)
        val t = minOf(launch, approach)
        return 0.76 + 1.02 * t * t * (3.0 - 2.0 * t)
    }

    private fun groundContact() {
        if (!actor.onGround() || actor.isInWater || flight != Flight.GROUND) {
            stride = null
            return
        }
        if (clipUntil == 0 && runGap() > 4.0) {
            play("start")
            clipUntil = ticks + 8
        }
        val feet = stride ?: Stride(actor.x, actor.z).also { stride = it }
        val step = feet.advance(actor.x, actor.z, actor.bbWidth.toDouble(), false) ?: return
        val gap = runGap()
        if (gap > 6.0 && braked) { // The trainer moved away.
            braked = false
            braking = 0
        }
        val start = !pushedOff
        val stop = !start && gap <= 4.0
        if (!stop && gap > 4.0 && ticks >= clipUntil) {
            play("gallop")
            clipUntil = ticks + 12
        }
        if (stop && braking >= 4) return

        // Hind pair, two staggered front contacts, then suspension. Distance advances the cycle.
        val phase = if (start || stop) 0 else beat++ % 4
        if (phase == 3) return
        val forward = Vec3(step.forwardX, 0.0, step.forwardZ)
        val side = Vec3(-step.forwardZ, 0.0, step.forwardX)
        val reach = actor.bbWidth * 0.32
        val center = actor.position().add(forward.scale(if (stop || phase != 0) reach else -reach))
        val strength = when {
            start -> 1.0
            stop -> 1.0 - braking * 0.22
            phase == 0 -> 0.34
            else -> 0.18
        }
        var support: BlockState? = null
        for (sign in -1..1 step 2) {
            if (phase != 0 && sign != step.side) continue
            val foot = center.add(side.scale(sign * actor.bbWidth * if (stop) 0.37 else 0.29))
            val hit = world.clip(ClipContext(foot.add(0.0, 0.20, 0.0), foot.add(0.0, -0.25, 0.0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, actor))
            if (hit.type != HitResult.Type.BLOCK || hit.direction != Direction.UP) continue
            val floor = world.getBlockState(hit.blockPos)
            if (!floor.fluidState.isEmpty) continue
            support = floor
            val at = hit.location.add(0.0, 0.07, 0.0)
            val outward = side.scale(sign.toDouble())
            val drift = if (stop) outward.scale(0.24).add(forward.scale(0.12))
                else forward.scale(-0.28).add(outward.scale(0.10))
            kick(at, hit.blockPos, floor, drift, strength, start || stop)
        }
        val floor = support ?: return
        pushedOff = true
        if (stop) braking++
        if (stop && !braked) {
            braked = true
            play("brake")
            clipUntil = ticks + 9
        }
        val accent = start || stop && braking == 1
        trace(when {
            start -> "push-off"
            stop && accent -> "catch"
            stop -> "skid"
            else -> "stride"
        })
        if (actor.isSilent || !accent && (stop || phase != 0)) return
        val sound = if (accent) floor.soundType.fallSound else floor.soundType.stepSound
        val pitch = if (stop) 0.72f else if (start) 1.08f else 0.92f
        world.playSound(null, center.x, center.y, center.z, sound, SoundSource.NEUTRAL,
            if (accent) 0.55f else 0.28f, pitch)
    }

    /** Short chips stay on the surface. A wider fan of grit follows the direction of the kick. */
    private fun kick(at: Vec3, block: BlockPos, floor: BlockState, drift: Vec3, strength: Double, accent: Boolean) {
        val debris = BlockParticleOption(ParticleTypes.BLOCK, floor)
        world.sendParticles(debris, at.x, at.y, at.z, (16 * strength).toInt(), 0.09, 0.035, 0.09, 0.065 * strength)
        if (!accent) return
        val rgb = floor.getMapColor(world, block).col
        // Lift the surface colour with a little dry earth, avoiding a white cloud on every step.
        fun shade(shift: Int, earth: Float) = ((rgb shr shift) and 255) / 255f * 0.55f + earth * 0.45f
        val grit = DustParticleOptions(Vector3f(shade(16, 0.88f), shade(8, 0.74f), shade(0, 0.53f)),
            (1.1 + strength * 0.85).toFloat())
        val plume = at.add(drift.scale(0.85))
        world.sendParticles(grit, plume.x, plume.y + 0.06, plume.z, (10 * strength).toInt(),
            0.16 * strength, 0.07, 0.16 * strength, 0.02)
        if (strength >= 0.55) {
            // Count zero preserves the velocity. A single low puff follows each strong contact.
            world.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, drift.x, 0.035, drift.z, strength)
        }
    }

    private fun typeIds(): List<String> = actor.pokemon.types.map { it.showdownId }

    private fun archetype(): FlightArchetype =
        FlightArchetype.of(actor.pokemon.species.resourceIdentifier.path, typeIds())

    /** Bespoke clip for hero species, or the species' reusable flight archetype clip on top of its pose. */
    private fun play(clip: String) {
        trace(clip)
        val species = actor.pokemon.species.resourceIdentifier.path
        // A primary clip owns the legs. Adding the regular walk on top would move planted feet.
        val expr = if (species in CLIPS && flight == Flight.GROUND)
            "q.bedrock_primary('companions_$species', '$clip')"
        else FlightArchetype.animationRef(species, typeIds(), clip)
        PlayPosableAnimationPacket(actor.id, setOf(expr), emptyList())
            .sendToPlayers(PlayerLookup.tracking(actor))
    }

    private fun wind(strength: Double) {
        val arch = archetype()
        val count = (18 * strength).toInt()
        when (arch) {
            FlightArchetype.LEVITATE_PSYCHIC -> {
                world.sendParticles(ParticleTypes.END_ROD, actor.x, actor.y + 0.5, actor.z, (8 * strength).toInt().coerceAtLeast(3), 0.4, 0.4, 0.4, 0.04)
                world.sendParticles(ParticleTypes.PORTAL, actor.x, actor.y + 0.5, actor.z, (12 * strength).toInt().coerceAtLeast(4), 0.5, 0.5, 0.5, 0.25)
            }
            FlightArchetype.LEVITATE_GHOST -> {
                world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, actor.x, actor.y + 0.4, actor.z, (8 * strength).toInt().coerceAtLeast(3), 0.4, 0.4, 0.4, 0.03)
                world.sendParticles(ParticleTypes.SMOKE, actor.x, actor.y + 0.35, actor.z, (10 * strength).toInt().coerceAtLeast(4), 0.45, 0.3, 0.45, 0.02)
            }
            FlightArchetype.LEVITATE_TECH -> {
                world.sendParticles(ParticleTypes.ELECTRIC_SPARK, actor.x, actor.y + 0.4, actor.z, (12 * strength).toInt().coerceAtLeast(4), 0.45, 0.35, 0.45, 0.12)
            }
            FlightArchetype.LEVITATE_FLOAT -> {
                world.sendParticles(ParticleTypes.CLOUD, actor.x, actor.y + 0.25, actor.z, (10 * strength).toInt().coerceAtLeast(4), 0.45, 0.2, 0.45, 0.04)
            }
            else -> {
                world.sendParticles(ParticleTypes.GUST, actor.x, actor.y + 0.3, actor.z, 1, 0.0, 0.0, 0.0, 0.0)
                for (i in 0 until count) {
                    val turn = i * 2.4
                    val out = 0.5 + actor.bbWidth * 0.5
                    world.sendParticles(ParticleTypes.POOF, actor.x + cos(turn) * out, actor.y + 0.15, actor.z + sin(turn) * out, 0, cos(turn), 0.05, sin(turn), 0.16 * strength)
                }
            }
        }
        sound(arch.burstVolume, if (arch.isWinged) 0.8f else 1.2f)
    }

    private fun sound(volume: Float, pitch: Float) {
        val id = FlightArchetype.soundOf(archetype(), typeIds(), actor.bbWidth.toDouble())
        BuiltInRegistries.SOUND_EVENT.getOptional(id).ifPresent {
            world.playSound(null, actor.x, actor.y, actor.z, it, SoundSource.NEUTRAL, volume, pitch)
        }
    }

    // ---- items ----

    private fun carry(index: Int, item: ItemEntity) {
        val turn = index * 2.1
        val out = if (bag.size == 1) 0.0 else 0.35
        item.setPos(actor.x + cos(turn) * out, actor.boundingBox.maxY + 0.45, actor.z + sin(turn) * out)
        item.deltaMovement = Vec3.ZERO
        item.hasImpulse = true
    }

    private fun release(item: ItemEntity) {
        (item as CarriedDrop).companionsCarry(false)
        if (!item.isRemoved) {
            item.setPickUpDelay(20)
            item.hasImpulse = true
        }
    }

    private fun deliver(): Boolean {
        var given = 0
        var full = false
        for (item in bag.toList()) {
            val count = item.item.count
            if (!CarriedDrop.fits(owner, item.item)) { full = true; continue }
            (item as CarriedDrop).companionsCarry(false)
            item.setNoPickUpDelay()
            item.playerTouch(owner)
            if (item.isRemoved) { given += count; bag -= item }
        }
        if (full) return finish("trip_full")
        if (given > 0) say("trip_done", actor.displayName ?: actor.name, given)
        stop()
        return false
    }

    private fun say(key: String, vararg args: Any) { if (owner.isAlive && !owner.isRemoved) owner.say(key, *args) }

    private fun finish(key: String?): Boolean {
        key?.let { say(it, actor.displayName ?: actor.name) }
        stop()
        return false
    }

    fun stop() {
        if (ended) return
        ended = true
        AwayPartners.set(actor.uuid, false)
        bag.forEach(::release)
        bag.clear()
        if (!actor.isRemoved) {
            if (flight != Flight.GROUND) land()
            halt()
        }
    }

    companion object {
        private val CLIPS = setOf("arcanine", "rapidash")
        private const val CROUCH_TICKS = 8
        private const val BOOST_AT = 11
        /** Ticks without getting closer. The crouch and a normal climb take less. */
        private const val WEDGED = 34

        /**
         * A partner that has nowhere to go walks back to its trainer. A place to go, even the one where it stands,
         * keeps it there. See `MoveToOwnerTaskMixin` for the teleport.
         */
        fun hold(actor: PokemonEntity) =
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(actor.position(), 0.1f, 1), 5L)

        /** This near, a trainer who is hurt gets the partner back. */
        private const val ALARM_RANGE = 24.0

        /** Runners go less far than flyers. */
        private const val RUN_RANGE = 96.0

        fun plan(p: ServerPlayer, what: Gather, job: FieldPlan.Ready, skipped: List<BlockPos> = emptyList()): Trip? {
            val at = job.work.hit.blockPos
            val actor = job.partner
            if (!actor.canFly() && actor.position().distanceTo(Vec3.atCenterOf(at)) > RUN_RANGE) return null
            return Trip(p, actor, what, job, placeNear(p.serverLevel(), actor, job.work.hit, job.spec) ?: return null, skipped)
        }

        /** Ground to stand on, or else a place in the air for those that fly. */
        fun placeNear(world: ServerLevel, actor: PokemonEntity, hit: BlockHitResult, spec: MoveSpec): Place? =
            standNear(world, actor, hit, spec)?.let { Place(it, false) }
                ?: if (actor.canFly()) hoverNear(world, actor, hit, spec)?.let { Place(it, true) } else null

        /** Room for the whole body in the air, open to the sky, with the target in reach and in sight. */
        private fun hoverNear(world: ServerLevel, actor: PokemonEntity, hit: BlockHitResult, spec: MoveSpec): Vec3? {
            val at = hit.blockPos
            val target = Vec3.atCenterOf(at)
            var pick: Vec3? = null
            var cost = Double.MAX_VALUE
            for (dx in -5..5) for (dz in -5..5) for (dy in -2..3) {
                val feet = at.offset(dx, dy, dz)
                val spot = Vec3.atBottomCenterOf(feet)
                val gap = spot.add(0.0, actor.eyeHeight.toDouble(), 0.0).distanceTo(target)
                if (gap < spec.minRange + 0.6 || gap > spec.maxRange || hypot(dx.toDouble(), dz.toDouble()) < 0.9 + actor.bbWidth / 2) continue
                val c = kotlin.math.abs(gap - 2.8) + kotlin.math.abs(dy) * 0.6 + spot.distanceTo(actor.position()) * 0.1
                if (c >= cost || world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.x, feet.z) > feet.y) continue
                if (!world.noCollision(actor, actor.getDimensions(actor.pose).makeBoundingBox(spot).deflate(0.05))) continue
                if (sees(world, actor, spot, hit)) { cost = c; pick = spot }
            }
            return pick
        }

        /** Free ground close to the target and with a clear view of it, under the sky if possible, and on the partner's side. */
        fun standNear(world: ServerLevel, actor: PokemonEntity, hit: BlockHitResult, spec: MoveSpec): Vec3? {
            val at = hit.blockPos
            val out = Vec3.atLowerCornerOf(hit.direction.normal)
            var pick: Vec3? = null
            var cost = Double.MAX_VALUE
            for (dx in -6..6) for (dz in -6..6) {
                val gap = hypot(dx.toDouble(), dz.toDouble())
                if (gap < maxOf(2.0, spec.minRange + 0.9) || gap > minOf(6.5, spec.maxRange - 0.8)) continue
                val x = at.x + dx
                val z = at.z + dz
                for (y in at.y + 2 downTo at.y - 3) {
                    val feet = BlockPos(x, y, z)
                    if (world.getBlockState(feet.below()).getCollisionShape(world, feet.below()).isEmpty || !world.getFluidState(feet).isEmpty) continue
                    if ((0..1).any { !world.getBlockState(feet.above(it)).getCollisionShape(world, feet.above(it)).isEmpty }) continue
                    val spot = Vec3.atBottomCenterOf(feet)
                    val c = kotlin.math.abs(gap - 2.6) * 2 + kotlin.math.abs(y - at.y) + (if (world.canSeeSky(feet)) 0 else 12) -
                        out.dot(Vec3(dx / gap, 0.0, dz / gap)) * 3 + spot.distanceTo(actor.position()) * 0.05
                    if (c < cost && sees(world, actor, spot, hit)) { cost = c; pick = spot }
                    break
                }
            }
            return pick
        }

        private fun sees(world: ServerLevel, actor: PokemonEntity, spot: Vec3, hit: BlockHitResult): Boolean {
            val seen = world.clip(ClipContext(spot.add(0.0, actor.eyeHeight.toDouble(), 0.0), Vec3.atCenterOf(hit.blockPos),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, actor))
            return seen.type == HitResult.Type.MISS || seen.blockPos == hit.blockPos
        }
    }
}
