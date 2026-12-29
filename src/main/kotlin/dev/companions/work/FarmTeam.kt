package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.PartnerOrder
import dev.companions.RangePolicy
import java.util.UUID
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.core.BlockPos
import net.minecraft.core.UUIDUtil
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3

/** Role a partner takes on a shared marked field. */
enum class FarmRole(val id: String) {
    TILL("till"),
    WATER("water"),
    SOW("sow"),
    HARVEST("harvest"),
    CARRY("carry"),
}

/** One member's role assignment synced to the trainer's client for the order wheel. */
data class FarmTeamEntry(val partner: UUID, val role: String) {
    companion object {
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, FarmTeamEntry> = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FarmTeamEntry::partner,
            ByteBufCodecs.STRING_UTF8, FarmTeamEntry::role,
            ::FarmTeamEntry,
        )
    }
}

/** Tells the client which role each partner currently holds on the marked field. */
data class FarmTeamState(val entries: List<FarmTeamEntry>) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<FarmTeamState>(
            ResourceLocation.fromNamespaceAndPath("companions", "farm_team_v1"),
        )
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, FarmTeamState> = StreamCodec.composite(
            FarmTeamEntry.CODEC.apply(ByteBufCodecs.list()), FarmTeamState::entries,
            ::FarmTeamState,
        )
    }
}

/**
 * Coordinates several partners working one marked field simultaneously.
 * Assigns each partner a role by its type, keeps block and drop reservations disjoint so no two
 * partners pick the same target, and syncs active roles to the trainer's order wheel.
 */
