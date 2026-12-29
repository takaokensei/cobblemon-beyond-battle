package dev.companions

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.multiplayer.ClientLevel
import org.slf4j.LoggerFactory

/**
 * Plays our looping Blender-authored dance clips (`companions_dance.animation.json`)
 * on top of each partner's idle pose, synchronized to the jukebox beat.
 */
internal object PartnerDance {
    private val log = LoggerFactory.getLogger("companions/client")
    private val trace = java.lang.Boolean.getBoolean("companions.trace")

    private class Playing(
        val level: ClientLevel,
        val entityId: Int,
        val style: String,
        val phaseSeconds: Float,
        var anchorSeconds: Float? = null,
        var pose: PosableState? = null,
        var clip: BedrockActiveAnimation? = null,
    )

    private val dancers = mutableMapOf<Int, Playing>()

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(DanceState.TYPE) { msg, ctx ->
            val world = ctx.client().level ?: return@registerGlobalReceiver
            if (!msg.active) {
                stop(msg.actorId)
                return@registerGlobalReceiver
            }
            stop(msg.actorId)
            val entry = Playing(world, msg.actorId, msg.style, msg.phaseSeconds)
            dancers[msg.actorId] = entry
            attach(world, entry)
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            val world = mc.level
            if (world == null) {
                clear()
                return@register
            }
            if (mc.isPaused) return@register
            val it = dancers.entries.iterator()
            while (it.hasNext()) {
                val entry = it.next().value
                val entity = world.getEntity(entry.entityId) as? PokemonEntity
                if (entry.level !== world || entity == null || !entity.isAlive || entity.isRemoved) {
                    detach(entry)
                    it.remove()
                    continue
                }
                val clip = entry.clip
                if (clip == null || entry.pose?.activeAnimations?.contains(clip) != true) {
                    attach(world, entry)
                }
            }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> clear() }
    }

    private fun attach(world: ClientLevel, entry: Playing) {
        val entity = world.getEntity(entry.entityId) as? PokemonEntity ?: return
        val pose = entity.delegate as? PosableState ?: return
        if (pose.currentModel == null) return
        val clipName = "animation.companions_dance.${entry.style}"
        val anim = BedrockAnimationRepository.tryGetAnimation("companions_dance", clipName) ?: return
        detach(entry)
        val active = BedrockActiveAnimation(anim)
        active.enduresPrimaryAnimations = true
        pose.addActiveAnimation(active)
        val anchor = entry.anchorSeconds ?: (active.startedSeconds - entry.phaseSeconds).also {
            entry.anchorSeconds = it
        }
        active.startedSeconds = anchor
        entry.pose = pose
        entry.clip = active
        if (trace) log.info("FieldLab dance start actor={} style={} phase={}", entry.entityId, entry.style, entry.phaseSeconds)
    }

    private fun stop(entityId: Int) {
        val old = dancers.remove(entityId) ?: return
        detach(old)
        if (trace) log.info("FieldLab dance stop actor={} style={}", entityId, old.style)
    }

    private fun detach(entry: Playing) {
        val clip = entry.clip
        val pose = entry.pose
        if (clip != null && pose != null) {
            pose.activeAnimations.remove(clip)
        }
        entry.clip = null
        entry.pose = null
    }

    private fun clear() {
        dancers.values.forEach(::detach)
        dancers.clear()
    }
}
