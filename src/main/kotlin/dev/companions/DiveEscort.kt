package dev.companions

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import java.util.UUID
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.FluidTags
import net.minecraft.world.phys.Vec3

/**
 * Water-type swim escort: leads the trainer underwater, trails breathable bubble streams,
 * gently tops up air while nearby, and pulls the trainer toward the surface when air runs low.
 * Never modifies blocks or items, so it works safely on protected ground.
 */
object DiveEscort {
    private class Escort(
        val ownerId: UUID,
        val world: ServerLevel,
        val actor: PokemonEntity,
        var dryTicks: Int = 0,
        var bubbleTicks: Int = 0,
        var airTicks: Int = 0,
        var rescued: Boolean = false,
    )

    private val escorts = mutableMapOf<UUID, Escort>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val players = server.playerList.players.associateBy { it.uuid }
            for ((ownerId, escort) in escorts.toMap()) {
                val owner = players[ownerId]
                if (owner == null || !tickEscort(owner, escort)) {
                    stopEscort(ownerId, owner, escort, quiet = owner == null)
                }
            }
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            stop(handler.player, quiet = true)
        }
        CobblemonEvents.POKEMON_RECALL_PRE.subscribe { e ->
            val ids = escorts.entries.filter { it.value.actor.pokemon.uuid == e.pokemon.uuid }.map { it.key }
            for (id in ids) escorts.remove(id)?.let { Turn.done(it.actor) }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register { clear() }
    }

    @JvmStatic
    fun isEscorting(actor: PokemonEntity): Boolean = escorts.values.any { it.actor === actor }

    @JvmStatic
    fun isEscorting(owner: ServerPlayer): Boolean = owner.uuid in escorts

    fun hasWaterNearby(world: ServerLevel, origin: BlockPos, range: Int = DivePolicy.WATER_SEARCH_RANGE): Boolean {
        for (pos in BlockPos.betweenClosed(
            origin.x - range, origin.y - 2, origin.z - range,
            origin.x + range, origin.y + 2, origin.z + range,
        )) {
            if (world.getFluidState(pos).`is`(FluidTags.WATER)) return true
        }
        return false
    }

    /** Returns null when [actor] can escort [owner], or a translation key explaining the refusal. */
    fun check(owner: ServerPlayer, actor: PokemonEntity): Pair<String, Array<out Any>>? {
        if (!PartnerOrder.ready(owner, actor) || actor.distanceTo(owner) > DivePolicy.MAX_PARTNER_DISTANCE) {
            return "msg.companions.partner.come_closer" to emptyArray()
        }
        val types = actor.pokemon.types.map { it.showdownId }
        if (!DivePolicy.isWaterType(types)) {
            return "msg.companions.dive_no_water" to arrayOf(actor.displayName ?: actor.name)
        }
        if (!owner.isInWater && !actor.isInWater && !hasWaterNearby(owner.serverLevel(), owner.blockPosition())) {
            return "msg.companions.dive_no_water_here" to emptyArray()
        }
        return null
    }

    fun start(owner: ServerPlayer, actor: PokemonEntity): Boolean {
        val refusal = check(owner, actor)
        if (refusal != null) {
            owner.displayClientMessage(Component.translatable(refusal.first, *refusal.second), true)
            return false
        }
        stop(owner, quiet = true)
        PartnerMind.yieldToOrder(actor)
        Turn.hold(actor, 40)
        escorts[owner.uuid] = Escort(owner.uuid, owner.serverLevel(), actor)
        if (!actor.isSilent) {
            Viewers.playGesture(actor, linkedSetOf(Gesture.HAPPY), owner)
            owner.serverLevel().playSound(null, actor.blockPosition(), SoundEvents.DOLPHIN_SPLASH, SoundSource.NEUTRAL, 0.45f, 1.1f)
        }
        owner.displayClientMessage(Component.translatable("msg.companions.dive_start", actor.displayName ?: actor.name), true)
        return true
    }

    @JvmStatic
    fun stop(owner: ServerPlayer, quiet: Boolean = false): Boolean {
        val escort = escorts.remove(owner.uuid) ?: return false
        escort.actor.navigation.stop()
        Turn.done(escort.actor)
        if (!quiet && !owner.isRemoved) {
            owner.displayClientMessage(Component.translatable("msg.companions.dive_stop"), true)
        }
        return true
    }

    @JvmStatic
    fun clear() {
        escorts.values.forEach { Turn.done(it.actor) }
        escorts.clear()
    }

    private fun stopEscort(ownerId: UUID, owner: ServerPlayer?, escort: Escort, quiet: Boolean) {
        escorts.remove(ownerId, escort)
        escort.actor.navigation.stop()
        Turn.done(escort.actor)
        if (!quiet && owner != null && !owner.isRemoved) {
            owner.displayClientMessage(Component.translatable("msg.companions.dive_stop"), true)
        }
    }

    private fun tickEscort(owner: ServerPlayer, escort: Escort): Boolean {
        val actor = escort.actor
        val world = escort.world
        val eyeWater = owner.isEyeInFluid(FluidTags.WATER) ||
            world.getFluidState(BlockPos.containing(owner.x, owner.eyeY - 0.111, owner.z)).`is`(FluidTags.WATER)
        val inWater = eyeWater || owner.isInWater || actor.isInWater || hasWaterNearby(world, owner.blockPosition(), 4)
        escort.dryTicks = if (inWater) 0 else escort.dryTicks + 1
        val dist = actor.distanceTo(owner).toDouble()
        if (DivePolicy.shouldStop(owner.isAlive && !owner.isSpectator, owner.level() === world && actor.level() === world, PartnerOrder.ready(owner, actor), dist, escort.dryTicks)) {
            return false
        }

        PartnerMind.yieldToOrder(actor)
        Turn.hold(actor, 20)
        val submerged = eyeWater
        val rescuing = DivePolicy.needsRescue(owner.airSupply, owner.maxAirSupply, submerged) && dist <= DivePolicy.RESCUE_PULL_RANGE

        if (rescuing) {
            val lift = owner.deltaMovement
            owner.setDeltaMovement(lift.x, maxOf(lift.y, DivePolicy.RESCUE_UPWARD_SPEED), lift.z)
            owner.hurtMarked = true
            // Stop lifting the partner at the surface so it never launches out of the water and leaves bubble range.
            if (actor.isInWater && world.getFluidState(actor.blockPosition().above()).`is`(FluidTags.WATER)) {
                val partnerLift = actor.deltaMovement
                actor.setDeltaMovement(partnerLift.x, maxOf(partnerLift.y, DivePolicy.RESCUE_UPWARD_SPEED * 0.7), partnerLift.z)
                actor.hasImpulse = true
            } else {
                actor.lookControl.setLookAt(owner.x, owner.eyeY, owner.z)
            }
            world.sendParticles(owner, ParticleTypes.BUBBLE_COLUMN_UP, false, owner.x, owner.y + 0.3, owner.z, 3, 0.25, 0.3, 0.25, 0.06)
            if (!escort.rescued) {
                escort.rescued = true
                if (!actor.isSilent) {
                    world.playSound(null, owner.blockPosition(), SoundEvents.DOLPHIN_SWIM, SoundSource.NEUTRAL, 0.6f, 1.05f)
                }
                owner.displayClientMessage(Component.translatable("msg.companions.dive_rescue", actor.displayName ?: actor.name), true)
            }
        } else {
            if (DivePolicy.shouldResetRescue(owner.airSupply, submerged)) escort.rescued = false
            steerAhead(world, owner, actor)
        }

        escort.bubbleTicks++
        if ((owner.isInWater || actor.isInWater) && escort.bubbleTicks >= DivePolicy.BUBBLE_INTERVAL_TICKS) {
            escort.bubbleTicks = 0
            val midX = actor.x + (owner.x - actor.x) * 0.35
            val midY = actor.y + actor.bbHeight * 0.5
            val midZ = actor.z + (owner.z - actor.z) * 0.35
            world.sendParticles(owner, ParticleTypes.BUBBLE, false, midX, midY, midZ, 5, 0.35, 0.25, 0.35, 0.02)
            world.sendParticles(owner, ParticleTypes.BUBBLE_COLUMN_UP, false, actor.x, actor.y + 0.2, actor.z, 2, 0.2, 0.2, 0.2, 0.04)
        }

        escort.airTicks++
        if (DivePolicy.shouldGiveBubble(escort.airTicks, dist, submerged)) {
            escort.airTicks = 0
            val updated = DivePolicy.nextAir(owner.airSupply, owner.maxAirSupply)
            if (updated > owner.airSupply) {
                owner.airSupply = updated
                world.sendParticles(owner, ParticleTypes.BUBBLE, false, owner.x, owner.eyeY, owner.z, 4, 0.25, 0.2, 0.25, 0.03)
                world.playSound(null, owner.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.NEUTRAL, 0.35f, 1.2f)
            }
        }
        return true
    }

    private fun steerAhead(world: ServerLevel, owner: ServerPlayer, actor: PokemonEntity) {
        val look = owner.lookAngle
        val (lx, ly, lz) = DivePolicy.computeLeadPoint(owner.x, owner.eyeY - 0.3, owner.z, look.x, look.y, look.z)
        val goal = clampIntoWater(world, BlockPos.containing(lx, ly, lz), Vec3(lx, ly, lz))
        actor.lookControl.setLookAt(goal.x, goal.y, goal.z)
        if (actor.isInWater) {
            val delta = goal.subtract(actor.position())
            val len = delta.length()
            if (len > 0.65) {
                val speed = (len * 0.09).coerceIn(0.08, 0.24)
                val v = delta.scale(speed / len)
                actor.deltaMovement = actor.deltaMovement.scale(0.6).add(v.scale(0.4))
                actor.hasImpulse = true
            }
        } else {
            actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.15)
        }
    }

    private fun clampIntoWater(world: ServerLevel, base: BlockPos, fallback: Vec3): Vec3 {
        if (world.getFluidState(base).`is`(FluidTags.WATER)) return fallback
        for (dy in listOf(1, -1, 2, -2)) {
            val p = base.above(dy)
            if (world.getFluidState(p).`is`(FluidTags.WATER)) return Vec3(fallback.x, p.y + 0.5, fallback.z)
        }
        return fallback
    }
}
