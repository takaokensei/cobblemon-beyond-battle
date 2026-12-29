package dev.companions.spectacle

import dev.companions.PartnerLanding
import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.Minecraft
import org.slf4j.LoggerFactory
import kotlin.math.sin

/**
 * What the trainer sees while a partner naps. It lives only as long as the sleep pose, so a partner that gets up or
 * attacks loses its Zzz in the same tick. Four species in ten have no sleep pose in Cobblemon. For those the first
 * frames of their own blink keep the eyes closed. A species with neither shows no Zzz, because its eyes stay open.
 */
class Naps : ClientModInitializer {
    /** Stays on the first instant of a blink. The clock is set in the same call that poses the model, so no slow frame opens the eyes. */
    private inner class Lids(blink: BedrockAnimation, private val species: String) : BedrockActiveAnimation(blink) {
        private var seen = false

        override fun run(context: RenderContext, model: PosableModel, state: PosableState, limbSwing: Float, limbSwingAmount: Float,
                         ageInTicks: Float, headYaw: Float, headPitch: Float, intensity: Float): Boolean {
            startedSeconds = state.animationSeconds
            val shut = super.run(context, model, state, limbSwing, limbSwingAmount, ageInTicks, headYaw, headPitch, intensity)
            if (trace && shut && !seen) log.info("FieldLab lids shut species={}", species)
            seen = seen || shut
            return true
        }
    }

    private class Nap(val actor: PokemonEntity, val state: PosableState, val lids: BedrockActiveAnimation?, val since: Double)

    private val naps = HashMap<Int, Nap>()
    private val trace = java.lang.Boolean.getBoolean("companions.trace")

    override fun onInitializeClient() {
        PartnerLanding.register()
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
        WorldRenderEvents.AFTER_ENTITIES.register(::paint)
    }

    private fun asleep(actor: PokemonEntity) =
        actor.isAlive && !actor.isRemoved && !actor.isInvisible && actor.getCurrentPoseType() == PoseType.SLEEP

    private fun tick(mc: Minecraft) {
        val level = mc.level
        val player = mc.player
        if (level == null || player == null) return naps.clear()
        naps.values.removeIf { nap ->
            val stays = nap.actor.level() === level && asleep(nap.actor) && nap.actor.delegate === nap.state
            if (!stays) {
                nap.lids?.let { nap.state.activeAnimations.remove(it) }
                if (trace) log.info("FieldLab nap over species={}", nap.actor.pokemon.species.name)
            }
            !stays
        }
        // Cobblemon clears the running clips when a model changes its pose.
        for (nap in naps.values) nap.lids?.let { if (it !in nap.state.activeAnimations) nap.state.addActiveAnimation(it) }
        for (actor in level.entitiesForRendering()) {
            if (actor !is PokemonEntity || actor.id in naps || actor.ownerUUID != player.uuid || !asleep(actor)) continue
            val state = actor.delegate as? PosableState ?: continue
            val model = state.currentModel ?: continue
            val posed = model.poses.values.any { PoseType.SLEEP in it.poseTypes }
            val lids = if (posed) null else {
                val species = actor.pokemon.species.resourceIdentifier.path
                val blink = BedrockAnimationRepository.tryGetAnimation(species, "animation.$species.blink") ?: continue
                Lids(blink, species).also { state.addActiveAnimation(it) }
            }
            naps[actor.id] = Nap(actor, state, lids, Stage.now)
            if (trace) log.info("FieldLab nap species={} pose={} lids={}", actor.pokemon.species.name, posed, lids != null)
        }
    }

    /** Three letters that rise from the head, one after the other. */
    private fun paint(ctx: WorldRenderContext) {
        if (naps.isEmpty()) return
        val partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false)
        Painter.sprites(ctx, Sprite.SLEEP) {
            for (nap in naps.values) {
                // The pose can change between two ticks. Nobody attacks with a Zzz over the head.
                if (!asleep(nap.actor)) continue
                val head = nap.actor.getPosition(partial).add(0.0, nap.actor.bbHeight * 0.85, 0.0)
                val size = (0.13 + nap.actor.bbHeight * 0.03).coerceAtMost(0.24)
                val age = Stage.now + partial - nap.since
                for (i in 0..2) {
                    val t = age - 8 - i * PERIOD / 3
                    if (t < 0) continue
                    val life = t % PERIOD / PERIOD
                    val grow = size * (0.55 + life * 0.75) * ((1 - life) * 6).coerceAtMost(1.0)
                    val sway = sin(life * 7.0 + i) * 0.07
                    sprite(Sprite.SLEEP, head.add(0.12 + sway, 0.1 + life * 0.85, 0.12 - sway), grow, life)
                }
            }
        }
    }

    private companion object {
        const val PERIOD = 48.0
        val log = LoggerFactory.getLogger("companions/client")
    }
}
