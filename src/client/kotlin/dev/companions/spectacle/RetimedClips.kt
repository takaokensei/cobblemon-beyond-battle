package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockBoneTimeline
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockBoneValue
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockKeyFrameBoneValue
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.JumpBedrockAnimationKeyFrame
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.SimpleBedrockAnimationKeyFrame
import dev.companions.SharedKind
import dev.companions.SharedMotion
import java.util.WeakHashMap

/**
 * Makes `<clip>_at<tick>` or `<clip>_at<tick>for<hold>` from a shared clip: the wind-up gets faster or slower, so that the hit falls on that tick,
 * and the rest keeps its speed. This way the files hold each body once, and not once for every timing.
 */
object RetimedClips {
    private val name = Regex("(animation\\.companions_[a-z]+\\..+)_at(\\d+)(?:for(\\d+))?")
    private val beats = SharedKind.entries.associate { it.group to it.beat }

    // A resource reload makes new clips, and the old ones leave with their keys.
    private val made = WeakHashMap<BedrockAnimation, MutableMap<String, BedrockAnimation>>()

    @JvmStatic
    fun find(group: String, clip: String): BedrockAnimation? {
        val beat = beats[group] ?: return null
        val (base, tick, hold) = name.matchEntire(clip)?.destructured ?: return null
        val source = BedrockAnimationRepository.tryGetAnimation(group, base) ?: return null
        return synchronized(made) {
            made.getOrPut(source) { HashMap() }.getOrPut(clip) {
                val stay = hold.toIntOrNull() ?: SharedMotion.HOLD
                retime(source) { move(it * 20, beat.toDouble(), tick.toDouble(), stay.toDouble()) / 20 }
            }
        }
    }

    /** The shared clip for a move that our own client code animates. */
    fun of(move: String, species: String): BedrockAnimation? {
        val full = SharedMotion.of(move)?.name(species) ?: return null
        return BedrockAnimationRepository.tryGetAnimation(full.substringBefore(':'), full.substringAfter(':'))
    }

    /** All in ticks. */
    internal fun move(time: Double, from: Double, to: Double, hold: Double): Double {
        val after = time - from
        return when {
            after <= 0 -> time * to / from
            after < SharedMotion.HOLD -> to + after * hold / SharedMotion.HOLD
            else -> to + after - SharedMotion.HOLD + hold
        }
    }

    private fun retime(clip: BedrockAnimation, at: (Double) -> Double): BedrockAnimation {
        fun BedrockBoneValue.moved(): BedrockBoneValue {
            if (this !is BedrockKeyFrameBoneValue) return this
            val result = BedrockKeyFrameBoneValue()
            for (key in values) {
                val time = at(key.time)
                result[time] = if (key is SimpleBedrockAnimationKeyFrame) {
                    SimpleBedrockAnimationKeyFrame(time, key.transformation, key.interpolationType, key.data)
                } else JumpBedrockAnimationKeyFrame(time, key.transformation, key.interpolationType, key.pre, key.post)
            }
            return result
        }
        val bones = clip.boneTimelines.mapValues { (_, bone) ->
            BedrockBoneTimeline(bone.position.moved(), bone.rotation.moved(), bone.scale.moved())
        }
        return BedrockAnimation(clip.shouldLoop, at(clip.animationLength), clip.effects, bones).also { it.name = clip.name }
    }
}
