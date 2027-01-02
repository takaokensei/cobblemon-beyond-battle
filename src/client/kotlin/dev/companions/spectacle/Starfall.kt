package dev.companions.spectacle

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.phys.Vec3

/**
 * Dragonite's Draco Meteor: it breathes a light into the sky, the day tears open onto space, and rocks fall out of a
 * burning ring. The ground stays the real one and is lit by what falls.
 */
internal class Starfall(world: ClientLevel, actor: PokemonEntity, frame: CastFrame, mine: Boolean) :
    Scene(world, actor, frame, mine, "starfall", home = 97.0, end = 114.0, size = actor.bbHeight / 2.2) {
    companion object {
        private const val CUT = 42.0
        private const val CLOSE = 68.0
        const val HIT = 78.0

        /** Landing tick, how far ahead and aside of the target, and radius. The first one is the one that hits. */
        private val ROCKS = listOf(
            doubleArrayOf(HIT, 0.0, 0.0, 1.9), doubleArrayOf(61.0, 4.5, -4.0, 0.45), doubleArrayOf(66.0, -0.5, -5.5, 0.55),
            doubleArrayOf(71.0, 6.0, 1.5, 0.6), doubleArrayOf(83.0, 3.5, -2.5, 0.5), doubleArrayOf(88.0, 7.5, -5.0, 0.6),
        )
    }

    private val gate = start.add(front.scale(15.0)).add(side.scale(-5.0)).add(0.0, 27.0, 0.0)
    private val fallen = mutableSetOf<Int>()
    override val shake = 2.0

    private fun rock(i: Int, age: Double, after: Double?): Pair<Vec3, Double> {
        val (land, ahead, aside, radius) = ROCKS[i]
        val floor = frame.end.add(front.scale(ahead)).add(side.scale(aside)).let { if (i == 0) it else Vec3(it.x, start.y, it.z) }
        val down = if (i == 0) after != null else age >= land
        if (down) {
            if (i > 0 && fallen.add(i)) Stage.shake(floor, 0.5, 6.0)
            val cool = 1 - ((if (i == 0) after!! else age - land) / (if (i == 0) 26.0 else 14.0)).coerceIn(0.0, 1.0)
            return floor to -cool * radius
        }
        val flight = if (i == 0) 27.0 else 15.0
        val u = (1 - (land - age) / flight).coerceAtMost(0.97)
        return gate.lerp(floor, u.coerceAtLeast(0.0)) to (if (u <= 0) 0.0 else radius * (0.4 + 0.6 * ramp(u, 0.0, 0.4)))
    }

    override fun light(age: Double, after: Double?, gone: Double, set: Lights) {
        val back = after?.let { 1 - ramp(it, 12.0, 30.0) } ?: 1.0
        set.place("Actor", start.add(0.0, 1.7 * size, 0.0), size)
        set.place("Goal", frame.end, after ?: -1.0)
        set.place("Gate", gate, 6.5 * ramp(age, 27.0, 40.0) * gone * back)
        for (i in ROCKS.indices) rock(i, age, after).let { (at, w) -> set.place("Rock$i", at, if (w > 0) w * gone else w) }
        val mouth = start.add(front.scale(0.10 * size)).add(0.0, 1.86 * size, 0.0)
        set.place("Beam", mouth, ramp(age, 15.0, 18.0) * (1 - ramp(age, 31.0, 38.0)) * gone)
        set.put("Beat", ((age - 15) / 11).coerceIn(0.0, 1.0), ramp(age, 24.0, 48.0) * gone * back, ramp(age, 4.0, 15.0) * (1 - ramp(age, 15.0, 20.0)) * gone, 0.0)
        val far = front.add(side.scale(-0.75)).add(0.0, 0.34, 0.0).normalize()
        set.put("World", far.x, far.y, far.z, 0.0)
        set.put("Mood", start.y + 0.01 - set.eye.y, age / 20, ramp(age, 6.0, 30.0) * 0.72 * gone * back, size)
    }

    override fun camera(time: Double, age: Double, after: Double?): Pair<Vec3, Vec3> {
        if (age < CUT) {
            // Low in front of it, and then the eyes follow the light up.
            val up = ramp(age, 22.0, 36.0)
            return spot(2.5, 2.7, 0.3) to spot(0.0, 0.0, 1.15).lerp(spot(0.0, 0.0, 1.15).add(0.0, 5.0 * size, 0.0), 0.42 * up)
        }
        // From behind it, with the sky over the target. The view comes down with the big rock.
        if (age < CLOSE) return spot(-3.3, 3.3, 0.6) to frame.end.add(0.0, 9.0 - 3.0 * ramp(age, 50.0, CLOSE), 0.0)
        // Down on the ground in front of the target, under the rock.
        val fall = ramp(age, CLOSE, HIT)
        val at = frame.end.subtract(front.scale(3.4 + 1.2 * ramp(age, HIT, HIT + 8))).add(side.scale(3.6)).add(0.0, -0.55, 0.0)
        return at to frame.end.add(0.0, 4.2 * (1 - fall) + 1.0, 0.0)
    }
}
