package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

enum class RivalPhase { STARE, SHOW_OFF, LOOK_AWAY, DONE }

/** A short, harmless rivalry between two confident partners owned by the same trainer. */
object PartnerRivals {
    private data class Key(val first: UUID, val second: UUID) {
        companion object {
            fun of(a: PokemonEntity, b: PokemonEntity): Key =
                if (a.uuid.toString() < b.uuid.toString()) Key(a.uuid, b.uuid) else Key(b.uuid, a.uuid)
        }
    }

    private data class Scene(
        val owner: UUID,
        val first: PokemonEntity,
        val second: PokemonEntity,
        val startedAt: Long,
        var phase: RivalPhase? = null,
    )

    private val active = mutableMapOf<Key, Scene>()
    private val nextAt = mutableMapOf<Key, Long>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerLifecycleEvents.SERVER_STOPPED.register {
            active.values.forEach(::release)
            active.clear()
            nextAt.clear()
        }
    }

    private fun tick(server: MinecraftServer) {
        val now = server.overworld().gameTime
        for ((key, scene) in active.toMap()) {
            val owner = server.playerList.getPlayer(scene.owner)
            if (owner == null || !canContinue(owner, scene)) {
                finish(key, scene, now, interrupted = true)
                continue
            }
            val phase = RivalryRules.phase((now - scene.startedAt).toInt())
            if (phase == RivalPhase.DONE) {
                finish(key, scene, now, interrupted = false)
                continue
            }
            if (phase != scene.phase) {
                scene.phase = phase
                if (phase == RivalPhase.SHOW_OFF) showOff(owner, scene)
            }
            when (phase) {
                RivalPhase.STARE, RivalPhase.SHOW_OFF -> faceEachOther(scene)
                RivalPhase.LOOK_AWAY -> lookAway(scene)
                RivalPhase.DONE -> Unit
            }
        }
        if (now % 5L != 0L) return

        val occupied = active.values.flatMapTo(HashSet()) { listOf(it.first.uuid, it.second.uuid) }
        for (owner in server.playerList.players) {
            val partners = com.cobblemon.mod.common.Cobblemon.storage.getParty(owner).mapNotNull { it.entity }
                .filter { it.uuid !in occupied && ready(owner, it) && RivalryRules.isConfident(it.pokemon.nature.name.path) }
            for (i in partners.indices) {
                for (j in i + 1 until partners.size) {
                    val first = partners[i]
                    val second = partners[j]
                    if (first.uuid in occupied || second.uuid in occupied) continue
                    val key = Key.of(first, second)
                    if (key in active || now < (nextAt[key] ?: 0L)) continue
                    if (!RivalryRules.canStart(
                            first.pokemon.nature.name.path,
                            second.pokemon.nature.name.path,
                            ready(owner, first) && ready(owner, second) && Turn.free(first) && Turn.free(second),
                            first.distanceToSqr(second),
                        )
                    ) continue
                    start(owner, first, second, key, now)
                    occupied += first.uuid
                    occupied += second.uuid
                }
            }
        }
    }

    private fun ready(owner: ServerPlayer, actor: PokemonEntity) =
        PartnerOrder.ready(owner, actor) && actor.onGround() && actor.navigation.isDone

    private fun start(owner: ServerPlayer, first: PokemonEntity, second: PokemonEntity, key: Key, now: Long) {
        // Clear the existing shared play pause before reserving both partners for the same scene.
        PartnerMind.yieldToOrder(first)
        PartnerMind.yieldToOrder(second)
        if (!Turn.take(first, 50, Gesture.DANCE)) return
        if (!Turn.take(second, 50, Gesture.DANCE)) {
            Turn.done(first)
            return
        }
        active[key] = Scene(owner.uuid, first, second, now)
    }

    private fun canContinue(owner: ServerPlayer, scene: Scene) =
        ready(owner, scene.first) && ready(owner, scene.second) &&
            scene.first.level() === scene.second.level() &&
            RivalryRules.canContinue(
                ready = true,
                ordered = Turn.ordered(scene.first) || Turn.ordered(scene.second),
                distanceSquared = scene.first.distanceToSqr(scene.second),
            )

    private fun faceEachOther(scene: Scene) {
        scene.first.lookControl.setLookAt(scene.second, 35f, 25f)
        scene.second.lookControl.setLookAt(scene.first, 35f, 25f)
    }

    private fun showOff(owner: ServerPlayer, scene: Scene) {
        val viewers = PlayerLookup.tracking(scene.first).toMutableSet().apply {
            add(owner)
            addAll(PlayerLookup.tracking(scene.second))
        }
        PlayPosableAnimationPacket(scene.first.id, setOf(Gesture.SHAKE), emptyList()).sendToPlayers(viewers)
        PlayPosableAnimationPacket(scene.second.id, setOf(Gesture.DANCE), emptyList()).sendToPlayers(viewers)
    }

    private fun lookAway(scene: Scene) {
        val first = scene.first
        val second = scene.second
        first.lookControl.setLookAt(first.x + (first.x - second.x), first.eyeY, first.z + (first.z - second.z))
        second.lookControl.setLookAt(second.x + (second.x - first.x), second.eyeY, second.z + (second.z - first.z))
    }

    private fun finish(key: Key, scene: Scene, now: Long, interrupted: Boolean) {
        active.remove(key)
        release(scene)
        nextAt[key] = now + if (interrupted) 100 else 400 + scene.first.random.nextInt(401)
    }

    private fun release(scene: Scene) {
        Turn.done(scene.first)
        Turn.done(scene.second)
    }
}

/** Pure interaction rules shared by the server behavior and tests. */
object RivalryRules {
    private val confidentNatures = setOf("adamant", "brave", "bold", "impish", "naughty", "rash", "sassy")

    @JvmStatic fun isConfident(nature: String) = nature.lowercase() in confidentNatures

    @JvmStatic
    fun canStart(firstNature: String, secondNature: String, bothReady: Boolean, distanceSquared: Double) =
        bothReady && isConfident(firstNature) && isConfident(secondNature) && distanceSquared in 1.44..20.25

    @JvmStatic
    fun canContinue(ready: Boolean, ordered: Boolean, distanceSquared: Double) =
        ready && !ordered && distanceSquared <= 25.0

    @JvmStatic
    fun phase(age: Int): RivalPhase = when {
        age < 0 -> RivalPhase.DONE
        age < 12 -> RivalPhase.STARE
        age < 28 -> RivalPhase.SHOW_OFF
        age < 43 -> RivalPhase.LOOK_AWAY
        else -> RivalPhase.DONE
    }
}
