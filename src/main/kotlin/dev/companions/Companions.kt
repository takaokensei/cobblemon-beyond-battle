package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.brigadier.arguments.StringArgumentType
import dev.companions.action.MoveCatalog
import dev.companions.action.MoveSpec
import dev.companions.life.PartnerSharedFind
import dev.companions.life.PartnerArrowLook
import dev.companions.life.PartnerBeg
import dev.companions.life.PartnerLeaves
import dev.companions.life.PartnerSunset
import dev.companions.life.PetCuriosity
import dev.companions.life.FishingWatch
import dev.companions.life.ShakeDry
import dev.companions.work.Farmhand
import dev.companions.work.FarmTeam
import dev.companions.work.FieldPlan
import dev.companions.work.Helping
import dev.companions.work.FieldSwitch
import dev.companions.work.Trip
import dev.companions.work.say
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Mob
import org.slf4j.LoggerFactory
import java.util.UUID

internal val LOG = LoggerFactory.getLogger("companions")
internal fun ServerPlayer.tell(message: String) = displayClientMessage(Component.literal(message), true)
internal fun ServerPlayer.tellKey(key: String, vararg args: Any) = displayClientMessage(Component.translatable(key, *args), true)
internal fun ServerPlayer.tellReason(keyOrText: String, vararg args: Any) = displayClientMessage(
    if (keyOrText.startsWith("msg.companions.")) Component.translatable(keyOrText, *args)
    else Component.literal(keyOrText),
    true,
)

private data class PendingConfirmation(val order: ParsedOrder, val expiresAt: Long)

class Companions : ModInitializer {
    /** Closer than this, an aimed job needs no trip. What the partner found by itself almost always does. */
    private val TRIP_FROM = 14.0
    private val SEARCH_FROM = 6.0
    private val tracing = java.lang.Boolean.getBoolean("companions.trace")
    private val helpers = mutableMapOf<UUID, Helping>()
    private val farmTeams = mutableMapOf<UUID, FarmTeam>()
    private val trips = mutableMapOf<UUID, Trip>()
    private val partnerOrders = mutableMapOf<UUID, PartnerOrder>()
    private val rides = mutableMapOf<UUID, SurfRide>()
    private val active = mutableMapOf<UUID, Session>()
    /** Follow and stay go on after the partner defended its trainer. */
    private val resume = mutableMapOf<UUID, PartnerOrder>()
    private val readyAt = mutableMapOf<UUID, Long>()
    private val gates = mutableMapOf<UUID, OrderGate>()
    private val selectedPartner = mutableMapOf<UUID, UUID>()
    private val pendingConfirm = mutableMapOf<UUID, PendingConfirmation>()

    private val conflicts by lazy {
        listOf("fightorflight", "cobblemonfield", "cobbleguard", "cobblestrike", "cobblemon_synchro_machine", "mobsbegone")
            .filter { FabricLoader.getInstance().isModLoaded(it) }
    }

