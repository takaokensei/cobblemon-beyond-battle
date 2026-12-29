package dev.companions.fight

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.AwayPartners
import dev.companions.Defense
import dev.companions.PartnerMind
import dev.companions.Session
import dev.companions.Turn
import java.util.UUID
import kotlin.math.hypot
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.commands.Commands
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.phys.Vec3

/** Pure, Minecraft-free rules for alternating two partners against one strong hostile monster. */
object DuoTurnPolicy {
    // Ordinary unarmored zombies/skeletons/creepers have 20 HP; duo turns are reserved for tougher foes.
    const val STRONG_HP_THRESHOLD = 30.0f
    const val SEARCH_RANGE = 14.0
    const val TURN_DURATION_TICKS = 100L
    const val FLANK_DIST = 4.2
    const val SWITCH_COOLDOWN_TICKS = 15L

    data class TurnState(
        val targetId: UUID,
        val activeId: UUID,
        val waitingId: UUID,
        val turnStartedAt: Long,
        val lastSwapAt: Long,
        val swaps: Int = 0,
        val hitLanded: Boolean = false,
    )

    fun isStrongMonster(maxHealth: Float, isHostileMonster: Boolean, hasArmorOrCustomName: Boolean = false): Boolean {
        if (!isHostileMonster) return false
        return maxHealth >= STRONG_HP_THRESHOLD || hasArmorOrCustomName
    }

    /** Picks an initial ordered pair (active, waiting) given two partner UUIDs and their distances to the monster. */
    fun assignInitial(
        targetId: UUID,
        partnerA: UUID,
        distA: Double,
        partnerB: UUID,
        distB: Double,
        now: Long,
    ): TurnState {
        val (active, waiting) = if (distA <= distB) partnerA to partnerB else partnerB to partnerA
        return TurnState(
            targetId = targetId,
            activeId = active,
            waitingId = waiting,
            turnStartedAt = now,
            lastSwapAt = now,
            swaps = 0,
            hitLanded = false,
        )
    }

    /** Returns true when the active and waiting partners should trade turns. */
    fun shouldSwap(state: TurnState, now: Long, activeLandedHit: Boolean): Boolean {
        val sinceSwap = now - state.lastSwapAt
        if ((activeLandedHit || state.hitLanded) && sinceSwap >= SWITCH_COOLDOWN_TICKS) return true
        return now - state.turnStartedAt >= TURN_DURATION_TICKS
    }

    fun swap(state: TurnState, now: Long): TurnState = state.copy(
        activeId = state.waitingId,
        waitingId = state.activeId,
        turnStartedAt = now,
        lastSwapAt = now,
        swaps = state.swaps + 1,
        hitLanded = false,
    )

    /**
     * Computes a flanking stand-off position on the opposite side of the target from the active partner,
     * keeping both partners readable and out of each other's attack line.
     */
    fun flankPoint(
        targetX: Double, targetY: Double, targetZ: Double,
        activeX: Double, activeZ: Double,
        dist: Double = FLANK_DIST,
    ): Triple<Double, Double, Double> {
        val dx = targetX - activeX
        val dz = targetZ - activeZ
        val len = hypot(dx, dz)
        val (nx, nz) = if (len > 1e-4) (dx / len) to (dz / len) else 1.0 to 0.0
        // Offset opposite the active partner with a slight lateral angle so they form a clean bracket.
        val perpX = -nz * 0.35
        val perpZ = nx * 0.35
        val bx = nx + perpX
        val bz = nz + perpZ
        val blen = hypot(bx, bz).coerceAtLeast(1e-4)
        return Triple(targetX + (bx / blen) * dist, targetY, targetZ + (bz / blen) * dist)
    }
}

/**
 * Coordinates two out-of-party partners against a single strong hostile monster so they take turns
 * attacking through [Defense] and [Session] instead of overlapping hits. Trainer orders always win.
 */
