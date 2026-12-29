package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import java.util.UUID
import kotlin.math.sqrt
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.commands.Commands
import net.minecraft.core.HolderLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.datafix.DataFixTypes
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.level.saveddata.SavedData

enum class MemoryKind(val id: String) {
    FIRST_MET("first_met"),
    BIG_FIGHT("big_fight"),
    FAVORITE_SPOT("favorite_spot");

    companion object {
        fun byId(id: String): MemoryKind? = entries.firstOrNull { it.id == id }
    }
}

data class MemoryEntry(
    val kind: MemoryKind,
    val dimension: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val gameTime: Long,
    val label: String = "",
)

/** Pure, Minecraft-free rules for recording, bounding, and recalling partner memories. */
object PartnerMemoryPolicy {
    const val MAX_MEMORIES = 6
    const val MAX_BIG_FIGHTS = 4
    const val RETURN_RADIUS = 10.0
    const val EXIT_RADIUS = 20.0
    const val MIN_FIGHT_SPACING = 16.0
    const val REACT_COOLDOWN_TICKS = 2400L

    fun distance(ax: Double, ay: Double, az: Double, bx: Double, by: Double, bz: Double): Double {
        val dx = ax - bx
        val dy = ay - by
        val dz = az - bz
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    /** Returns an updated bounded memory list after recording [entry]. */
    fun record(existing: List<MemoryEntry>, entry: MemoryEntry): List<MemoryEntry> {
        val list = existing.toMutableList()
        when (entry.kind) {
            MemoryKind.FIRST_MET -> {
                if (list.any { it.kind == MemoryKind.FIRST_MET }) return existing
                list += entry
            }
            MemoryKind.FAVORITE_SPOT -> {
                list.removeAll { it.kind == MemoryKind.FAVORITE_SPOT }
                list += entry
            }
            MemoryKind.BIG_FIGHT -> {
                val tooClose = list.any {
                    it.kind == MemoryKind.BIG_FIGHT &&
                        it.dimension == entry.dimension &&
                        distance(
                            it.x.toDouble(), it.y.toDouble(), it.z.toDouble(),
                            entry.x.toDouble(), entry.y.toDouble(), entry.z.toDouble(),
                        ) < MIN_FIGHT_SPACING
                }
                if (tooClose) return existing
                list += entry
                while (list.count { it.kind == MemoryKind.BIG_FIGHT } > MAX_BIG_FIGHTS) {
                    val oldestIdx = list.indexOfFirst { it.kind == MemoryKind.BIG_FIGHT }
                    if (oldestIdx >= 0) list.removeAt(oldestIdx) else break
                }
            }
        }
        // Keep FIRST_MET and FAVORITE_SPOT safe when trimming older BIG_FIGHT entries.
        while (list.size > MAX_MEMORIES) {
            val dropIdx = list.indexOfFirst { it.kind == MemoryKind.BIG_FIGHT }
                .takeIf { it >= 0 } ?: 0
            list.removeAt(dropIdx)
        }
        return list
    }

    /**
     * Picks the closest memory in [dimension] that the partner has returned to after having left it,
     * provided [now] is past the reaction cooldown.
     */
    fun matchReturn(
        entries: List<MemoryEntry>,
        dimension: String,
        x: Double,
        y: Double,
        z: Double,
        now: Long,
        lastReactTick: Long,
        wasAway: Set<MemoryKind>,
    ): MemoryEntry? {
        if (entries.isEmpty()) return null
        if (now - lastReactTick < REACT_COOLDOWN_TICKS) return null
        return entries.filter {
            it.dimension == dimension &&
                it.kind in wasAway &&
                distance(x, y, z, it.x + 0.5, it.y + 0.5, it.z + 0.5) <= RETURN_RADIUS
        }.minByOrNull {
            distance(x, y, z, it.x + 0.5, it.y + 0.5, it.z + 0.5)
        }
    }

    fun isAway(entry: MemoryEntry, dimension: String, x: Double, y: Double, z: Double): Boolean =
        entry.dimension != dimension ||
            distance(x, y, z, entry.x + 0.5, entry.y + 0.5, entry.z + 0.5) >= EXIT_RADIUS
}

/** World-persisted storage of per-partner memories. */
internal class PartnerMemoryData : SavedData() {
    val byPartner: MutableMap<UUID, List<MemoryEntry>> = mutableMapOf()

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        val partnersTag = CompoundTag()
        for ((uuid, entries) in byPartner) {
            val list = ListTag()
            for (e in entries) {
                val et = CompoundTag()
                et.putString("kind", e.kind.id)
                et.putString("dim", e.dimension)
                et.putInt("x", e.x)
                et.putInt("y", e.y)
                et.putInt("z", e.z)
                et.putLong("t", e.gameTime)
                if (e.label.isNotEmpty()) et.putString("label", e.label)
                list.add(et)
            }
            partnersTag.put(uuid.toString(), list)
        }
        tag.put("partners", partnersTag)
        return tag
    }

