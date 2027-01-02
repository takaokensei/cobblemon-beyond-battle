package dev.companions.spectacle

import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation

/** In these clips the size of a part is its final size. On the ground Articuno's open wings have size 0 and are not drawn. */
object PartSize {
    private val clips = listOf("blizzard", "hold", "release").map { "animation.companions_articuno.$it" }.toSet()
    private val hidden = listOf("wing_open_left", "wing_open_right")

    @JvmStatic
    fun apply(model: PosableModel, state: PosableState) {
        for (active in state.activeAnimations) {
            val clip = (active as? BedrockActiveAnimation)?.animation ?: continue
            if (clip.name !in clips) continue
            val time = (state.animationSeconds - active.startedSeconds).toDouble()
            if (time !in 0.0..clip.animationLength) continue
            // The pose hides them again in every frame, so nothing has to be put back.
            for (name in hidden) model.relevantPartsByName[name]?.visible = true
            for ((name, bone) in clip.boneTimelines) {
                if (bone.scale.isEmpty()) continue
                val size = bone.scale.resolve(time, state.runtime)
                val part = model.relevantPartsByName[name] ?: continue
                part.xScale = size.x.toFloat(); part.yScale = size.y.toFloat(); part.zScale = size.z.toFloat()
            }
        }
    }
}
