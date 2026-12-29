package dev.companions

import kotlin.math.hypot

/** Integrate horizontal travel, not elapsed time. A teleport or a gap starts a new walk. */
class Stride(private var x: Double, private var z: Double) {
    private var travel = 0.0
    private var side = 1
    private var wet = 0

    data class Step(val forwardX: Double, val forwardZ: Double, val side: Int, val wetness: Int)

    fun advance(nextX: Double, nextZ: Double, width: Double, inWater: Boolean): Step? {
        val dx = nextX - x
        val dz = nextZ - z
        x = nextX
        z = nextZ
        val distance = hypot(dx, dz)
        if (distance > 1.25) {
            travel = 0.0
            wet = 0
            return null
        }
        if (distance < 0.01) return null
        val entering = inWater && wet == 0
        if (inWater) wet = 5
        travel += distance
        val interval = (0.39 + 0.39 * width).coerceIn(0.5, 1.12)
        if (travel < interval && !entering) return null
        travel = if (entering) 0.0 else travel % interval
        side = -side
        val step = Step(dx / distance, dz / distance, side, wet)
        if (!inWater && wet > 0) wet--
        return step
    }
}
