package dev.companions.work

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.ServerSettings
import java.util.UUID
import kotlin.math.sin
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.Util
import net.minecraft.core.UUIDUtil
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.GameRules
import net.minecraft.world.phys.Vec3

internal fun ServerPlayer.say(key: String, vararg args: Any) =
    displayClientMessage(Component.translatable("work.companions.$key", *args), true)

/** Tells the client whether field work is on, so the screen can always show it. */
data class FieldWorkState(val on: Boolean) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<FieldWorkState>(ResourceLocation.fromNamespaceAndPath("companions", "field_work_v1"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, FieldWorkState> =
            StreamCodec.composite(ByteBufCodecs.BOOL, FieldWorkState::on, ::FieldWorkState)
    }
}

/** A field switch can stay on after a specific partner stops helping. */
data class HelperState(val partner: UUID) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<HelperState>(ResourceLocation.fromNamespaceAndPath("companions", "helper"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, HelperState> =
            StreamCodec.composite(UUIDUtil.STREAM_CODEC, HelperState::partner, ::HelperState)
    }
}

/**
 * The two switches of field work. The server's is a game rule, saved with the world. The player's lives only while
 * they are connected and have a partner out, so nobody changes the world by surprise.
 */
object FieldSwitch {
    val RULE: GameRules.Key<GameRules.BooleanValue> =
        GameRuleRegistry.register("companionsFieldWork", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(false))

    private val on = mutableSetOf<UUID>()

    /** The partner looks at the target and shakes its head. */
    private class No(val actor: PokemonEntity, val at: Vec3, var ticks: Int = 0)
    private val refusals = mutableListOf<No>()

    // Only live assignments check in each tick. A cancel, recall or replacement needs no separate client guess.
    private val live = mutableMapOf<UUID, UUID>()
    private val shown = mutableMapOf<UUID, UUID>()

    internal fun helping(owner: UUID, partner: UUID) { live[owner] = partner }

    fun register() {
        Helping.trackDrops()
        PayloadTypeRegistry.playS2C().register(HelperState.TYPE, HelperState.CODEC)
        FieldRecipes.register()
        PayloadTypeRegistry.playS2C().register(FieldWorkState.TYPE, FieldWorkState.CODEC)
        ServerTickEvents.END_SERVER_TICK.register { server ->
            for (id in on.toList()) {
                val p = server.playerList.getPlayer(id)
                if (p == null) on.remove(id)
                else if (!allowed(p) || Cobblemon.storage.getParty(p).none { it.entity?.isAlive == true }) {
                    set(p, false)
                    p.say("off")
                }
            }
            for (id in shown.keys + live.keys) {
                val p = server.playerList.getPlayer(id)
                val next = live[id]?.takeIf { id in on && p != null }
                if (shown[id] == next) continue
                if (next == null) shown.remove(id) else shown[id] = next
                if (p != null && ServerPlayNetworking.canSend(p, HelperState.TYPE))
                    ServerPlayNetworking.send(p, HelperState(next ?: Util.NIL_UUID))
            }
            live.clear()
            refusals.removeIf { !shake(it) }
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> on.remove(handler.player.uuid) }
    }

    fun clear() {
        on.clear()
        shown.clear()
        live.clear()
        refusals.clear()
    }

    fun allowed(p: ServerPlayer) = ServerSettings.now.workAllowed && p.serverLevel().gameRules.getBoolean(RULE)

    fun isOn(p: ServerPlayer) = p.uuid in on

    private fun set(p: ServerPlayer, value: Boolean) {
        if (value) on.add(p.uuid) else on.remove(p.uuid)
        if (ServerPlayNetworking.canSend(p, FieldWorkState.TYPE)) ServerPlayNetworking.send(p, FieldWorkState(value))
    }

    /** Flips the player's switch, or explains what is missing. */
    fun choose(p: ServerPlayer, value: Boolean): Int {
        if (value && !allowed(p)) {
            p.say(if (ServerSettings.now.workAllowed && mayAllow(p)) "allow_first" else "not_allowed")
            return 0
        }
        if (value && Cobblemon.storage.getParty(p).none { it.entity?.isAlive == true }) {
            p.say("no_partner")
            return 0
        }
        set(p, value)
        if (value) p.say("on", Component.keybind("key.companions.train")) else p.say("off")
        return 1
    }

    /** An operator, or the person playing their own world without cheats. */
    fun mayAllow(p: ServerPlayer) = p.hasPermissions(2) || p.server.isSingleplayerOwner(p.gameProfile)

    fun allow(p: ServerPlayer, value: Boolean): Int {
        if (!mayAllow(p)) {
            p.say("not_allowed")
            return 0
        }
        p.serverLevel().gameRules.getRule(RULE).set(value, p.server)
        p.say(if (value) "allowed" else "forbidden")
        return 1
    }

    fun refuse(actor: PokemonEntity, at: Vec3) {
        refusals.removeIf { it.actor === actor }
        refusals += No(actor, at)
    }

    private fun shake(no: No): Boolean {
        val actor = no.actor
        if (actor.isRemoved || !actor.isAlive || actor.isBusy || no.ticks++ > 36) return false
        actor.navigation.stop()
        val to = no.at.subtract(actor.eyePosition)
        val yaw = Math.toDegrees(kotlin.math.atan2(-to.x, to.z)).toFloat()
        actor.lookControl.setLookAt(no.at)
        // Turn to the target first, then say no with the head.
        if (no.ticks > 10) {
            actor.yBodyRot = yaw
            actor.yHeadRot = yaw + 32f * sin((no.ticks - 10) * 0.62f)
        }
        return true
    }
}
