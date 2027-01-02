package dev.companions.spectacle

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.phys.Vec3

/**
 * Articuno's Blizzard: frost runs over the real ground under a polar sky, the storm closes in, and then time stops with
 * the flakes in the air and the target inside the ice. The hit breaks it.
 */
internal class Stillness(world: ClientLevel, actor: PokemonEntity, frame: CastFrame, mine: Boolean) :
    Scene(world, actor, frame, mine, "stillness", home = 95.0, end = 110.0, size = actor.bbHeight / 2.2) {
    companion object {
        private const val CUT = 45.0
        private const val STOP = 57.0
        const val HIT = 76.0
    }

    override val shake = 1.3

    override fun light(age: Double, after: Double?, gone: Double, set: Lights) {
        val back = after?.let { 1 - ramp(it, 8.0, 26.0) } ?: 1.0
        set.place("Actor", start.add(0.0, 1.2 * size, 0.0), size)
        set.place("Goal", frame.end, after ?: -1.0)
        val frost = ((age - 10) / 46).coerceIn(0.0, 1.0)
        val still = ramp(age, STOP - 1, STOP + 1) * (if (after == null) 1.0 else 0.0)
        // How far the frost reaches, how thick the storm is, the clock of the wind and how still it is.
        set.put("Beat", 42 * frost * frost * back * gone, track(age, 12.0 to 0.0, 30.0 to 0.42, 46.0 to 0.55, 54.0 to 1.0, STOP to 0.34) * gone * back,
            (minOf(age, STOP) + (after ?: 0.0)) / 20, still)
        set.put("Ice", if (after == null) track(age, 48.0 to 0.0, 51.0 to 0.55, 52.5 to 0.5, 55.5 to 1.0) * gone else 0.0, ramp(age, STOP + 8, HIT), ramp(age, 16.0, 44.0) * gone * back, 0.0)
        set.put("Mood", start.y + 0.01 - set.eye.y, age / 20, ramp(age, 8.0, 30.0) * 0.45 * gone * back, size)
    }

    /** Its wings are wide enough to beat in front of the camera. */
    override fun alone(age: Double) = age > CUT && age < 95

    override fun camera(time: Double, age: Double, after: Double?): Pair<Vec3, Vec3> {
        if (age < CUT) {
            val near = ramp(age, 8.0, 44.0)
            return spot(2.3 + 0.3 * near, 3.5 - 1.9 * near, 0.45 - 0.1 * near) to spot(0.0, 0.0, 1.05 + 0.25 * near)
        }
        // On the target. While time stands still only the camera moves, and hardly.
        val drift = ((age - STOP) / (HIT - STOP)).coerceIn(0.0, 1.0)
        val at = frame.end.subtract(front.scale(3.0 - 0.6 * drift)).add(side.scale(3.4 - 0.5 * drift)).add(0.0, 0.25, 0.0)
        return at to frame.end.add(0.0, 0.55, 0.0)
    }
}