    override fun onInitialize() {
        ServerSettings.register()
        CompanionMilestones.register()
        CompanionsSounds.registerAll()
        SleepSounds.register()
        FieldSwitch.register()
        FarmTeam.register()
        PartnerFootprints.register()
        TraceBubbles.register()
        GoodMorning.register()
        Defense.register()
        PartnerGroup.register()
        SaddleWork.primaryHandler = ::saddlePrimary
        MonsterImpact.register()
        CarryVisual.register()
        Mirror.register()
        PartnerSharedFind.register()
        PetCuriosity.register()
        FishingWatch.register()
        ShakeDry.register()
        PartnerBeg.register()
        PartnerLeaves.register()
        dev.companions.life.CatchFall.register()
        DiveEscort.register()
        FamilyPhoto.register()
        Turn.ordered = { actor ->
            active.values.any { it.partner === actor } || partnerOrders.values.any { it.actor === actor } ||
                trips.values.any { it.actor === actor } || helpers.values.any { it.actor === actor } ||
                DiveEscort.isEscorting(actor) || dev.companions.work.DigTreasure.isActive(actor) || FamilyPhoto.isActive(actor)
        }
        PartnerRivals.register()
        EdgeAwareness.register()
        PartnerRain.register(Turn.ordered)
        PartnerSunset.register()
        LifeThunder.register(Turn.ordered)
        LifeStatic.register()
        dev.companions.life.BellManners.register()
        LifeJumpers.register()
        LifeVillage.register()
        dev.companions.life.PartnerRelief.register()
        PayloadTypeRegistry.playS2C().register(CastFrame.TYPE, CastFrame.CODEC)
        PayloadTypeRegistry.playS2C().register(FindPartnerFrame.TYPE, FindPartnerFrame.CODEC)
        PayloadTypeRegistry.playC2S().register(DirectOrder.TYPE, DirectOrder.CODEC)

        ServerPlayNetworking.registerGlobalReceiver(DirectOrder.TYPE) { order, context ->
            val p = context.player()
            val gate = gates.getOrPut(p.uuid) { OrderGate() }
            val now = p.serverLevel().server.overworld().gameTime
            if (order.sequence <= 0 || !gate.open(order.sequence, now)) return@registerGlobalReceiver
            when (order.kind) {
                OrderPacketKind.CANCEL -> {
                    gate.cancel(order.sequence)
                    cancelOrder(p)
                }
                OrderPacketKind.CYCLE_PARTNER -> {
                    if (gate.take(order.sequence, now)) cyclePartner(p)
                }
                OrderPacketKind.TRIGGER_PRIMARY -> {
                    if (gate.take(order.sequence, now)) {
                        val pending = pendingConfirm.remove(p.uuid)
                        if (pending != null && now <= pending.expiresAt && pending.order.moveId != null) {
                            if (pending.order.isGatherRequest) work(p, Gather.WOOD, pending.order.name)
                            else start(p, pending.order.moveId, bench = false, pending.order.name)
                        } else if (p.isShiftKeyDown) {
                            FieldSwitch.choose(p, !FieldSwitch.isOn(p))
                        } else if (SurfRide.mount(p) != null) {
                            start(p, "surf", bench = false)
                        } else if (SaddleWork.mountedPartner(p) != null) {
                            saddlePrimary(p)
                        } else if (FieldSwitch.isOn(p)) {
                            work(p)
                        } else {
                            start(p, primaryMove(p), bench = false)
                        }
                    }
                }
                OrderPacketKind.HOLD_PRIMARY -> rides[p.uuid]?.let { it.holding = true } ?: active[p.uuid]?.hold()
                OrderPacketKind.RELEASE_PRIMARY -> rides[p.uuid]?.let { it.holding = false } ?: active[p.uuid]?.release()
                OrderPacketKind.CONFIRM_PENDING -> {
                    if (gate.take(order.sequence, now)) {
                        confirmPending(p, now)
                    }
                }
                OrderPacketKind.TEXT_OR_VOICE_ORDER -> {
                    if (gate.take(order.sequence, now)) {
                        handlePhrase(p, order.text, order.fromVoice, order.confidence)
                    }
                }
            }
        }

        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            val root = Commands.literal("companions")
            root.then(Commands.literal("stop").executes { cancelOrder(it.source.playerOrException); 1 })
            root.then(Commands.literal("status").executes { status(it.source.playerOrException) })
            root.then(Commands.literal("partner").executes { cyclePartner(it.source.playerOrException) })
            root.then(Commands.literal("order").then(Commands.argument("phrase", StringArgumentType.greedyString())
                .executes { ctx ->
                    handlePhrase(
                        p = ctx.source.playerOrException,
                        phrase = StringArgumentType.getString(ctx, "phrase"),
                        fromVoice = false,
                        confidence = 1.0f,
                    )
                }))
            root.then(Commands.literal("work")
                .executes { work(it.source.playerOrException) }
                .then(Commands.literal("on").executes { FieldSwitch.choose(it.source.playerOrException, true) })
                .then(Commands.literal("off").executes { FieldSwitch.choose(it.source.playerOrException, false) })
                .then(Commands.literal("allow").executes { FieldSwitch.allow(it.source.playerOrException, true) })
                .then(Commands.literal("deny").executes { FieldSwitch.allow(it.source.playerOrException, false) }))
            root.then(Commands.literal("defense")
                .then(Commands.literal("on").executes { Defense.choose(it.source.playerOrException, true) })
                .then(Commands.literal("off").executes { Defense.choose(it.source.playerOrException, false) })
                .then(Commands.literal("allow").executes { Defense.allow(it.source.playerOrException, true) })
                .then(Commands.literal("deny").executes { Defense.allow(it.source.playerOrException, false) }))
            val debug = Commands.literal("debug")
                .then(Commands.literal("range").executes {
                    val p = it.source.playerOrException
                    if (!p.hasPermissions(2) || conflicts.isNotEmpty()) {
                        p.tellKey("msg.companions.debug_unavailable")
                        0
                    } else start(p, MOVE, bench = true)
                })
                .then(Commands.literal("test").executes {
                    val p = it.source.playerOrException
                    if (!p.hasPermissions(2) || conflicts.isNotEmpty()) {
                        p.tellKey("msg.companions.debug_unavailable")
                        0
                    } else start(p, MOVE, bench = false)
                })
            root.then(debug)
            dispatcher.register(root)
        }

        // Drive brain memory & stop navigation BEFORE Cobblemon AI ticks.
        ServerTickEvents.START_SERVER_TICK.register { server ->
            PartnerHorseRide.tick(server.playerList.players, partnerOrders, selectedPartner, helpers.keys + trips.keys + active.keys + farmTeams.keys)
            val now = server.overworld().gameTime
            for (helper in helpers.values.toList()) if (!OrderWake.waiting(helper.actor)) advanceHelper(helper, now)
            for (team in farmTeams.values.toList()) advanceTeam(team, now)
            for (trip in trips.values.toList()) {
                if (OrderWake.waiting(trip.actor)) continue
                if (!trip.tick(::workFar) && trips.remove(trip.owner.uuid, trip) && trip.lost && trip.owner.uuid !in helpers) tryAnother(trip)
            }
            for (order in partnerOrders.values.toList()) {
                if (order.command == PartnerCommand.FETCH) Defense.holdBack(order.actor) // It has its hands full.
                if (!CarryVisual.tick(order)) partnerOrders.remove(order.owner.uuid, order)
            }
            for (s in active.values.toList()) {
                if (!s.state.stopped) s.beforeEntityTick()
            }
            PartnerSneak.tick(server) { actor -> partnerOrders.values.any { it.actor === actor } || active.values.any { it.partner === actor && !it.state.stopped } }
        }

