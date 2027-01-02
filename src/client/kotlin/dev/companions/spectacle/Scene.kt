package dev.companions.spectacle

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import dev.companions.Playback
import dev.companions.settings.Settings
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.atan2
import kotlin.math.hypot

internal fun ease(u: Double): Double { val x = u.coerceIn(0.0, 1.0); return x * x * (3 - 2 * x) }
internal fun ramp(t: Double, from: Double, to: Double) = ease((t - from) / (to - from))

/** Eased through points of tick and value. */
internal fun track(t: Double, vararg keys: Pair<Double, Double>): Double {
    if (t <= keys.first().first) return keys.first().second
    for (i in 1 until keys.size) if (t <= keys[i].first) {
        val (a, x) = keys[i - 1]; val (b, y) = keys[i]
        return x + (y - x) * ease((t - a) / (b - a))
    }
    return keys.last().second
}

/** One playing scene: its clock, the way in and out, and the camera. The subclass says what is seen. */
internal abstract class Scene(
    val world: ClientLevel, val actor: PokemonEntity, protected var frame: CastFrame, private val mine: Boolean,
    /** Name of the shader, and the ticks at which the camera starts to go home and the scene is over. */
    val shader: String, private val home: Double, private val end: Double,
    /** What one step of [spot] measures, in blocks. */
    size: Double? = null,
) {
    val move: String = frame.moveId
    val action = frame.action
    private val playback = Playback()
    private val born = Stage.now - frame.phaseAge
    protected val size = size ?: (actor.pokemon.form.baseScale * actor.pokemon.scaleModifier).toDouble().coerceIn(0.4, 3.0)
    protected val start = actor.position()
    protected val front = frame.end.subtract(start).multiply(1.0, 0.0, 1.0).let { if (it.lengthSqr() < 0.01) actor.lookAngle else it }.normalize()
    // The camera stays on the side of the player, so the way there never crosses the throw.
    protected val side = front.cross(Vec3(0.0, 1.0, 0.0)).let {
        val eye = Minecraft.getInstance().player?.eyePosition ?: start
        if (eye.subtract(start).dot(it) < 0) it.scale(-1.0) else it
    }
    private var hit: Double? = null
    private var left: Double? = null
    private val voice = SceneVoice(actor.pokemon.species.showdownId(), mine).also { it.begin(start) }
    var away = false
        private set
    /** How far the camera has gone from the player, 0 to 1. */
    var weight = 0.0
        private set

    protected fun spot(ahead: Double, aside: Double, up: Double) =
        start.add(front.scale(ahead * size)).add(side.scale(aside * size)).add(0.0, up * size, 0.0)

    fun receive(next: CastFrame) {
        if (next.totalAge < frame.totalAge) return
        val now = playback.update(next.phase, next.phaseAge, next.totalAge, next.canceled, next.contact)
        frame = next
        if (now) {
            hit = Stage.now
            voice.hit(next.end)
            Stage.shake(next.end, shake, 12.0)
        }
        if (playback.ended && hit == null) leave()
    }

    /** What the shader needs to know at this moment. [after] counts from the hit, and [gone] falls to 0 if the move ends early. */
    protected abstract fun light(age: Double, after: Double?, gone: Double, set: Lights)

    /** Where the camera stands and what it looks at, or null to leave it alone. */
    protected abstract fun camera(time: Double, age: Double, after: Double?): Pair<Vec3, Vec3>?

    protected open val shake = 1.1

    fun light(time: Double, eye: Vec3, set: (String, Double, Double, Double, Double) -> Unit) {
        val gone = left?.takeIf { hit == null }?.let { 1 - ((time - it) / 10).coerceIn(0.0, 1.0) } ?: 1.0
        light(time - born, hit?.let { time - it }, gone, Lights(eye, set))
    }

    /** Writes uniforms. Places go in as blocks from the camera. */
    class Lights(val eye: Vec3, private val set: (String, Double, Double, Double, Double) -> Unit) {
        fun put(name: String, x: Double, y: Double, z: Double, w: Double) = set(name, x, y, z, w)
        fun place(name: String, p: Vec3, w: Double) = set(name, p.x - eye.x, p.y - eye.y, p.z - eye.z, w)
    }

    fun hits(entity: Entity) = entity !== Minecraft.getInstance().player && entity.boundingBox.inflate(0.6).contains(frame.end)

    /** Whether the partner itself stays out of the picture, because the camera stands where it would be in the way. */
    protected open fun alone(age: Double) = false
    fun alone(entity: Entity) = entity === actor && alone(Stage.now - born)

    fun leave() {
        if (left == null) left = Stage.now
        if (hit == null) voice.fade()
    }

    /** Only where this move happens, so another fight keeps its sound. */
    fun mutes(id: ResourceLocation, at: Vec3) = voice.recorded && SceneSoundPolicy.replaces(move, id) &&
        (at.closerThan(start, 8.0) || at.closerThan(frame.end, 8.0) || at.closerThan(start.lerp(frame.end, 0.55), 4.0))
    fun over() = actor.isRemoved || !actor.isAlive || Stage.now - born > end + 10 || hit == null && left?.let { Stage.now - it > 12 } == true

    /** Steps in front of a wall instead of looking through it. */
    private fun free(from: Vec3, to: Vec3): Vec3 {
        val stop = world.clip(ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, actor))
        return if (stop.type == HitResult.Type.MISS) to else stop.location.add(from.subtract(to).normalize().scale(0.25))
    }

    fun view(eye: Vec3, yaw: Float, pitch: Float, time: Double): Scenes.Shot? {
        away = false
        if (!mine || Settings.now.shake == 0) return null
        val age = time - born
        val quit = left?.let { 1 - ease((time - it) / 8) } ?: 1.0
        weight = ramp(age, 2.0, 15.0) * (1 - ramp(age, home, home + 13)) * quit
        if (weight <= 0) return null
        val (at, look) = camera(time, age, hit?.let { time - it }) ?: return null
        val middle = spot(0.25, 0.0, 1.05)
        val stand = free(middle.add(0.0, 0.4 * size, 0.0), at)
        val to = look.subtract(stand)
        val turn = Math.toDegrees(-atan2(to.x, to.z))
        val tilt = Math.toDegrees(-atan2(to.y, hypot(to.x, to.z)))
        away = weight > 0.02
        val around = ((turn - yaw) % 360 + 540) % 360 - 180
        val place = eye.lerp(stand, weight)
        return Scenes.Shot(place, (yaw + around * weight).toFloat(), (pitch + (tilt - pitch) * weight).toFloat(), place.distanceTo(eye) > 1.1)
    }
}
