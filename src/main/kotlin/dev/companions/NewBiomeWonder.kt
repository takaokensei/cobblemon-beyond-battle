package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import dev.companions.work.Trip
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import java.util.WeakHashMap
import kotlin.math.cos
import kotlin.math.sin

/** Session-only biome memory. A first observation seeds the current place without firing. */
internal class BiomeVisits {
    private var current: ResourceLocation? = null
    private val seen = mutableSetOf<ResourceLocation>()

    fun enter(biome: ResourceLocation): Boolean {
        val previous = current
        current = biome
        return seen.add(biome) && previous != null
    }
}

internal object NewBiomeWonderPolicy {
    fun canStart(near: Boolean, idle: Boolean, calm: Boolean, cooldownReady: Boolean) =
        near && idle && calm && cooldownReady

    fun active(age: Int, duration: Int) = age in 0 until duration

    fun lookYaw(startYaw: Float, phase: Int) = startYaw + when (phase.coerceIn(0, 2)) {
        0 -> 48f
        1 -> -48f
        else -> 0f
    }
}

/** One short, low-priority look around when a sent-out partner crosses into a new biome. */
internal object NewBiomeWonder {
    private const val POLL_TICKS = 20L
    private const val COOLDOWN_TICKS = 600L
    private val visits = WeakHashMap<Pokemon, BiomeVisits>()
    private val readyAt = WeakHashMap<Pokemon, Long>()
    private val reactions = mutableMapOf<PokemonEntity, Reaction>()

    private data class Reaction(val owner: ServerPlayer, val began: Int, val duration: Int, val yaw: Float)

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ -> if (entity is PokemonEntity) cancel(entity) }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            visits.clear()
            readyAt.clear()
            reactions.clear()
        }
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for (owner in server.playerList.players) {
            if ((now + owner.id) % POLL_TICKS != 0L) continue
            for (pokemon in Cobblemon.storage.getParty(owner)) {
                val actor = pokemon.entity ?: continue
                val biome = actor.level().getBiome(actor.blockPosition()).unwrapKey().orElse(null)?.location() ?: continue
                observe(owner, actor, biome)
            }
        }
        for ((actor, reaction) in reactions.toMap()) {
            val age = actor.tickCount - reaction.began
            if (!NewBiomeWonderPolicy.active(age, reaction.duration) ||
                reaction.owner.level() !== actor.level() || !PartnerMind.canWonder(actor) || AwayPartners.contains(actor.uuid)) {
                reactions.remove(actor)
                continue
            }
            Trip.hold(actor)
            val phaseLength = (reaction.duration / 3).coerceAtLeast(1)
            val phase = (age / phaseLength).coerceAtMost(2)
            val yaw = NewBiomeWonderPolicy.lookYaw(reaction.yaw, phase)
            val radians = Math.toRadians(yaw.toDouble())
            val sniff = phase == 2
            actor.lookControl.setLookAt(
                actor.x - sin(radians) * 2.0,
                actor.eyeY - (if (sniff) 0.35 else 0.05),
                actor.z + cos(radians) * 2.0,
                14f,
                8f,
            )
            if (age == phaseLength * 2 && !actor.isSilent) {
                actor.level().playSound(null, actor.blockPosition(), SoundEvents.FOX_SNIFF,
                    SoundSource.NEUTRAL, 0.32f, 1.05f + actor.random.nextFloat() * 0.12f)
            }
        }
    }

    /** Returns true only when this new place starts a reaction now. */
    fun observeCurrent(owner: ServerPlayer, actor: PokemonEntity): Boolean {
        val biome = actor.level().getBiome(actor.blockPosition()).unwrapKey().orElse(null)?.location() ?: return false
        return observe(owner, actor, biome)
    }

    fun observe(owner: ServerPlayer, actor: PokemonEntity, biome: ResourceLocation): Boolean {
        val now = actor.level().gameTime
        val memory = visits.getOrPut(actor.pokemon) { BiomeVisits() }
        if (!memory.enter(biome)) return false
        val ready = now >= (readyAt[actor.pokemon] ?: 0L)
        val canStart = NewBiomeWonderPolicy.canStart(
            actor.distanceToSqr(owner) <= 36.0,
            PartnerMind.canWonder(actor),
            PartnerMind.mood(actor) in setOf(null, PartnerMood.CALM),
            ready,
        )
        if (!canStart || !PartnerOrder.ready(owner, actor)) return false
        val duration = 32 + actor.random.nextInt(13)
        reactions[actor] = Reaction(owner, actor.tickCount, duration, actor.yBodyRot)
        readyAt[actor.pokemon] = now + COOLDOWN_TICKS
        return true
    }

    fun isReacting(actor: PokemonEntity) = actor in reactions

    fun cancel(actor: PokemonEntity) { reactions.remove(actor) }
}
