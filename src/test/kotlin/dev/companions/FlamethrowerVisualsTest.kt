package dev.companions

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FlamethrowerVisualsTest {
    private fun loadJsonResource(path: String): JsonObject {
        val stream = javaClass.classLoader.getResourceAsStream(path)
        assertNotNull(stream, "Missing resource: $path")
        val text = stream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
        return JsonParser.parseString(text).asJsonObject
    }

    private fun vec3At(bone: JsonObject, channel: String, time: String): DoubleArray {
        val chan = bone.getAsJsonObject(channel)
            ?: error("Missing channel '$channel' in bone $bone")
        val entry: JsonElement = chan.get(time)
            ?: error("Missing keyframe '$time' in channel '$channel'")
        val arr: JsonArray = if (entry.isJsonArray) entry.asJsonArray else entry.asJsonObject.getAsJsonArray("post")
        return DoubleArray(3) { arr[it].asDouble }
    }

    private fun interpChannel(bone: JsonObject, channel: String, targetTime: Double): DoubleArray {
        val chan = bone.getAsJsonObject(channel) ?: return DoubleArray(3)
        val keys = chan.entrySet().map { (k, v) ->
            val arr = if (v.isJsonArray) v.asJsonArray else v.asJsonObject.getAsJsonArray("post")
            k.toDouble() to DoubleArray(3) { arr[it].asDouble }
        }.sortedBy { it.first }
        if (targetTime <= keys.first().first) return keys.first().second
        if (targetTime >= keys.last().first) return keys.last().second
        for (i in 0 until keys.lastIndex) {
            val (t0, v0) = keys[i]
            val (t1, v1) = keys[i + 1]
            if (targetTime in t0..t1) {
                val f = if (t1 - t0 > 1e-9) (targetTime - t0) / (t1 - t0) else 0.0
                return DoubleArray(3) { v0[it] + (v1[it] - v0[it]) * f }
            }
        }
        return keys.last().second
    }

    @Test
    fun `custom flamethrower stream particle covers full cast range and clears quickly`() {
        val root = loadJsonResource("assets/companions/bedrock/particles/flamethrower_stream.particle.json")
        val effect = root.getAsJsonObject("particle_effect")
        val desc = effect.getAsJsonObject("description")
        assertEquals("companions:flamethrower_stream", desc.get("identifier").asString)

        val components = effect.getAsJsonObject("components")
        val activeTime = components
            .getAsJsonObject("minecraft:emitter_lifetime_once")
            .get("active_time").asDouble
        assertTrue(
            activeTime >= Timing.FIRE_TICKS / 20.0,
            "active_time=$activeTime must cover FIRE phase (${Timing.FIRE_TICKS / 20.0}s)",
        )

        val lifeExpr = components
            .getAsJsonObject("minecraft:particle_lifetime_expression")
            .get("max_lifetime").asString
        // Evaluate average and worst-case lifetime with particle_random_3 in [0, 1].
        val nums = Regex("[0-9]+(?:\\.[0-9]+)?").findAll(lifeExpr.replace("v.particle_random_3", "")).map { it.value.toDouble() }.toList()
        assertTrue(nums.isNotEmpty(), "Expected numeric lifetime constants in '$lifeExpr'")
        val baseLife = nums[0]
        val extraLife = nums.getOrElse(1) { 0.0 }
        val maxLife = baseLife + extraLife
        val avgLife = baseLife + 0.5 * extraLife
        assertTrue(maxLife <= 0.55, "max_lifetime=$maxLife must stay <= 0.55s so particles clear well before cancel shot")

        val motion = components.getAsJsonObject("minecraft:particle_motion_dynamic")
        val drag = motion.get("linear_drag_coefficient").asDouble
        val speedExpr = components.get("minecraft:particle_initial_speed").asString
        // Match linear form: math.clamp(v.target_distance, 1.0, 14.0) * (base + rand * span)
        val multMatch = Regex("\\*\\s*\\(\\s*([0-9.]+)\\s*\\+\\s*v\\.particle_random_4\\s*\\*\\s*([0-9.]+)\\s*\\)")
            .find(speedExpr)
        assertNotNull(multMatch, "Expected range-scaled initial speed multiplier in '$speedExpr'")
        val avgSpeedMult = multMatch.groupValues[1].toDouble() + 0.5 * multMatch.groupValues[2].toDouble()

        val ticks = (avgLife * 20.0).toInt()
        for (distance in listOf(2.0, 4.0, 6.5, 9.0, 12.0)) {
            var v = distance * avgSpeedMult / 20.0
            var x = 0.0
            repeat(ticks) {
                v *= (1.0 - 0.05 * drag)
                x += v
            }
            assertTrue(
                x >= 0.90 * distance,
                "At distance=$distance, stream average reach was $x (< ${0.90 * distance})",
            )
        }
    }

    @Test
    fun `charmeleon animation returns to rest, keeps head yaw zero, and balances lunge pitch`() {
        val root = loadJsonResource("assets/companions/bedrock/animations/companions_charmeleon.animation.json")
        val anim = root
            .getAsJsonObject("animations")
            .getAsJsonObject("animation.companions_charmeleon.flamethrower")
        assertEquals(2.0, anim.get("animation_length").asDouble, 1e-6)

        val bones = anim.getAsJsonObject("bones")
        val required = listOf("torso", "torso2", "neck", "head", "jaw", "shoulder_left", "shoulder_right", "tail")
        for (name in required) {
            val bone = bones.getAsJsonObject(name)
            assertNotNull(bone, "Missing bone '$name'")
            val start = vec3At(bone, "rotation", "0.00")
            val end = vec3At(bone, "rotation", "2.00")
            assertTrue(start.all { abs(it) < 1e-6 }, "Bone '$name' must start at [0,0,0]")
            assertTrue(end.all { abs(it) < 1e-6 }, "Bone '$name' must end at [0,0,0]")
        }

        // Head yaw must remain 0 at every keyframe so Cobblemon's q.look('head') owns horizontal tracking.
        val headRot = bones.getAsJsonObject("head").getAsJsonObject("rotation")
        for ((time, value) in headRot.entrySet()) {
            val arr = if (value.isJsonArray) value.asJsonArray else value.asJsonObject.getAsJsonArray("post")
            assertEquals(0.0, arr[1].asDouble, 1e-6, "head yaw must stay 0 at t=$time")
        }

        val torso = bones.getAsJsonObject("torso")
        val torso2 = bones.getAsJsonObject("torso2")
        val neck = bones.getAsJsonObject("neck")
        val head = bones.getAsJsonObject("head")
        val jaw = bones.getAsJsonObject("jaw")

        // Sample across the sustained FIRE phase (0.46s..1.52s).
        for (t in listOf(0.46, 0.72, 1.00, 1.28, 1.52)) {
            val torsoRotX = interpChannel(torso, "rotation", t)[0]
            val torsoPosZ = interpChannel(torso, "position", t)[2]
            val jawRotX = interpChannel(jaw, "rotation", t)[0]
            val netHeadPitch = torsoRotX +
                interpChannel(torso2, "rotation", t)[0] +
                interpChannel(neck, "rotation", t)[0] +
                interpChannel(head, "rotation", t)[0]
            assertTrue(torsoRotX >= 18.0, "torso pitch at t=$t was $torsoRotX (expected >= 18 deg lunge)")
            assertTrue(torsoPosZ < -0.5, "torso z position at t=$t was $torsoPosZ (expected forward shift < -0.5)")
            assertTrue(jawRotX >= 48.0, "jaw opening at t=$t was $jawRotX (expected >= 48 deg)")
            assertTrue(
                abs(netHeadPitch) <= 5.0,
                "net head pitch at t=$t was $netHeadPitch (expected within [-5, +5] deg to keep mouth level)",
            )
        }
    }
}
