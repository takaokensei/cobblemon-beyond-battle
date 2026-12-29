package dev.companions.life

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import dev.companions.AwayPartners
import dev.companions.PartnerMind
import dev.companions.PartnerOrder
import dev.companions.PartnerMood
import dev.companions.Gesture
import dev.companions.Turn
import dev.companions.serverLevel
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.pathfinder.Path
import net.minecraft.world.phys.Vec3
import java.util.UUID

internal object TwoFriends {
    internal enum class Phase { CHASE, REST }
    private data class PairKey(val first: UUID, val second: UUID)
    private data class Walk(val target: WalkTarget, val path: Path?)
    private data class Play(
        val key: PairKey,
        val trainer: ServerPlayer,
        val first: PokemonEntity,
        val second: PokemonEntity,
        val startedAt: Int,
        var phase: Phase = Phase.CHASE,
        var firstWalk: Walk? = null,
        var secondWalk: Walk? = null,
    )

    private const val FIRST_PLAY = 400
    private const val PLAY_TICKS = 80
    private val plays = mutableMapOf<PairKey, Play>()
    private val nextAt = mutableMapOf<PairKey, Long>()

    /** For the GameTests, which cannot wait for the first game. */
    fun playSoon(first: PokemonEntity, second: PokemonEntity) {
        nextAt[key(first.pokemon.uuid, second.pokemon.uuid)] = 0L
    }