internal class FarmTeam(
    val owner: ServerPlayer,
    val center: Vec3,
    val chest: BlockPos?,
    val members: List<Member>,
) {
    class Member(
        val actor: PokemonEntity, val role: FarmRole, val helper: Helping,
        val tiller: FarmTill? = null, val scythe: FarmScythe? = null, val water: FarmWater? = null,
    ) {
        val id: UUID get() = actor.pokemon.uuid
        var trip: Trip? = null
    }

    private val world = owner.serverLevel()
    private val blockClaims = mutableMapOf<BlockPos, UUID>()
    private val dropClaims = mutableMapOf<UUID, UUID>()
    private val roleSet: Set<FarmRole> = members.map { it.role }.toSet()
    private var ended = false

    fun hasCarrier(): Boolean = FarmRole.CARRY in roleSet

    /** True while at least one carrier is still ready and within trainer control range. */
    fun hasActiveCarrier(): Boolean = members.any {
        it.role == FarmRole.CARRY &&
            PartnerOrder.ready(owner, it.actor) &&
            it.actor.distanceTo(owner) <= RangePolicy.PARTNER_CONTROL_RANGE
    }

    fun valid(): Boolean =
        !ended &&
            owner.level() === world &&
            owner.position().distanceTo(center) <= Farmhand.OWNER_RANGE &&
            FieldSwitch.isOn(owner) &&
            FieldSwitch.allowed(owner) &&
            members.any { PartnerOrder.ready(owner, it.actor) && it.actor.distanceTo(owner) <= RangePolicy.PARTNER_CONTROL_RANGE }

    fun canClaimBlock(partnerId: UUID, pos: BlockPos): Boolean {
        val holder = blockClaims[pos]
        return holder == null || holder == partnerId
    }

    fun claimBlock(partnerId: UUID, pos: BlockPos): Boolean {
        if (!canClaimBlock(partnerId, pos)) return false
        blockClaims[pos] = partnerId
        return true
    }

    fun releaseBlock(partnerId: UUID, pos: BlockPos) {
        if (blockClaims[pos] == partnerId) blockClaims.remove(pos)
    }

    fun canClaimDrop(partnerId: UUID, dropId: UUID): Boolean {
        val holder = dropClaims[dropId]
        return holder == null || holder == partnerId
    }

    fun claimDrop(partnerId: UUID, dropId: UUID): Boolean {
        if (!canClaimDrop(partnerId, dropId)) return false
        dropClaims[dropId] = partnerId
        return true
    }

    fun releaseDrop(partnerId: UUID, dropId: UUID) {
        if (dropClaims[dropId] == partnerId) dropClaims.remove(dropId)
    }

    fun releasePartner(partnerId: UUID) {
        blockClaims.entries.removeIf { it.value == partnerId }
        dropClaims.entries.removeIf { it.value == partnerId }
    }

    fun reservedBlocks(): Map<BlockPos, UUID> = blockClaims.toMap()

    fun sync() {
        val entries = if (ended) emptyList() else members.map { FarmTeamEntry(it.id, it.role.id) }
        send(owner, entries)
    }

    fun stop() {
        if (ended) return
        ended = true
        for (m in members) {
            m.trip?.stop()
            m.trip = null
            m.tiller?.stop()
            m.scythe?.stop()
            m.water?.stop()
            m.helper.stop()
        }
        blockClaims.clear()
        dropClaims.clear()
        send(owner, emptyList())
    }

    companion object {
        data class MemberSpec(
            val id: UUID,
            val types: Set<String>,
            val species: String = "",
            val moves: Set<String> = emptySet(),
            val speed: Int = 0,
            val hasFreeHands: Boolean = false,
        )

        /**
         * Pure deterministic role assignment for a team on one marked field.
         * Prefers giving each partner a distinct role matching its body, moves, and type:
         * - Fast blade harvesters (like Scyther) take priority for HARVEST
         * - Water prefers WATER, Grass prefers HARVEST, then SOW, Ground/Rock prefer TILL
         * - For CARRY, prefers unassigned partners with free hands (biped body from [dev.companions.AttackMotion])
         * - Remaining partners fill unclaimed roles before sharing their best fit
         */
        fun assignRoles(candidates: List<MemberSpec>): Map<UUID, FarmRole> {
            val assigned = linkedMapOf<UUID, FarmRole>()
            val used = mutableSetOf<FarmRole>()

            fun isBlade(c: MemberSpec): Boolean =
                FarmScythePolicy.isBladeHarvester(c.species, c.moves, c.speed)

            fun prefs(c: MemberSpec): List<FarmRole> {
                val lower = c.types.map { it.lowercase() }.toSet()
                return buildList {
                    if (isBlade(c)) add(FarmRole.HARVEST)
                    if ("water" in lower) add(FarmRole.WATER)
                    if ("grass" in lower) add(FarmRole.HARVEST)
                    if ("ground" in lower || "rock" in lower) add(FarmRole.TILL)
                    if ("grass" in lower) add(FarmRole.SOW)
                    add(FarmRole.CARRY)
                    add(FarmRole.HARVEST)
                    if ("water" in lower) add(FarmRole.WATER)
                }.distinct()
            }

            // Pass 0: blade harvesters claim HARVEST before type-only fallbacks.
            for (c in candidates) {
                if (isBlade(c) && FarmRole.HARVEST !in used) {
                    assigned[c.id] = FarmRole.HARVEST
                    used += FarmRole.HARVEST
                }
            }
            fun specialistRoles(types: Set<String>): List<FarmRole> {
                val lower = types.map { it.lowercase() }.toSet()
                return when {
                    "water" in lower -> listOf(FarmRole.WATER)
                    "grass" in lower -> listOf(FarmRole.HARVEST, FarmRole.SOW)
                    "ground" in lower || "rock" in lower -> listOf(FarmRole.TILL)
                    else -> emptyList()
                }
            }

            // Pass 1a: give each type specialist its first unclaimed special role.
            for (c in candidates) {
                if (c.id in assigned) continue
                val role = specialistRoles(c.types).firstOrNull { it !in used }
                if (role != null) {
                    assigned[c.id] = role
                    used += role
                }
            }
            // Pass 1b: prefer a free-handed partner for CARRY before other unassigned teammates.
            if (FarmRole.CARRY !in used) {
                val free = candidates.filter { it.id !in assigned }
                val carrier = free.firstOrNull { it.hasFreeHands } ?: free.firstOrNull()
                if (carrier != null) {
                    assigned[carrier.id] = FarmRole.CARRY
                    used += FarmRole.CARRY
                }
            }
            // Pass 1c: give any remaining unassigned candidates their first unclaimed preference.
            for (c in candidates) {
                if (c.id in assigned) continue
                val pick = prefs(c).firstOrNull { it !in used } ?: continue
                assigned[c.id] = pick
                used += pick
            }
            // Pass 2: assign remaining partners their best fit even if shared.
            for (c in candidates) {
                if (c.id in assigned) continue
                assigned[c.id] = prefs(c).first()
            }
            return assigned
        }

        fun create(owner: ServerPlayer, actors: List<PokemonEntity>, center: Vec3, chest: BlockPos?): FarmTeam {
            val specs = actors.map { a ->
                val mon = a.pokemon
                MemberSpec(
                    id = mon.uuid,
                    types = mon.types.map { it.showdownId }.toSet(),
                    species = mon.species.name,
                    moves = (0..3).mapNotNull { mon.moveSet[it]?.name }.toSet(),
                    speed = mon.speed,
                    hasFreeHands = dev.companions.AttackMotion.body(mon.species.showdownId()) == "biped",
                )
            }
            val roles = assignRoles(specs)
            lateinit var team: FarmTeam
            val members = actors.map { actor ->
                val role = roles.getValue(actor.pokemon.uuid)
                val fh = Farmhand(owner, actor, center, chest, role = role)
                val helper = Helping(owner, actor, center, fh, role = role)
                val tiller = if (role == FarmRole.TILL) FarmTill(owner, actor, center) else null
                val scythe = if (role == FarmRole.HARVEST && FarmScythePolicy.isBladeActor(actor)) {
                    FarmScythe(owner, actor, center)
                } else {
                    null
                }
                val water = if (role == FarmRole.WATER) FarmWater(owner, actor, center) else null
                Member(actor, role, helper, tiller, scythe, water)
            }
            team = FarmTeam(owner, center, chest, members)
            for (m in members) {
                m.helper.team = team
                m.helper.farm?.team = team
                m.tiller?.team = team
                m.scythe?.team = team
                m.water?.team = team
            }
            return team
        }

        fun register() {
            FarmTill.register()
            PayloadTypeRegistry.playS2C().register(FarmTeamState.TYPE, FarmTeamState.CODEC)
            ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
                send(handler.player, emptyList())
            }
        }

        private fun send(player: ServerPlayer, entries: List<FarmTeamEntry>) {
            if (ServerPlayNetworking.canSend(player, FarmTeamState.TYPE)) {
                ServerPlayNetworking.send(player, FarmTeamState(entries))
            }
        }
    }
}