    fun entries(partnerId: UUID): List<MemoryEntry> = byPartner[partnerId].orEmpty()

    fun add(partnerId: UUID, entry: MemoryEntry): Boolean {
        val before = byPartner[partnerId].orEmpty()
        val after = PartnerMemoryPolicy.record(before, entry)
        if (after == before) return false
        byPartner[partnerId] = after
        setDirty()
        return true
    }

    fun clear(partnerId: UUID): Boolean {
        if (byPartner.remove(partnerId) == null) return false
        setDirty()
        return true
    }

    companion object {
        private const val NAME = "companions_partner_memories"

        private val FACTORY = Factory(
            { PartnerMemoryData() },
            { tag, _ -> load(tag) },
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE,
        )

        private fun load(tag: CompoundTag): PartnerMemoryData {
            val data = PartnerMemoryData()
            val partnersTag = tag.getCompound("partners")
            for (key in partnersTag.allKeys) {
                val uuid = runCatching { UUID.fromString(key) }.getOrNull() ?: continue
                val list = partnersTag.getList(key, Tag.TAG_COMPOUND.toInt())
                val parsed = mutableListOf<MemoryEntry>()
                for (i in 0 until list.size) {
                    val et = list.getCompound(i)
                    val kind = MemoryKind.byId(et.getString("kind")) ?: continue
                    parsed += MemoryEntry(
                        kind = kind,
                        dimension = et.getString("dim"),
                        x = et.getInt("x"),
                        y = et.getInt("y"),
                        z = et.getInt("z"),
                        gameTime = et.getLong("t"),
                        label = et.getString("label"),
                    )
                }
                if (parsed.isNotEmpty()) data.byPartner[uuid] = parsed
            }
            return data
        }

        fun get(level: ServerLevel): PartnerMemoryData =
            level.server.overworld().dataStorage.computeIfAbsent(FACTORY, NAME)
    }
}

/** Remembers where you met, big fights, and a favorite spot, and reacts gently when you return. */
class PartnerMemory : ModInitializer {
    override fun onInitialize() {
        ServerEntityEvents.ENTITY_LOAD.register { entity, level ->
            if (entity !is PokemonEntity || level !is ServerLevel) return@register
            val owner = entity.pokemon.getOwnerPlayer() ?: return@register
            if (Cobblemon.storage.getParty(owner).none { it === entity.pokemon }) return@register
            val pos = entity.blockPosition()
            PartnerMemoryData.get(level).add(
                entity.pokemon.uuid,
                MemoryEntry(
                    kind = MemoryKind.FIRST_MET,
                    dimension = level.dimension().location().toString(),
                    x = pos.x,
                    y = pos.y,
                    z = pos.z,
                    gameTime = level.gameTime,
                ),
            )
        }

        ServerLivingEntityEvents.AFTER_DEATH.register { victim, _ ->
            if (victim !is Monster) return@register
            val level = victim.level() as? ServerLevel ?: return@register
            val nearPartners = level.getEntitiesOfClass(PokemonEntity::class.java, victim.boundingBox.inflate(12.0)) {
                it.isAlive && it.pokemon.getOwnerPlayer() != null
            }
            val pos = victim.blockPosition()
            val dim = level.dimension().location().toString()
            val label = victim.type.descriptionId
            val data = PartnerMemoryData.get(level)
            for (partner in nearPartners) {
                if (data.add(
                        partner.pokemon.uuid,
                        MemoryEntry(MemoryKind.BIG_FIGHT, dim, pos.x, pos.y, pos.z, level.gameTime, label),
                    )
                ) {
                    awayFrom.getOrPut(partner.pokemon.uuid) { mutableSetOf() }.remove(MemoryKind.BIG_FIGHT)
                }
            }
        }

        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(
                Commands.literal("partnermemory")
                    .then(Commands.literal("spot").executes { saveSpot(it.source.playerOrException) })
                    .then(Commands.literal("list").executes { listMemories(it.source.playerOrException) })
                    .then(Commands.literal("forget").executes { forgetMemories(it.source.playerOrException) }),
            )
        }

