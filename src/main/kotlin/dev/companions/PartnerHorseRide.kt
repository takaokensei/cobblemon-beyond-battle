package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.animal.horse.AbstractHorse
import java.util.UUID

/** Starts a quiet follow order while a trainer rides, then yields to every explicit order. */
internal object PartnerHorseRide {
    private val active = mutableMapOf<UUID, PartnerOrder>()
    private val suppressedUntilDismount = mutableSetOf<UUID>()

    fun current(owner: ServerPlayer) = active[owner.uuid]

    fun tick(
        players: List<ServerPlayer>,
        orders: MutableMap<UUID, PartnerOrder>,
        selected: Map<UUID, UUID>,
        busy: Set<UUID>,
    ) {
        val byId = players.associateBy { it.uuid }
        for ((id, follow) in active.toMap()) {
            val owner = byId[id]
            val mounted = owner?.vehicle is AbstractHorse
            val current = orders[id]
            if (owner == null || !mounted || current !== follow || owner !== follow.owner ||
                id in busy || !PartnerOrder.ready(owner, follow.actor)
            ) {
                active.remove(id)
                if (current === follow) orders.remove(id)
                if (owner === follow.owner && mounted && current !== follow) suppressedUntilDismount += id
                follow.stop()
            }
        }
        suppressedUntilDismount.retainAll(byId.keys)

        for (owner in players) {
            val id = owner.uuid
            if (owner.vehicle !is AbstractHorse) {
                suppressedUntilDismount.remove(id)
                continue
            }
            if (id in suppressedUntilDismount || id in busy || id in orders) continue

            val party = Cobblemon.storage.getParty(owner).mapNotNull { it.entity }
            val runners = party.filter { HorseRidePolicy.isFourLegged(it.pokemon.species.resourceIdentifier.path) }
            val actor = selected[id]?.let { chosen -> runners.firstOrNull { it.pokemon.uuid == chosen } }
                ?: runners.firstOrNull()
            val ready = actor != null && PartnerOrder.ready(owner, actor)
            val inRange = actor != null && actor.distanceTo(owner) <= RangePolicy.PARTNER_CONTROL_RANGE
            if (!HorseRidePolicy.shouldStart(true, ready, inRange, false)) continue

            val follow = PartnerOrder.plan(owner, actor!!, PartnerCommand.FOLLOW) ?: continue
            orders[id] = follow
            active[id] = follow
        }
    }
}

internal object HorseRidePolicy {
    private val fourLegged = setOf(
        "arcanine", "boltund", "dachsbun", "delcatty", "deerling", "eevee", "espeon", "fidough",
        "flareon", "fennekin", "glaceon", "growlithe", "houndoom", "houndour", "jolteon", "leafeon",
        "lycanroc", "luxio", "luxray", "mightyena", "ninetales", "poochyena", "ponyta", "rapidash",
        "rockruff", "sawsbuck", "skitty", "sylveon", "umbreon", "vaporeon", "vulpix", "yamper",
    )

    fun isFourLegged(species: String) = species.lowercase() in fourLegged

    fun shouldStart(mountedOnHorse: Boolean, partnerReady: Boolean, inRange: Boolean, busy: Boolean) =
        mountedOnHorse && partnerReady && inRange && !busy
}