class DuoTurnCoordinator : ModInitializer {
    override fun onInitialize() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(
                Commands.literal("companionsduo")
                    .then(Commands.literal("status").executes { status(it.source.playerOrException) }),
            )
        }

        ServerLivingEntityEvents.AFTER_DAMAGE.register { hurt, source, _, taken, blocked ->
            if (blocked || taken <= 0f || hurt !is Monster) return@register
            // TurnState stores Pokemon UUIDs, not PokemonEntity UUIDs.
            val attackerMonUuid = (source.entity as? PokemonEntity)?.pokemon?.uuid ?: return@register
            val now = (hurt.level() as? ServerLevel)?.gameTime ?: return@register
            for ((ownerId, state) in turns.toMap()) {
                if (state.targetId != hurt.uuid) continue
                if (state.activeId == attackerMonUuid) {
                    val marked = state.copy(hitLanded = true)
                    if (DuoTurnPolicy.shouldSwap(marked, now, activeLandedHit = true)) {
                        val next = DuoTurnPolicy.swap(marked, now)
                        turns[ownerId] = next
                        val server = (hurt.level() as? ServerLevel)?.server ?: continue
                        val owner = server.playerList.getPlayer(ownerId) ?: continue
                        announceSwap(owner, hurt, next)
                    } else {
                        turns[ownerId] = marked
                    }
                }
            }
        }

        ServerTickEvents.START_SERVER_TICK.register {
            for (session in sessions.values.toList()) {
                if (!session.state.stopped) session.beforeEntityTick()
            }
        }

        ServerTickEvents.END_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            for ((ownerId, session) in sessions.toMap()) {
                if (!session.state.stopped) {
                    session.advance(now) {}
                }
                if (session.state.stopped) {
                    sessions.remove(ownerId, session)
                }
            }

            val activeOwners = mutableSetOf<UUID>()
            for (player in server.playerList.players) {
                if (!player.isAlive || player.isSpectator || !Defense.fights(player)) {
                    stopOwner(player.uuid, now)
                    continue
                }
                val level = player.serverLevel()
                val ready = Cobblemon.storage.getParty(player).mapNotNull { it.entity }
                    .filter {
                        it.isAlive && !it.isRemoved && it.level() === level &&
                            !AwayPartners.contains(it.uuid) &&
                            !it.isBusy && !it.isBattling && !it.isSleeping && !it.isEvolving && it.beamMode == 0
                    }
                // Any active trainer order on a ready partner wins immediately over duo turns.
                val existing = turns[player.uuid]
                val orderedPartner = ready.any { actor ->
                    Turn.ordered(actor) && (existing == null || actor.pokemon.uuid == existing.activeId || actor.pokemon.uuid == existing.waitingId)
                }
                if (orderedPartner) {
                    stopOwner(player.uuid, now)
                    continue
                }
                val free = ready.filter { !Turn.ordered(it) }
                if (free.size < 2) {
                    stopOwner(player.uuid, now)
                    continue
                }

                val monster = findStrongMonster(level, player)
                if (monster == null) {
                    // Let an already-landed attack finish its short rest clip cleanly; otherwise stop.
                    val running = sessions[player.uuid]
                    if (running != null && !running.state.attempted) {
                        running.stop(now, Session.STOP_CANCELED)
                        sessions.remove(player.uuid, running)
                    }
                    turns.remove(player.uuid)
                    continue
                }

                activeOwners += player.uuid
                val byUuid = free.associateBy { it.pokemon.uuid }
                val state = if (
                    existing != null &&
                    existing.targetId == monster.uuid &&
                    existing.activeId in byUuid &&
                    existing.waitingId in byUuid
                ) {
                    if (DuoTurnPolicy.shouldSwap(existing, now, activeLandedHit = existing.hitLanded)) {
                        DuoTurnPolicy.swap(existing, now).also { announceSwap(player, monster, it) }
                    } else existing
                } else {
                    sessions.remove(player.uuid)?.stop(now, Session.STOP_CANCELED)
                    val sorted = free.sortedBy { it.distanceToSqr(monster) }
                    DuoTurnPolicy.assignInitial(
                        targetId = monster.uuid,
                        partnerA = sorted[0].pokemon.uuid,
                        distA = sorted[0].distanceTo(monster).toDouble(),
                        partnerB = sorted[1].pokemon.uuid,
                        distB = sorted[1].distanceTo(monster).toDouble(),
                        now = now,
                    )
                }
                turns[player.uuid] = state

                val activeActor = byUuid[state.activeId] ?: continue
                val waitingActor = byUuid[state.waitingId] ?: continue
                val moveFlank = now % 10L == 0L
                holdBackWaiting(level, waitingActor, activeActor, monster, moveFlank)

                val running = sessions[player.uuid]
                if (running != null && running.pokemonId != state.activeId) {
                    if (!running.state.attempted) {
                        running.stop(now, Session.STOP_CANCELED)
                        sessions.remove(player.uuid, running)
                    } else {
                        // Let the previous partner finish its short follow-through before the next steps in.
                        continue
                    }
                }
                if (player.uuid !in sessions) {
                    startActiveAttack(player, activeActor, monster, now)
                }
            }

            for (ownerId in (turns.keys + sessions.keys).toSet()) {
                if (ownerId !in activeOwners) {
                    val running = sessions[ownerId]
                    if (running != null && (!running.state.attempted || ownerId !in server.playerList.players.map { it.uuid })) {
                        running.stop(now, Session.STOP_CANCELED)
                        sessions.remove(ownerId, running)
                    }
                    turns.remove(ownerId)
                }
            }
        }

        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            stopOwner(handler.player.uuid, handler.player.server.overworld().gameTime)
        }
        CobblemonEvents.POKEMON_RECALL_PRE.subscribe { e ->
            val ownerIds = turns.entries
                .filter { (_, s) -> s.activeId == e.pokemon.uuid || s.waitingId == e.pokemon.uuid }
                .map { it.key }
            val sessionOwners = sessions.entries
                .filter { (_, s) -> s.pokemonId == e.pokemon.uuid }
                .map { it.key }
            for (ownerId in (ownerIds + sessionOwners).toSet()) {
                val now = e.pokemon.entity?.level()?.gameTime ?: 0L
                stopOwner(ownerId, now)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            clear()
        }
    }

    private fun startActiveAttack(owner: ServerPlayer, active: PokemonEntity, monster: Monster, now: Long) {
        if (Turn.ordered(active) || !Defense.fights(owner) || !Defense.isMonster(monster, owner)) return
        val (spec, slot) = Defense.move(active, monster) ?: return
        val session = Session(
            owner = owner,
            partner = active,
            slot = slot,
            blockHit = null,
            victim = monster,
            started = now,
            spec = spec,
            policy = Defense.policy(owner),
        )
        session.defending = true
        if (session.invalid() != null) return
        sessions[owner.uuid] = session
        session.begin()
    }

    private fun findStrongMonster(level: ServerLevel, player: ServerPlayer): Monster? {
        val box = player.boundingBox.inflate(DuoTurnPolicy.SEARCH_RANGE)
        return level.getEntitiesOfClass(Monster::class.java, box) { mob ->
            mob.isAlive &&
                !mob.isRemoved &&
                Defense.isMonster(mob, player) &&
                DuoTurnPolicy.isStrongMonster(
                    mob.maxHealth,
                    true,
                    mob.hasCustomName() || mob.armorSlots.any { !it.isEmpty },
                ) &&
                mob.distanceTo(player) <= DuoTurnPolicy.SEARCH_RANGE
        }.maxByOrNull { it.maxHealth - it.distanceTo(player) * 0.2f }
    }

    private fun holdBackWaiting(
        level: ServerLevel,
        waiting: PokemonEntity,
        active: PokemonEntity,
        monster: Monster,
        refreshMoveAndParticles: Boolean,
    ) {
        // Hold back every tick so Cobblemon's melee AI cannot slip in between checks.
        Defense.holdBack(waiting)
        PartnerMind.yieldToOrder(waiting)
        if (!refreshMoveAndParticles) return
        val (fx, fy, fz) = DuoTurnPolicy.flankPoint(monster.x, monster.y, monster.z, active.x, active.z)
        val goal = Vec3(fx, fy, fz)
        if (waiting.position().distanceTo(goal) > 1.2) {
            waiting.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.15f, 1), 16L)
            waiting.navigation.moveTo(goal.x, goal.y, goal.z, 1.15)
        } else {
            waiting.navigation.stop()
        }
        waiting.lookControl.setLookAt(monster)
        level.sendParticles(ParticleTypes.CRIT, active.x, active.boundingBox.maxY + 0.35, active.z, 1, 0.1, 0.1, 0.1, 0.0)
    }

    private fun announceSwap(owner: ServerPlayer, monster: Monster, state: DuoTurnPolicy.TurnState) {
        val actor = Cobblemon.storage.getParty(owner).firstOrNull { it.uuid == state.activeId }?.entity ?: return
        owner.displayClientMessage(
            Component.translatable("duo.companions.turn", actor.displayName ?: actor.name, monster.displayName ?: monster.name),
            true,
        )
    }

    companion object {
        private val turns = mutableMapOf<UUID, DuoTurnPolicy.TurnState>()
        private val sessions = mutableMapOf<UUID, Session>()

        private fun stopOwner(ownerId: UUID, now: Long) {
            sessions.remove(ownerId)?.stop(now, Session.STOP_CANCELED)
            turns.remove(ownerId)
        }

        fun status(owner: ServerPlayer): Int {
            val state = turns[owner.uuid]
            if (state == null) {
                owner.displayClientMessage(Component.translatable("duo.companions.idle"), true)
                return 1
            }
            val activeMon = Cobblemon.storage.getParty(owner).firstOrNull { it.uuid == state.activeId }
            val name = activeMon?.getDisplayName() ?: Component.literal("?")
            owner.displayClientMessage(Component.translatable("duo.companions.status", name, state.swaps), true)
            return 1
        }

        fun stateFor(ownerId: UUID): DuoTurnPolicy.TurnState? = turns[ownerId]

        fun clear() {
            for (session in sessions.values.toList()) {
                session.stop(session.state.started, Session.STOP_CANCELED)
            }
            sessions.clear()
            turns.clear()
        }
    }
}