    fun phase(first: PokemonEntity, second: PokemonEntity) =
        plays[key(first.pokemon.uuid, second.pokemon.uuid)]?.phase

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            if (server.overworld().gameTime % 5L != 0L) return@register
            for (play in plays.values.toList()) advance(play)
            val occupied = plays.values.flatMapTo(mutableSetOf()) { setOf(it.first.pokemon.uuid, it.second.pokemon.uuid) }
            for (trainer in server.playerList.players) {
                val partners = Cobblemon.storage.getParty(trainer).mapNotNull { it.entity }
                    .filter { it.ownerUUID == trainer.uuid && it.level() === trainer.level() }
                for (index in partners.indices) for (otherIndex in index + 1 until partners.size) {
                    val first = partners[index]
                    val second = partners[otherIndex]
                    if (first.pokemon.uuid in occupied || second.pokemon.uuid in occupied) continue
                    val key = key(first.pokemon.uuid, second.pokemon.uuid)
                    if (key in plays) continue
                    // Friends settle in first. A game right after every arrival would crowd out everything else.
                    val at = nextAt.getOrPut(key) { server.overworld().gameTime + FIRST_PLAY + first.random.nextInt(FIRST_PLAY) }
                    if (server.overworld().gameTime < at) continue
                    val distance = first.distanceToSqr(second)
                    if (!TwoFriendsPolicy.canStart(
                            distance,
                            available(trainer, first) && available(trainer, second),
                            first.hasLineOfSight(second),
                            false,
                        )
                    ) continue
                    begin(key, trainer, first, second)
                    if (key in plays) {
                        occupied.add(first.pokemon.uuid)
                        occupied.add(second.pokemon.uuid)
                    }
                }
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            plays.values.toList().forEach(::stop)
            plays.clear()
            nextAt.clear()
        }
    }

    private fun key(a: UUID, b: UUID) = if (a <= b) PairKey(a, b) else PairKey(b, a)

    private fun eligible(trainer: ServerPlayer, actor: PokemonEntity) =
        actor.isAlive && actor.distanceToSqr(trainer) <= 196.0 &&
            PartnerOrder.ready(trainer, actor) && !AwayPartners.contains(actor.uuid) &&
            PartnerMind.activity(actor) == null && PartnerMind.mood(actor)?.let { it == PartnerMood.CALM } != false

    private fun available(trainer: ServerPlayer, actor: PokemonEntity) =
        eligible(trainer, actor) && actor.onGround() && actor.navigation.isDone

    private fun begin(key: PairKey, trainer: ServerPlayer, first: PokemonEntity, second: PokemonEntity) {
        if (!Turn.free(first) || !Turn.free(second)) return
        if (!Turn.take(first, PLAY_TICKS, "play_first")) return
        if (!Turn.take(second, PLAY_TICKS, "play_second")) return Turn.done(first)
        val play = Play(key, trainer, first, second, first.tickCount)
        plays[key] = play
        PartnerMind.yieldToOrder(first)
        PartnerMind.yieldToOrder(second)
        animate(first, trainer, second)
        animate(second, trainer, first)
        first.jumpControl.jump()
        second.jumpControl.jump()
        val point = first.position().add(second.position()).scale(0.5)
        first.serverLevel().sendParticles(ParticleTypes.NOTE, point.x, point.y + 0.6, point.z,
            0, 0.0, 0.12, 0.0, 1.0)
        play.firstWalk = walk(first, second.position())
        play.secondWalk = walk(second, first.position())
        if (play.firstWalk == null || play.secondWalk == null) stop(play)
    }

    private fun walk(actor: PokemonEntity, destination: Vec3): Walk? {
        val target = WalkTarget(destination, 0.82f, 0)
        actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, target, 80L)
        if (!actor.navigation.moveTo(destination.x, destination.y, destination.z, 0.82)) return null
        return Walk(target, actor.navigation.path)
    }

    private fun advance(play: Play) {
        val a = play.first
        val b = play.second
        if (!eligible(play.trainer, a) || !eligible(play.trainer, b) ||
            a.level() !== b.level() || play.phase == Phase.CHASE &&
            (!ownsWalk(a, play.firstWalk) || !ownsWalk(b, play.secondWalk))
        ) return stop(play)
        if (play.phase == Phase.REST && (!a.navigation.isDone || !b.navigation.isDone)) return stop(play)

        val elapsed = a.tickCount - play.startedAt
        when (TwoFriendsPolicy.phase(elapsed)) {
            Phase.CHASE -> {
                if (play.phase == Phase.REST) return
                if (a.distanceToSqr(b) <= 3.2 * 3.2) startRest(play)
            }
            Phase.REST -> startRest(play)
            null -> stop(play)
        }
    }

    private fun startRest(play: Play) {
        if (play.phase == Phase.REST) return
        play.phase = Phase.REST
        stopWalk(play.first, play.firstWalk)
        stopWalk(play.second, play.secondWalk)
        play.firstWalk = null
        play.secondWalk = null
        PartnerMind.yieldToOrder(play.first)
        PartnerMind.yieldToOrder(play.second)
        play.first.lookControl.setLookAt(play.second, 20f, 20f)
        play.second.lookControl.setLookAt(play.first, 20f, 20f)
        animate(play.first, play.trainer, play.second)
        animate(play.second, play.trainer, play.first)
        val point = play.first.position().add(play.second.position()).scale(0.5)
        play.first.serverLevel().sendParticles(ParticleTypes.HEART, point.x, point.y + 0.75, point.z,
            2, 0.28, 0.12, 0.28, 0.0)
    }

    private fun animate(actor: PokemonEntity, trainer: ServerPlayer, other: PokemonEntity) {
        val viewers = PlayerLookup.tracking(actor).toMutableSet().apply {
            add(trainer)
            PlayerLookup.tracking(other).forEach { add(it) }
        }
        PlayPosableAnimationPacket(actor.id, linkedSetOf(Gesture.HAPPY, "cry"), emptyList()).sendToPlayers(viewers)
    }

    private fun ownsWalk(actor: PokemonEntity, walk: Walk?): Boolean = walk != null &&
        actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, walk.target)

    private fun stopWalk(actor: PokemonEntity, walk: Walk?) {
        if (walk == null) return
        if (actor.brain.isMemoryValue(MemoryModuleType.WALK_TARGET, walk.target))
            actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
        if (walk.path != null && actor.navigation.path === walk.path) actor.navigation.stop()
    }

    private fun stop(play: Play) {
        stopWalk(play.first, play.firstWalk)
        stopWalk(play.second, play.secondWalk)
        plays.remove(play.key, play)
        for (actor in listOf(play.first, play.second)) if (!Turn.ordered(actor)) Turn.done(actor)
        nextAt[play.key] = play.trainer.serverLevel().gameTime + 1200L + play.first.random.nextInt(1200)
    }
}

internal object TwoFriendsPolicy {
    fun canStart(distanceSquared: Double, bothReady: Boolean, visible: Boolean, coolingDown: Boolean) =
        bothReady && visible && !coolingDown && distanceSquared in 9.0..100.0

    fun phase(elapsedTicks: Int): TwoFriends.Phase? = when (elapsedTicks) {
        in 0..44 -> TwoFriends.Phase.CHASE
        in 45..74 -> TwoFriends.Phase.REST
        else -> null
    }
}