        ServerTickEvents.END_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            if (now % 40L != 0L) return@register
            for (player in server.playerList.players) {
                if (!player.isAlive || player.isSpectator) continue
                val level = player.serverLevel()
                val dim = level.dimension().location().toString()
                val data = PartnerMemoryData.get(level)
                for (mon in Cobblemon.storage.getParty(player)) {
                    val actor = mon.entity ?: continue
                    if (!actor.isAlive || actor.isRemoved || actor.level() !== level) continue
                    if (actor.isBusy || actor.isBattling || actor.isSleeping || actor.isEvolving || actor.beamMode != 0) continue
                    val entries = data.entries(mon.uuid)
                    if (entries.isEmpty()) continue
                    val away = awayFrom.getOrPut(mon.uuid) { mutableSetOf() }
                    for (entry in entries) {
                        if (PartnerMemoryPolicy.isAway(entry, dim, actor.x, actor.y, actor.z)) {
                            away += entry.kind
                        }
                    }
                    val last = lastReact[mon.uuid] ?: -PartnerMemoryPolicy.REACT_COOLDOWN_TICKS
                    val match = PartnerMemoryPolicy.matchReturn(entries, dim, actor.x, actor.y, actor.z, now, last, away)
                        ?: continue
                    away.remove(match.kind)
                    lastReact[mon.uuid] = now
                    react(level, player, actor, match)
                }
            }
        }

        ServerLifecycleEvents.SERVER_STOPPED.register {
            lastReact.clear()
            awayFrom.clear()
        }
    }

    companion object {
        private val lastReact = mutableMapOf<UUID, Long>()
        private val awayFrom = mutableMapOf<UUID, MutableSet<MemoryKind>>()

        private fun activePartner(player: ServerPlayer): PokemonEntity? =
            Cobblemon.storage.getParty(player).mapNotNull { it.entity }
                .filter { it.isAlive && !it.isRemoved && it.level() === player.level() }
                .minByOrNull { it.distanceToSqr(player) }

        fun saveSpot(player: ServerPlayer): Int {
            val actor = activePartner(player) ?: run {
                player.displayClientMessage(Component.translatable("memory.companions.no_partner"), true)
                return 0
            }
            val level = player.serverLevel()
            val pos = player.blockPosition()
            val entry = MemoryEntry(
                kind = MemoryKind.FAVORITE_SPOT,
                dimension = level.dimension().location().toString(),
                x = pos.x,
                y = pos.y,
                z = pos.z,
                gameTime = level.gameTime,
            )
            PartnerMemoryData.get(level).add(actor.pokemon.uuid, entry)
            awayFrom.getOrPut(actor.pokemon.uuid) { mutableSetOf() }.remove(MemoryKind.FAVORITE_SPOT)
            level.sendParticles(ParticleTypes.HEART, actor.x, actor.boundingBox.maxY + 0.35, actor.z, 5, 0.25, 0.15, 0.25, 0.0)
            player.displayClientMessage(
                Component.translatable("memory.companions.saved_spot", actor.displayName ?: actor.name, pos.x, pos.y, pos.z),
                true,
            )
            return 1
        }

        fun listMemories(player: ServerPlayer): Int {
            val actor = activePartner(player) ?: run {
                player.displayClientMessage(Component.translatable("memory.companions.no_partner"), true)
                return 0
            }
            val entries = PartnerMemoryData.get(player.serverLevel()).entries(actor.pokemon.uuid)
            if (entries.isEmpty()) {
                player.displayClientMessage(
                    Component.translatable("memory.companions.none", actor.displayName ?: actor.name),
                    false,
                )
                return 1
            }
            player.displayClientMessage(
                Component.translatable("memory.companions.header", actor.displayName ?: actor.name, entries.size),
                false,
            )
            for (e in entries) {
                val label = if (e.label.isNotEmpty()) Component.translatable(e.label) else Component.literal(e.dimension)
                player.displayClientMessage(
                    Component.translatable("memory.companions.entry.${e.kind.id}", e.x, e.y, e.z, label),
                    false,
                )
            }
            return 1
        }

        fun forgetMemories(player: ServerPlayer): Int {
            val actor = activePartner(player) ?: run {
                player.displayClientMessage(Component.translatable("memory.companions.no_partner"), true)
                return 0
            }
            PartnerMemoryData.get(player.serverLevel()).clear(actor.pokemon.uuid)
            awayFrom.remove(actor.pokemon.uuid)
            lastReact.remove(actor.pokemon.uuid)
            player.displayClientMessage(
                Component.translatable("memory.companions.forgot", actor.displayName ?: actor.name),
                true,
            )
            return 1
        }

        fun entriesFor(level: ServerLevel, partnerId: UUID): List<MemoryEntry> =
            PartnerMemoryData.get(level).entries(partnerId)

        private fun react(level: ServerLevel, owner: ServerPlayer, actor: PokemonEntity, entry: MemoryEntry) {
            actor.lookControl.setLookAt(entry.x + 0.5, entry.y + 0.5, entry.z + 0.5)
            when (entry.kind) {
                MemoryKind.FIRST_MET, MemoryKind.FAVORITE_SPOT -> {
                    level.sendParticles(ParticleTypes.HEART, actor.x, actor.boundingBox.maxY + 0.35, actor.z, 4, 0.25, 0.15, 0.25, 0.0)
                    level.playSound(null, actor.x, actor.y, actor.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45f, 1.3f)
                    actor.cry()
                }
                MemoryKind.BIG_FIGHT -> {
                    level.sendParticles(ParticleTypes.ENCHANT, actor.x, actor.boundingBox.maxY + 0.3, actor.z, 6, 0.3, 0.2, 0.3, 0.1)
                }
            }
            owner.displayClientMessage(
                Component.translatable("memory.companions.recall.${entry.kind.id}", actor.displayName ?: actor.name),
                true,
            )
        }
    }
}