        ServerTickEvents.END_SERVER_TICK.register { server ->
            val now = server.overworld().gameTime
            TrainerCombo.tick(now)
            EmberTrace.tick(server)
            ChestCuriosity.tick(server) { id -> id in active || id in trips || id in partnerOrders || id in helpers || id in farmTeams }
            PartnerArrowLook.tick(server)
            for ((id, ride) in rides.toMap()) {
                if (!ride.tick() && rides.remove(id, ride)) ride.stop()
                readyAt[id] = now + 30
            }
            readyAt.entries.removeIf { it.value <= now }
            pendingConfirm.entries.removeIf { it.value.expiresAt < now }
            for (s in active.values.toList()) {
                if (!s.state.stopped) {
                    s.advance(now) { readyAt[s.owner.uuid] = now + ServerSettings.cooldownTicks(s.spec.cooldownTicks, s.work != null) }
                }
                if (s.state.stopped) {
                    if (s.canceled) TrainerCombo.cancel(s.owner)
                    active.remove(s.owner.uuid, s)
                    // Helpers collect one eligible stack at a time instead of using the mining sweep.
                    if ((s.owner.uuid in helpers || s.owner.uuid in farmTeams) && s.work != null) {
                        trips.remove(s.owner.uuid)?.stop()
                        helpers[s.owner.uuid]?.rest(now)
                        farmTeams[s.owner.uuid]?.members?.firstOrNull { it.actor.pokemon.uuid == s.pokemonId }?.let { m ->
                            m.trip = null
                            farmTeams[s.owner.uuid]?.releasePartner(m.id)
                            m.helper.rest(now)
                        }
                    } else trips[s.owner.uuid]?.takeIf { it.leg == Trip.Leg.WORK }?.worked(s.state.attempted) ?: bringResult(s)
                    resume.remove(s.owner.uuid)?.let { old ->
                        PartnerOrder.plan(s.owner, old.actor, old.command, at = old.point)?.let { partnerOrders[s.owner.uuid] = it }
                    }
                }
            }
            for (p in server.playerList.players) if (p.uuid !in active && p.uuid !in readyAt && p.uuid !in trips) {
                Defense.threat(p, now)?.let { defend(p, it, now) }
            }
        }

        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            stop(handler.player)
            Defense.forget(handler.player)
            readyAt.remove(handler.player.uuid)
            gates.remove(handler.player.uuid)
            selectedPartner.remove(handler.player.uuid)
            pendingConfirm.remove(handler.player.uuid)
        }
        CobblemonEvents.POKEMON_RECALL_PRE.subscribe { e ->
            e.pokemon.entity?.let(dev.companions.life.PartnerRecallGoodbye::beforeRecall)
            helpers.values.firstOrNull { it.actor.pokemon.uuid == e.pokemon.uuid }?.let { stop(it.owner) }
            farmTeams.values.firstOrNull { t -> t.members.any { it.id == e.pokemon.uuid } }?.let { stop(it.owner) }
            rides.values.firstOrNull { it.actor.pokemon.uuid == e.pokemon.uuid }?.let { stop(it.owner) }
            active.values.firstOrNull { it.pokemonId == e.pokemon.uuid }?.let { stop(it.owner) }
            trips.values.firstOrNull { it.actor.pokemon.uuid == e.pokemon.uuid }?.let { stop(it.owner) }
            partnerOrders.values.firstOrNull { it.actor.pokemon.uuid == e.pokemon.uuid }?.let { stop(it.owner) }
            selectedPartner.entries.removeIf { it.value == e.pokemon.uuid }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            partnerOrders.values.forEach { it.stop() }
            partnerOrders.clear()
            trips.values.forEach { it.stop() }
            trips.clear()
            helpers.values.forEach { it.stop() }
            helpers.clear()
            farmTeams.values.forEach { it.stop() }
            farmTeams.clear()
            PartnerArrowLook.clear()
            FieldSwitch.clear()
            Defense.clear()
            rides.clear()
            active.clear(); resume.clear(); readyAt.clear(); gates.clear(); selectedPartner.clear(); pendingConfirm.clear()
        }
        LOG.info("Companions M2 ready. Safe defaults active (monsters only, fire/break/PP/PvP/gather=OFF). Guards={}", conflicts)
    }

    private fun outOfParty(p: ServerPlayer): List<PokemonEntity> =
        Cobblemon.storage.getParty(p).mapNotNull { it.entity }.filter { it.isAlive && !it.isRemoved && it.level() === p.level() }

    /** With [only], a partner that was called by its name, no other takes the order. */
    private fun resolvePartner(p: ServerPlayer, spec: MoveSpec?, only: PokemonEntity? = null): Pair<PokemonEntity?, Int> {
        val candidates = if (only != null) listOf(only) else outOfParty(p)
        if (candidates.isEmpty()) return null to -1
        val mount = if (only == null) SaddleWork.mountedPartner(p) else null
        val chosenUuid = selectedPartner[p.uuid]
        val ordered = buildList {
            mount?.takeIf { it in candidates }?.let(::add)
            candidates.firstOrNull { it.pokemon.uuid == chosenUuid && it !== mount }?.let(::add)
            candidates.filter { it !== mount && it.pokemon.uuid != chosenUuid }.sortedBy { it.distanceToSqr(p) }.forEach(::add)
        }
        if (spec == null) return ordered.first() to -1
        for (entity in ordered) {
            val slot = (0..3).firstOrNull { entity.pokemon.moveSet[it]?.name in spec.cobblemonMoveNames }
            if (slot != null) {
                selectedPartner[p.uuid] = entity.pokemon.uuid
                return entity to slot
            }
        }
        return ordered.first() to -1
    }

    /** The order key uses Flamethrower when the active partner has it, or else its first move with a field effect. */
    private fun primaryMove(p: ServerPlayer): String {
        val moves = resolvePartner(p, null).first?.pokemon?.moveSet ?: return MOVE
        val known = (0..3).mapNotNull { moves[it]?.name }
        return if (MOVE in known) MOVE else known.firstOrNull {
            it == MoveCatalog.SOLAR_BEAM.id || it == MoveCatalog.SURF.id || it == MoveCatalog.WATERFALL.id ||
                it == MoveCatalog.HYPER_BEAM.id || MoveCatalog.get(it)?.officialEffect == true
        } ?: MOVE
    }

    private fun cyclePartner(p: ServerPlayer): Int {
        val candidates = outOfParty(p)
        if (candidates.isEmpty()) {
            p.tellKey("msg.companions.send_out_first")
            return 0
        }
        if (p.uuid in helpers) stop(p)
        val current = selectedPartner[p.uuid]
        val idx = candidates.indexOfFirst { it.pokemon.uuid == current }
        val next = candidates[(idx + 1) % candidates.size]
        partnerOrders.remove(p.uuid)?.stop()
        selectedPartner[p.uuid] = next.pokemon.uuid
        p.tellKey("msg.companions.active_partner", next.pokemon.getDisplayName())
        return 1
    }

    private fun help(p: ServerPlayer, name: String?): Int {
        if (!ServerPlayNetworking.canSend(p, CastFrame.TYPE)) return 0
        val actor = (if (name == null) resolvePartner(p, null).first else called(p, name))
            ?: return 0.also { p.tellKey("msg.companions.send_out_first") }
        OrderWake.refusal(p, actor)?.let { p.tellKey(it); return 0 }
        if (!PartnerOrder.availableForOrder(p, actor) || actor.distanceTo(p) > RangePolicy.PARTNER_CONTROL_RANGE)
            return 0.also { p.tellKey("msg.companions.partner.come_closer") }
        if (!FieldSwitch.isOn(p) && FieldSwitch.choose(p, true) != 1) return 0
        OrderWake.begin(p, actor, partnerOrders[p.uuid])
        stop(p)
        selectedPartner[p.uuid] = actor.pokemon.uuid
        helpers[p.uuid] = Helping(p, actor)
        p.say("helping", actor.displayName ?: actor.name)
        return 1
    }

    private fun farm(p: ServerPlayer, name: String?): Int {
        if (!ServerPlayNetworking.canSend(p, CastFrame.TYPE)) return 0
        val actor = (if (name == null) resolvePartner(p, null).first else called(p, name))
            ?: return 0.also { p.tellKey("msg.companions.send_out_first") }
        OrderWake.refusal(p, actor)?.let { p.tellKey(it); return 0 }
        if (!PartnerOrder.availableForOrder(p, actor) || actor.distanceTo(p) > RangePolicy.PARTNER_CONTROL_RANGE)
            return 0.also { p.tellKey("msg.companions.partner.come_closer") }
        if (!Farmhand.isFarmType(actor)) {
            p.say("farm_no_type", actor.displayName ?: actor.name)
            return 0
        }
        val field = Farmhand.findField(p) ?: run {
            p.say("farm_aim")
            return 0
        }
        val world = p.serverLevel()
        if (!Farmhand.canTouch(world, p, field)) {
            p.say("protected")
            return 0
        }
        if (!FieldSwitch.isOn(p) && FieldSwitch.choose(p, true) != 1) return 0
        OrderWake.begin(p, actor, partnerOrders[p.uuid])
        stop(p)
        selectedPartner[p.uuid] = actor.pokemon.uuid
        val center = net.minecraft.world.phys.Vec3.atBottomCenterOf(field)
        val chest = Farmhand.findChest(world, p, field)
        val readyTeam = if (name == null) {
            outOfParty(p).filter {
                PartnerOrder.ready(p, it) && it.distanceTo(p) <= RangePolicy.PARTNER_CONTROL_RANGE
            }
        } else emptyList()
        if (readyTeam.size >= 2) {
            val team = FarmTeam.create(p, readyTeam, center, chest)
            farmTeams[p.uuid] = team
            team.sync()
            if (tracing) LOG.info("FieldLab farmTeam start chest={} members={}", chest, team.members.map { "${it.actor.pokemon.species.name}:${it.role.id}" })
            p.say("farm_team", team.members.size)
            return 1
        }
        if (dev.companions.work.FarmTillPolicy.isTillType(actor.pokemon.types.map { it.showdownId })) {
            val team = FarmTeam.create(p, listOf(actor), center, chest)
            farmTeams[p.uuid] = team
            team.sync()
            p.say("farm_team", team.members.size)
            return 1
        }
        if (dev.companions.work.FarmScythePolicy.isBladeActor(actor)) {
            val team = FarmTeam.create(p, listOf(actor), center, chest)
            farmTeams[p.uuid] = team
            team.sync()
            p.say("farm_team", team.members.size)
            return 1
        }
        helpers[p.uuid] = Helping(p, actor, center, Farmhand(p, actor, center, chest))
        p.say(if (chest != null) "farming_store" else "farming", actor.displayName ?: actor.name)
        return 1
    }

    private fun advanceTeam(team: FarmTeam, now: Long) {
        val p = team.owner
        val id = p.uuid
        if (!team.valid()) return stop(p)
        for (m in team.members) {
            if (OrderWake.waiting(m.actor)) continue
            if (!PartnerOrder.ready(p, m.actor) || m.actor.distanceTo(p) > RangePolicy.PARTNER_CONTROL_RANGE) {
                m.trip?.stop()
                m.trip = null
                m.helper.farm?.cancelSowing()
                team.releasePartner(m.id)
                continue
            }
            PartnerMind.yieldToOrder(m.actor)
            val currentTrip = m.trip
            if (currentTrip != null) {
                if (!currentTrip.tick(::workFar)) {
                    m.trip = null
                    team.releasePartner(m.id)
                    m.helper.rest(now)
                }
                continue
            }
            if (active[id]?.pokemonId == m.id) continue
            val tiller = m.tiller
            if (tiller != null && tiller.tick(now)) continue
            val scythe = m.scythe
            if (scythe != null && scythe.tick(now)) continue
            val farm = m.helper.farm
            if (farm != null && farm.tick(now)) {
                m.helper.rest(now)
                continue
            }
            if (m.water != null && m.water.tick(now)) {
                m.helper.rest(now)
                continue
            }
            if (m.helper.due(now)) {
                if (farm != null && farm.tryStore(now)) continue
                if (id !in readyAt && id !in active) m.helper.trip(now)?.let {
                    m.trip = it
                    continue
                }
            }
            Trip.hold(m.actor)
        }
    }

    private fun advanceHelper(helper: Helping, now: Long) {
        val p = helper.owner
        val id = p.uuid
        if (!helper.valid()) return stop(p)
        if (id in active || id in trips) return
        val order = partnerOrders[id]
        if (order?.command == PartnerCommand.FETCH) {
            helper.rest(now)
            return
        }
        val farm = helper.farm
        if (farm != null && farm.tick(now)) {
            partnerOrders.remove(id)?.stop()
            helper.rest(now)
            return
        }
        if (helper.due(now)) {
            if (farm != null && farm.tryStore(now)) {
                partnerOrders.remove(id)?.stop()
                return
            }
            val pickup = PartnerOrder.nearby(p, helper.actor, helper.center)
            if (pickup != null) {
                order?.stop()
                partnerOrders[id] = pickup
                return
            }
            if (id !in readyAt) helper.trip(now)?.let {
                partnerOrders.remove(id)?.stop()
                trips[id] = it
                return
            }
        }
        if (order == null) PartnerOrder.plan(p, helper.actor, PartnerCommand.STAY, helper.center)?.let { partnerOrders[id] = it }
    }

    private fun stop(p: ServerPlayer) {
        TrainerCombo.cancel(p)
        rides.remove(p.uuid)?.stop()
        DiveEscort.stop(p, quiet = true)
        helpers.remove(p.uuid)?.stop()
        farmTeams.remove(p.uuid)?.stop()
        trips.remove(p.uuid)?.stop()
        resume.remove(p.uuid)
        partnerOrders.remove(p.uuid)?.stop()
        FamilyPhoto.stop(p)
        active.remove(p.uuid)?.stop(p.serverLevel().server.overworld().gameTime, "cancelado")
    }

    private fun cancelOrder(p: ServerPlayer) {
        Defense.forget(p)
        val discarded = pendingConfirm.remove(p.uuid) != null
        val digging = dev.companions.work.DigTreasure.hasActive(p)
        if (p.uuid !in rides && p.uuid !in helpers && p.uuid !in farmTeams && p.uuid !in active && p.uuid !in partnerOrders && p.uuid !in trips && !PartnerMind.hasSharedFind(p) &&
            !DiveEscort.isEscorting(p) && !digging && !FamilyPhoto.hasSession(p)) {
            return p.tellKey(if (discarded) "msg.companions.order_discarded" else "msg.companions.no_active_order")
        }
        stop(p)
        dev.companions.work.DigTreasure.cancel(p, notify = false)
        PartnerMind.cancel(p)
        p.tellKey("msg.companions.order_canceled")
    }

    private fun dive(p: ServerPlayer, name: String?): Int {
        val candidates = if (name != null) listOfNotNull(called(p, name)) else {
            val out = outOfParty(p)
            val chosen = resolvePartner(p, null).first
            buildList {
                chosen?.let(::add)
                out.filter { it !== chosen && DivePolicy.isWaterType(it.pokemon.types.map { t -> t.showdownId }) }.forEach(::add)
            }
        }
        if (candidates.isEmpty()) {
            p.tellKey("msg.companions.send_out_first")
            return 0
        }
        val waterPick = candidates.firstOrNull { DivePolicy.isWaterType(it.pokemon.types.map { t -> t.showdownId }) } ?: candidates.first()
        if (DiveEscort.check(p, waterPick) != null) return if (DiveEscort.start(p, waterPick)) 1 else 0
        stop(p)
        selectedPartner[p.uuid] = waterPick.pokemon.uuid
        return if (DiveEscort.start(p, waterPick)) 1 else 0
    }

    private fun confirmPending(p: ServerPlayer, now: Long): Int {
        val pending = pendingConfirm.remove(p.uuid)
        if (pending == null || now > pending.expiresAt || pending.order.moveId == null) {
            p.tellKey("msg.companions.no_pending_order")
            return 0
        }
        return if (pending.order.isGatherRequest) work(p, Gather.WOOD, pending.order.name)
        else start(p, pending.order.moveId, bench = false, pending.order.name)
    }

    private fun handlePhrase(p: ServerPlayer, phrase: String, fromVoice: Boolean, confidence: Float): Int {
        val names = outOfParty(p).flatMap { listOfNotNull(it.pokemon.nickname?.string, it.pokemon.species.name) }
        val parsed = Orders.parseOrder(phrase, names, fromVoice, confidence)
        val now = p.serverLevel().server.overworld().gameTime
        return when (parsed.intent) {
            Intent.STOP -> { cancelOrder(p); 1 }
            Intent.DENY -> {
                pendingConfirm.remove(p.uuid)
                p.tellKey("msg.companions.order_discarded")
                1
            }
            Intent.CONFIRM -> confirmPending(p, now)
            Intent.EXECUTE -> {
                pendingConfirm.remove(p.uuid)
                val command = parsed.partnerCommand
                when (parsed.fieldCommand) {
                    FieldCommand.HELP -> help(p, parsed.name)
                    FieldCommand.FARM -> farm(p, parsed.name)
                    FieldCommand.WORK -> work(p)
                    FieldCommand.ON -> FieldSwitch.choose(p, true)
                    FieldCommand.OFF -> FieldSwitch.choose(p, false)
                    FieldCommand.ATTACK -> attack(p)
                    FieldCommand.GATHER -> work(p, parsed.gather, parsed.name, anyRock = parsed.gather == null)
                    FieldCommand.GUARD_ON -> Defense.choose(p, true)
                    FieldCommand.GUARD_OFF -> Defense.choose(p, false)
                    FieldCommand.DIVE -> dive(p, parsed.name)
                    FieldCommand.DIG -> dev.companions.work.DigTreasure.start(p, parsed.name)
                    FieldCommand.PHOTO -> { stop(p); FamilyPhoto.start(p) }
                    null -> if (command == null && parsed.isGatherRequest) work(p, Gather.WOOD, parsed.name)
                    else if (command == null) start(p, parsed.moveId ?: MOVE, bench = false, parsed.name)
                    else directPartner(p, command, parsed.name)
                }
            }
            Intent.ASK -> {
                val prompt = when {
                    parsed.reasonKey == null -> Component.translatable(
                        if (parsed.needsConfirmation) "msg.companions.confirm_default" else "msg.companions.ask_target_default",
                    )
                    parsed.reasonMoveId != null -> Component.translatable(
                        parsed.reasonKey, Component.translatable("cobblemon.move.${parsed.reasonMoveId}"),
                    )
                    else -> Component.translatable(parsed.reasonKey)
                }
                if (parsed.needsConfirmation && parsed.moveId != null) {
                    pendingConfirm[p.uuid] = PendingConfirmation(parsed, now + 200L)
                    p.tellKey("msg.companions.confirm_prompt", prompt)
                } else {
                    p.displayClientMessage(prompt, true)
                }
                0
            }
            Intent.IGNORE -> {
                p.tellKey(if (fromVoice) "msg.companions.voice_not_understood" else "msg.companions.order_ignored")
                0
            }
        }
    }

    /** The partner that was called by its name, if it is out. */
    private fun called(p: ServerPlayer, name: String?) = name?.let { who ->
        outOfParty(p).firstOrNull { Orders.isName(who, it.pokemon.nickname?.string) || Orders.isName(who, it.pokemon.species.name) }
    }

    private fun directPartner(p: ServerPlayer, command: PartnerCommand, name: String?): Int {
        val actor = called(p, name) ?: resolvePartner(p, null).first
        if (actor == null) {
            p.tellKey("msg.companions.send_out_first")
            return 0
        }
        val order = PartnerOrder.plan(p, actor, command) {
            OrderWake.begin(p, actor, partnerOrders[p.uuid])
        } ?: return 0
        stop(p)
        selectedPartner[p.uuid] = actor.pokemon.uuid
        partnerOrders[p.uuid] = order
        CompanionMilestones.firstOrder(p)
        FindPartnerFrame.send(p, actor)
        p.displayClientMessage(order.status(), true)
        return 1
    }

    /** Pressing G while riding orders the mount directly: ram or breathe fire at a monster, or cut/mine/work ahead. */
    private fun saddlePrimary(p: ServerPlayer): Int {
        val mount = SaddleWork.mountedPartner(p) ?: return if (FieldSwitch.isOn(p)) work(p) else start(p, primaryMove(p), bench = false)
        if (p.isSpectator || !p.isAlive) return 0
        if (!ServerPlayNetworking.canSend(p, CastFrame.TYPE)) {
            p.tellReason("msg.companions.install_same_version")
            return 0
        }
        val now = p.serverLevel().server.overworld().gameTime
        if (p.uuid in active || p.uuid in trips) {
            p.tellReason("msg.companions.wait_or_cancel")
            return 0
        }
        if (now < (readyAt[p.uuid] ?: 0)) {
            p.tellReason("msg.companions.partner_resting")
            return 0
        }
        val known = (0..3).mapNotNull { slot -> mount.pokemon.moveSet[slot]?.name?.let { it to slot } }
        val knownNames = known.map { it.first }
        val mob = if (Defense.fights(p)) Defense.aimed(p) else null
        if (mob != null) {
            val dist = mount.eyePosition.distanceTo(mob.boundingBox.center)
            val chosen = sequenceOf(
                SaddleWork.chooseSaddleMove(knownNames, hasHostileMob = true),
                SaddleWork.chooseSaddleMove(knownNames, hasHostileMob = false),
            ).filterNotNull().mapNotNull { id ->
                val spec = MoveCatalog.get(id) ?: return@mapNotNull null
                val slot = known.firstOrNull { it.first.equals(id, ignoreCase = true) }?.second ?: return@mapNotNull null
                spec to slot
            }.let { seq ->
                seq.firstOrNull { (spec, _) -> dist <= spec.maxRange } ?: seq.firstOrNull()
            } ?: Defense.move(mount, mob)
            if (chosen != null) {
                val (spec, slot) = chosen
                val s = Session(owner = p, partner = mount, slot = slot, blockHit = null, victim = mob, started = now, spec = spec, policy = Defense.policy(p))
                s.invalid()?.let { p.tellReason(it); return 0 }
                helpers.remove(p.uuid)?.stop()
                partnerOrders.remove(p.uuid)?.stop()
                active[p.uuid] = s
                s.begin()
                p.tellKey("msg.companions.move_cast", Component.translatable("cobblemon.move.${spec.id}"))
                return 1
            }
        }
        if (FieldSwitch.isOn(p)) return work(p)
        val move = SaddleWork.chooseSaddleMove(knownNames, hasHostileMob = false)
            ?: run {
                p.tellReason("msg.companions.saddle.no_action", mount.displayName ?: mount.name)
                return 0
            }
        return start(p, move, bench = false)
    }

    /** Field work on the aimed block or drops, with the chosen partner first and then any other that can do it. */
    private fun work(p: ServerPlayer, want: Gather? = null, name: String? = null, anyRock: Boolean = false): Int {
        fun no(key: String, vararg args: Any): Int { if (tracing) LOG.info("FieldLab work refused: {} want={} rock={}", key, want, anyRock); p.say(key, *args); return 0 }
        if (p.isSpectator || !p.isAlive) return 0
        if (p.uuid in helpers) stop(p)
        if (!ServerPlayNetworking.canSend(p, CastFrame.TYPE)) return no("needs_mod")
        if (!FieldSwitch.isOn(p)) return FieldSwitch.choose(p, true).let { if (it == 1) work(p, want, name, anyRock) else 0 }
        val now = p.serverLevel().server.overworld().gameTime
        if (p.uuid in active || p.uuid in trips) return no("busy")
        if (now < (readyAt[p.uuid] ?: 0)) return no("resting", ((readyAt[p.uuid]!! - now) / 20 + 1).toInt())
        // A partner that was called by its name goes, and no other.
        val called = called(p, name)
        val mount = if (called == null) SaddleWork.mountedPartner(p) else null
        val chosen = called ?: mount ?: resolvePartner(p, null).first ?: return no("no_partner")
        val team = when {
            called != null -> listOf(called)
            mount != null -> listOf(mount)
            else -> listOf(chosen) + outOfParty(p).filter { it !== chosen }.sortedBy { it.distanceToSqr(p) }
        }
        // "Minere" alone: what the trainer looks at, or else the closest ore, or else stone.
        val plan = if (!anyRock) FieldPlan.make(p, team, want)
        else FieldPlan.make(p, team, Gather.ORE).takeIf { it is FieldPlan.Ready } ?: FieldPlan.make(p, team, Gather.STONE)
        val job = when (plan) {
            is FieldPlan.Refused -> {
                if (plan.at != null) FieldSwitch.refuse(chosen, plan.at)
                return no(plan.key, chosen.displayName ?: chosen.name)
            }
            is FieldPlan.Ready -> plan
        }
        OrderWake.refusal(p, job.partner)?.let { p.tellKey(it); return 0 }
        val target = job.work.hit.location
        // Nothing to stand on close to the tree or the rock, so it has to fly there.
        val inAir = want != null && job.partner.canFly() && Trip.placeNear(p.serverLevel(), job.partner, job.work.hit, job.spec)?.inAir == true
        if (inAir || job.partner.position().distanceTo(target) > (if (want == null) TRIP_FROM else SEARCH_FROM) || p.position().distanceTo(target) > RangePolicy.TRAINER_AIM_RANGE + 2) {
            if (job.partner === mount) {
                p.tellReason("msg.companions.saddle.too_far")
                return 0
            }
            val trip = Trip.plan(p, want ?: Gather.STONE, job) ?: return no("too_far", job.partner.displayName ?: job.partner.name)
            if (!PartnerOrder.availableForOrder(p, job.partner)) return no("busy")
            OrderWake.begin(p, job.partner, partnerOrders[p.uuid])
            FindPartnerFrame.send(p, job.partner)
            stop(p)
            trips[p.uuid] = trip
            CompanionMilestones.firstOrder(p)
            p.say("trip_go", job.partner.displayName ?: job.partner.name, p.position().distanceTo(target).toInt())
            return 1
        }
        val s = Session(owner = p, partner = job.partner, slot = -1, blockHit = job.work.hit, victim = null, started = now, spec = job.spec)
        s.work = job.work
        s.invalid(allowWake = true)?.let { p.tellReason(it); return 0 }
        OrderWake.begin(p, job.partner, partnerOrders[p.uuid])
        partnerOrders.remove(p.uuid)?.stop()
        active[p.uuid] = s
        s.begin()
        return 1
    }

    /** The target could not be reached. The next one may be. */
    private fun tryAnother(trip: Trip) {
        Defense.holdBack(trip.actor)
        val skipped = trip.skipped + trip.job.work.hit.blockPos
        val willing = FieldSwitch.allowed(trip.owner) && FieldSwitch.isOn(trip.owner) && PartnerOrder.ready(trip.owner, trip.actor)
        val job = if (!willing || skipped.size > 3) null else FieldPlan.make(trip.owner, listOf(trip.actor), trip.what, skipped) as? FieldPlan.Ready
        val next = job?.let { Trip.plan(trip.owner, trip.what, it, skipped) }
        if (next != null) trips[trip.owner.uuid] = next
        else trip.owner.say("trip_lost", trip.actor.displayName ?: trip.actor.name)
    }

    /** The partner of a trip stands at the target and does the work there. */
    private fun workFar(trip: Trip): Boolean {
        val p = trip.owner
        val s = Session(
            owner = p, partner = trip.actor, slot = -1, blockHit = trip.job.work.hit, victim = null,
            started = p.serverLevel().server.overworld().gameTime, spec = trip.job.spec,
        )
        s.work = trip.job.work
        s.far = true
        s.invalid()?.let {
            if (java.lang.Boolean.getBoolean("companions.trace")) LOG.info("FieldLab far work refused: {} at {}", it, trip.actor.position())
            p.tellReason(it)
            return false
        }
        active[p.uuid] = s
        s.begin()
        return true
    }

    /** "Ataca": the partner picks its strongest move for the monster near the crosshair. */
    private fun attack(p: ServerPlayer): Int {
        fun no(key: String, vararg args: Any): Int { p.say(key, *args); return 0 }
        if (p.isSpectator || !p.isAlive) return 0
        if (!ServerPlayNetworking.canSend(p, CastFrame.TYPE)) return no("needs_mod")
        if (!Defense.fights(p)) return no("fight_not_allowed")
        val now = p.serverLevel().server.overworld().gameTime
        if (p.uuid in active || p.uuid in trips) return no("busy")
        if (now < (readyAt[p.uuid] ?: 0)) return no("resting", ((readyAt[p.uuid]!! - now) / 20 + 1).toInt())
        val chosen = resolvePartner(p, null).first ?: return no("no_partner")
        val mob = Defense.aimed(p) ?: return no("no_monster")
        val problem = strike(p, mob, now, defending = false) ?: return 1
        if (problem.isEmpty()) return no("no_attack", chosen.displayName ?: chosen.name)
        p.tellReason(problem)
        return 0
    }

    private fun defend(p: ServerPlayer, mob: Mob, now: Long) {
        if (p.isSpectator || !p.isAlive || !ServerPlayNetworking.canSend(p, CastFrame.TYPE)) return
        val order = partnerOrders[p.uuid]
        if (order?.command == PartnerCommand.FETCH) return // Never drop what it carries.
        if (strike(p, mob, now, defending = true) == null) {
            CompanionMilestones.firstDefense(p)
            if (order?.command == PartnerCommand.STAY || order?.command == PartnerCommand.FOLLOW) resume[p.uuid] = order
        }
    }

    /** Returns null when the move started, and otherwise what is in the way. Empty means that nobody knows a move for it. */
    private fun strike(p: ServerPlayer, mob: Mob, now: Long, defending: Boolean): String? {
        val chosen = resolvePartner(p, null).first ?: return ""
        var problem = ""
        for (partner in listOf(chosen) + outOfParty(p).filter { it !== chosen }.sortedBy { it.distanceToSqr(mob) }) {
            val (spec, slot) = Defense.move(partner, mob) ?: continue
            val s = Session(
                owner = p, partner = partner, slot = slot, blockHit = null, victim = mob, started = now, spec = spec, policy = Defense.policy(p),
            )
            s.defending = defending
            s.invalid(allowWake = !defending)?.let { problem = it } ?: run {
                if (!defending) OrderWake.begin(p, partner, partnerOrders[p.uuid])
                if (!defending) helpers.remove(p.uuid)?.stop()
                partnerOrders.remove(p.uuid)?.stop()
                active[p.uuid] = s
                s.begin()
                p.tellKey("msg.companions.move_cast", Component.translatable("cobblemon.move.${spec.id}"))
                return null
            }
        }
        return problem
    }

    /** What the work left on the ground comes back with the partner. */
    private fun bringResult(s: Session) {
        if (s.mounted) return
        val job = s.work ?: return
        val actor = s.partner ?: return
        if (!job.madeItems || !s.state.attempted || s.canceled || s.owner.uuid in partnerOrders) return
        Defense.holdBack(actor)
        val order = PartnerOrder.plan(s.owner, actor, PartnerCommand.FETCH, at = job.hit.location)
        if (order != null) partnerOrders[s.owner.uuid] = order
        else if (java.lang.Boolean.getBoolean("companions.trace")) LOG.info("FieldLab fetch {} never started, ready={}", actor.pokemon.species.name, PartnerOrder.ready(s.owner, actor))
    }

    private fun status(p: ServerPlayer): Int {
        partnerOrders[p.uuid]?.let {
            p.tellKey("msg.companions.partner_status", it.actor.pokemon.getDisplayName(), it.status())
            return 1
        }
        val (partner, slot) = resolvePartner(p, MoveCatalog.FLAMETHROWER)
        val mon = partner?.pokemon ?: run {
            p.tellKey("msg.companions.send_out_first")
            return 0
        }
        val move = if (slot == -1) Component.translatable("msg.companions.status_no_move")
        else Component.translatable("msg.companions.status_move_slot", slot + 1)
        val now = p.serverLevel().server.overworld().gameTime
        val wait = (readyAt[p.uuid] ?: now) - now
        val state = when {
            p.uuid in active -> Component.translatable("msg.companions.status_in_progress", active[p.uuid]?.state?.phase?.name ?: "")
            p.isSpectator -> Component.translatable("msg.companions.status_spectator")
            wait > 0 -> Component.translatable("msg.companions.status_cooldown", String.format(java.util.Locale.ROOT, "%.1f", wait / 20.0))
            else -> Component.translatable("msg.companions.status_ready")
        }
        p.sendSystemMessage(Component.translatable("msg.companions.status_line", mon.getDisplayName(), move, state))
        return 1
    }

    private fun start(p: ServerPlayer, moveId: String, bench: Boolean, name: String? = null): Int {
        fun reject(key: String, vararg args: Any): Int { p.tellReason(key, *args); return 0 }
        if (p.isSpectator || !p.isAlive) return reject("msg.companions.gamemode_only")
        if (!ServerPlayNetworking.canSend(p, CastFrame.TYPE)) return reject("msg.companions.install_same_version")
        val now = p.serverLevel().server.overworld().gameTime
        if (p.uuid in rides || p.uuid in active || p.uuid in trips) return reject("msg.companions.wait_or_cancel")
        if (now < (readyAt[p.uuid] ?: 0)) return reject("msg.companions.partner_resting")

        if (!bench && moveId == "surf") {
            val mount = SurfRide.mount(p)
            if (mount != null && (name == null || called(p, name) === mount)) {
                val ride = SurfRide(p, mount)
                if (!ride.ready()) return reject("msg.companions.session.partner_busy")
                if (p.uuid in helpers || p.uuid in farmTeams) return reject("msg.companions.wait_or_cancel")
                partnerOrders.remove(p.uuid)?.stop()
                rides[p.uuid] = ride
                return 1
            }
        }
        val spec = MoveCatalog.get(moveId) ?: MoveCatalog.FLAMETHROWER
        val (partner, slot) = if (bench) null to -1 else resolvePartner(p, spec, called(p, name))
        if (!bench) {
            if (partner == null) return reject("msg.companions.send_out_first")
            OrderWake.refusal(p, partner)?.let { return reject(it) }
            if (slot == -1) return reject("msg.companions.partner_missing_move", partner.pokemon.getDisplayName(), Component.translatable("cobblemon.move.${spec.id}"))
        }

        val resolved = Targeting.resolve(
            owner = p,
            source = partner ?: p,
            spec = spec,
            policy = Defense.policy(p),
        )
        val ok = when (resolved) {
            is TargetResolution.Rejected -> return reject(resolved.reasonKey, *resolved.args.toTypedArray())
            is TargetResolution.Resolved -> resolved
        }

        val s = Session(
            owner = p,
            partner = partner,
            slot = slot,
            blockHit = ok.blockHit,
            victim = ok.entity,
            started = now,
            spec = spec,
            policy = Defense.policy(p),
        )
        s.invalid(allowWake = true)?.let { return reject(it) }
        if (partner != null) OrderWake.begin(p, partner, partnerOrders[p.uuid])
        helpers.remove(p.uuid)?.stop()
        partnerOrders.remove(p.uuid)?.stop()
        active[p.uuid] = s
        s.begin()
        p.tellKey("msg.companions.move_cast", Component.translatable("cobblemon.move.${spec.id}"))
        return 1
    }
}
