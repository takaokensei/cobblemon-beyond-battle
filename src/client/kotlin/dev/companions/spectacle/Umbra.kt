package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Gengar's Shadow Ball: the ball is a black hole, the world around it gives way to a realm with a grinning sky, and the
 * hit pulls everything back in.
 */
internal class Umbra(world: ClientLevel, actor: PokemonEntity, frame: CastFrame, mine: Boolean) :
    Scene(world, actor, frame, mine, "umbra", home = 84.0, end = 100.0) {
    companion object {
        const val LAUNCH = 60.0
        const val HIT = 68.0
        private const val BACK = 17.0
    }

    private val soil = BlockPos.containing(start.x, start.y - 0.2, start.z).let { world.getBlockState(it).getMapColor(world, it).col }
        .let { if (it == 0) 0x6A5A6E else it }
    private var ball: Vec3? = null
    private var launch: Vec3? = null

    /** A little away from the camera, so the ball does not cover the face. */
    private fun aside(blocks: Double) = side.scale(-blocks)

    /** Between the hands. It grows away from the body, so Gengar stays in view. */
    private fun held(age: Double, radius: Double): Vec3 {
        val spots = (actor.delegate as? PosableState)?.locatorStates
        val at = spots?.let { it["target"] ?: it["special"] }?.getOrigin()?.takeIf { it.distanceToSqr(actor.eyePosition) < 6 * size * size }
            ?: actor.eyePosition
        val reach = frame.end.subtract(at).normalize()
        return at.add(reach.scale(0.32 * size + radius * 2.4)).add(aside(radius * 2.6)).add(0.0, -0.36 * size + 0.02 * sin(age * 0.4), 0.0)
    }

    override fun light(age: Double, after: Double?, gone: Double, set: Lights) {
        var radius = track(age, 4.0 to 0.0, 9.0 to 0.03, 13.0 to 0.025, 18.0 to 0.06, 22.0 to 0.05, 30.0 to 0.085, 34.0 to 0.075,
            44.0 to 0.115, 50.0 to 0.12, 58.0 to 0.085, LAUNCH to 0.15) * size * gone * (1 + 0.5 * frame.power) *
            (1 + 0.06 * sin(age * 1.15) + 0.04 * sin(age * 2.7))
        var trail = 0.0
        if (after != null) radius = 0.0
        val at = if (age < LAUNCH) held(age, radius) else {
            val from = launch ?: (ball ?: held(age, radius)).also { launch = it }
            trail = ((age - LAUNCH) / 2).coerceIn(0.0, 1.0) * (if (after == null) 1.0 else 0.0)
            from.lerp(frame.end, ((age - LAUNCH) / (HIT - LAUNCH)).coerceIn(0.0, 0.95))
        }
        if (after == null) ball = at
        set.place("Hole", at, radius)
        // The disc tumbles, faster in flight, so that it is seen from all sides.
        val flown = (age - LAUNCH).coerceAtLeast(0.0)
        val roll = age * 0.15 + flown * 0.35
        val lean = front.scale(0.20 + 0.62 * cos(roll)).add(side.scale(0.25 + 0.62 * sin(roll))).add(0.0, 1.0, 0.0).normalize()
        set.put("Spin", lean.x, lean.y, lean.z, ramp(age, 8.0, 24.0))
        // It wobbles between the hands and is drawn long by the throw.
        val turn = age * 0.23
        val along = if (age < LAUNCH) front.scale(cos(turn)).add(0.0, sin(turn), 0.0) else frame.end.subtract(at).let { if (it.lengthSqr() < 0.01) front else it.normalize() }
        val long = 1 + 0.16 * sin(age * 0.62) * (1 - ramp(age, 52.0, LAUNCH)) + 0.75 * ramp(age, LAUNCH, LAUNCH + 3)
        set.put("Pull", along.x, along.y, along.z, long)
        // Bits of the ground are torn out and fall in.
        set.put("Soil", (soil shr 16 and 255) / 255.0, (soil shr 8 and 255) / 255.0, (soil and 255) / 255.0,
            if (after != null) 0.0 else ramp(age, 12.0, 26.0) * (1 - ramp(age, LAUNCH - 1, LAUNCH + 3)) * gone)
        set.place("Trail", launch ?: at, trail)
        // It opens from the ball, and the hit pulls it back in.
        var reach = if (age < 20) 0.0 else ((age - 20) / 16).coerceIn(0.0, 1.0).let { it * it * it * 62 + it * 4 }
        if (after != null) reach = if (after < 5) 62.0 else 26 * (1 - ((after - 5) / (BACK - 5)).coerceIn(0.0, 1.0)).let { it * it }
        set.place("Realm", if (after != null) frame.end else ball ?: at, reach * gone)
        val sky = start.add(0.0, 1.1 * size, 0.0).subtract(spot(3.3, 2.0, 0.4)).normalize().add(0.0, 0.50, 0.0).normalize()
        set.put("Face", sky.x, sky.y, sky.z, ramp(age, 37.0, 43.0) + ramp(age, 47.0, 53.0))
        set.place("Blast", frame.end, after?.takeIf { it < 24 } ?: -1.0)
        val dark = ramp(age, 4.0, 22.0) * 0.62 * gone * (after?.let { 1 - ramp(it, 3.0, 16.0) } ?: 1.0)
        set.put("Mood", start.y + 0.01 - set.eye.y, age / 20, dark, size)
    }

    override fun camera(time: Double, age: Double, after: Double?): Pair<Vec3, Vec3> {
        val middle = spot(0.25, 0.0, 1.05)
        if (age < LAUNCH - 1) {
            // A slow push toward the ball that stops dead for the grin.
            val near = ramp(age, 8.0, 48.0)
            return spot(3.9 - 0.6 * near, 3.7 - 1.7 * near, 1.5 - 1.1 * near) to
                spot(0.3, 0.0, 0.8 + 1.05 * near)
        }
        // One cut, to behind the shoulder, and it runs beside the ball to the target.
        val rush = ramp(age, LAUNCH - 1, HIT + 1)
        val beside = frame.end.subtract(front.scale(2.9)).add(side.scale(2.1)).add(0.0, 0.25, 0.0)
        return spot(-2.2, 4.0, 1.5).lerp(beside, rush).add(side.scale(1.5 * size * sin(PI * rush))) to frame.end.lerp(middle, 0.45 * (1 - rush))
    }
}
