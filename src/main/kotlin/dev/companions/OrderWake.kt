package dev.companions

import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.block.entity.HealingMachineBlockEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.entity.pokemon.ai.tasks.WakeUpTask
import com.cobblemon.mod.common.util.isInBattle
import net.minecraft.server.level.ServerPlayer
import java.util.WeakHashMap

/** Only explicit orders may interrupt sleep. The normal order owns the target and cancellation. */
internal object OrderWake {
    private const val TICKS = 10
    private val until = WeakHashMap<PokemonEntity, Int>()

    fun waiting(actor: PokemonEntity): Boolean {
        val end = until[actor] ?: return false
        if (actor.tickCount < end) return true
        until.remove(actor)
        return false
    }

    fun refusal(owner: ServerPlayer, actor: PokemonEntity): String? = when {
        actor.isBattling || owner.isInBattle() -> "msg.companions.wake.battle"
        HealingMachineBlockEntity.isUsingHealer(owner) -> "msg.companions.wake.healing"
        actor.tethering != null || actor.pokemon.tetheringId != null -> "msg.companions.wake.pasture"
        actor.pokemon.status?.status == Statuses.SLEEP -> "msg.companions.wake.status"
        else -> null
    }

    /** Call after preflight, before releasing the previous stay or follow pose. */
    fun begin(owner: ServerPlayer, actor: PokemonEntity, previous: PartnerOrder?) {
        if (waiting(actor)) return
        val asleep = actor.brain.hasMemoryValue(CobblemonMemories.POKEMON_SLEEPING)
        val nap = previous?.actor === actor && previous.napping
        if (!asleep && !actor.isSleeping && !nap && !PartnerMind.napping(actor)) return

        PartnerMind.yieldToOrder(actor)
        if (asleep) {
            // WakeUpTask requires drowsiness to have ended. Never clear a persistent status ourselves.
            actor.brain.eraseMemory(CobblemonMemories.POKEMON_DROWSY)
            WakeUpTask.create().tryStart(actor.serverLevel(), actor, actor.level().gameTime)
        }
        if (actor.isSleeping) actor.stopSleeping()
        actor.navigation.stop()
        Turn.hold(actor, TICKS)
        until[actor] = actor.tickCount + TICKS
        Viewers.playGesture(actor, setOf(Gesture.WAKE), owner)
    }
}
