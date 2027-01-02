package dev.companions.spectacle

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CastFrame
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.phys.Vec3

/**
 * Mewtwo's Psychic: the picture cracks like glass and falls away, and behind it the ground folds up over everybody.
 * Rings close on the target, and at the hit that world breaks in its turn.
 */
internal class Mindbreak(world: ClientLevel, actor: PokemonEntity, frame: CastFrame, mine: Boolean) :
    Scene(world, actor, frame, mine, "mindbreak", home = 90.0, end = 104.0, size = actor.bbHeight / 2.0) {
    companion object {
        private const val CUT = 55.0
        const val HIT = 72.0
    }

    override val shake = 1.4

    override fun light(age: Double, after: Double?, gone: Double, set: Lights) {
        set.place("Actor", start.add(0.0, 1.55 * size, 0.0), size)
        set.place("Goal", frame.end, after ?: -1.0)
        // Cracks run, the pieces fall, the floor curls up, and after the hit it all breaks.
        set.put("Beat", track(age, 10.0 to 0.0, 14.0 to 0.28, 20.0 to 0.30, 24.0 to 0.62, 29.0 to 0.64, 33.0 to 1.0), ramp(age, 33.0, 54.0) * gone,
            ramp(age, 34.0, 58.0), after?.let { ((it - 1.6) / 17).coerceIn(0.0, 1.0) } ?: 0.0)
        set.put("Squeeze", ((age - 56) / (HIT - 56)).coerceIn(0.0, 1.0), ramp(age, 41.0, 54.0), if (after == null) ramp(age, 58.0, HIT) else 0.0, ramp(age, 6.0, 20.0) * gone * (after?.let { 1 - ramp(it, 4.0, 18.0) } ?: 1.0))
        set.put("Mood", start.y + 0.01 - set.eye.y, age / 20, ramp(age, 4.0, 20.0) * 0.45 * gone * (after?.let { 1 - ramp(it, 2.0, 14.0) } ?: 1.0), size)
    }

    override fun camera(time: Double, age: Double, after: Double?): Pair<Vec3, Vec3> {
        if (age < CUT) {
            val near = ramp(age, 8.0, 50.0)
            return spot(2.9 - 0.7 * near, 1.8 - 1.0 * near, 0.35 - 0.1 * near) to spot(0.0, 0.0, 1.05 + 0.35 * near)
        }
        // From behind the target, so the one who does this stands over it.
        val push = ((age - CUT) / (HIT - CUT)).coerceIn(0.0, 1.0)
        val from = frame.end.add(front.scale(3.3 - 0.7 * push)).add(side.scale(2.3 - 0.4 * push)).add(0.0, 0.1, 0.0)
        return from to frame.end.lerp(spot(0.0, 0.0, 1.5), 0.55).add(0.0, 0.35, 0.0)
    }
}
