package dev.companions

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.VoiceFeedback.Stage
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.util.Mth
import org.joml.Vector4f
import kotlin.math.*

/** Render only. Never send a turn, an animation or the microphone level to the server. */
object VoiceHud {
    private val debug = java.lang.Boolean.getBoolean("companions.debugVoice")
    private val client get() = Minecraft.getInstance()
    private var selected: String? = null
    private var partner: PokemonEntity? = null
    private var anchor: Vector4f? = null
    private var listening = false
    private var question = false
    private var heardUntil = 0L
    private var started = 0L
    private var stageTime = -1L
    private var line: Component? = null
    private var expiry = 0L
    private var restore: (() -> Unit)? = null
    private fun now() = System.nanoTime() / 1_000_000

    private fun find(): PokemonEntity? {
        val player = client.player ?: return null
        return player.level().getEntitiesOfClass(PokemonEntity::class.java, player.boundingBox.inflate(32.0)) {
            it.ownerUUID == player.uuid && it.isAlive && !it.isInvisible
        }.minWithOrNull(compareBy({ it.pokemon.getDisplayName().string != selected }, { it.distanceToSqr(player) }))
    }

    fun register() {
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            selected = null
            partner = null
            listening = false
            question = false
            heardUntil = 0L
            anchor = null
            line = null
            started = 0
            stageTime = -1
        }
        WorldRenderEvents.BEFORE_ENTITIES.register { ctx ->
            anchor = null
            val age = now() - started
            if (!listening && age > 1450) {
                partner = null
                return@register
            }
            val player = client.player ?: return@register
            val actor = partner ?: return@register
            if (!actor.isAlive || actor.level() !== player.level() || actor.ownerUUID != player.uuid ||
                actor.isInvisible || !player.hasLineOfSight(actor)) return@register
            val camera = ctx.camera().position
            val point = Vector4f((actor.x - camera.x).toFloat(), (actor.boundingBox.maxY + .32 - camera.y).toFloat(),
                (actor.z - camera.z).toFloat(), 1f).mul(ctx.positionMatrix()).mul(ctx.projectionMatrix())
            if (point.w > 0 && abs(point.x) < point.w && abs(point.y) < point.w) anchor = point.div(point.w)
            if (age > 520 || listening || heardUntil > now()) return@register

            // Use normal look angles for this render pass only. Preserve interpolation and server navigation.
            val yaw = actor.yHeadRot
            val oldYaw = actor.yHeadRotO
            val pitch = actor.xRot
            val oldPitch = actor.xRotO
            restore = {
                actor.yHeadRot = yaw
                actor.yHeadRotO = oldYaw
                actor.xRot = pitch
                actor.xRotO = oldPitch
            }
            val dx = player.x - actor.x
            val dz = player.z - actor.z
            val facing = Math.toDegrees(atan2(-dx, dz)).toFloat()
            val look = -Math.toDegrees(atan2(player.eyeY - actor.eyeY, hypot(dx, dz))).toFloat()
            val blend = min(age / 105f, (520 - age) / 170f).coerceIn(0f, 1f)
            actor.yHeadRot = Mth.rotLerp(blend, yaw, facing + if (question) 18f else 0f)
            actor.yHeadRotO = actor.yHeadRot
            actor.xRot = Mth.lerp(blend, pitch, look.coerceIn(-30f, 30f) + if (question) -13f else 0f)
            actor.xRotO = actor.xRot
        }
        WorldRenderEvents.AFTER_ENTITIES.register {
            restore?.invoke()
            restore = null
        }
    }

    private fun answer(unsure: Boolean) {
        line = null
        partner = find()
        question = unsure
        if (unsure) heardUntil = 0L
        started = now()
        if (!unsure) (partner?.delegate as? PosableState)?.addFirstAnimation(setOf("cry"))
    }

    private fun say(text: Component) {
        line = text
        expiry = now() + 2650
    }

    fun reply(message: Component): Boolean {
        val contents = message.contents as? TranslatableContents ?: return false
        val key = contents.key
        if (key.startsWith("work.companions.done.")) return true
        if (!key.startsWith("msg.companions.")) return false
        val id = key.removePrefix("msg.companions.")
        when (id) {
            "active_partner" -> {
                selected = (contents.args.firstOrNull() as? Component)?.string
                partner = find()
                say(message)
            }
            "partner.coming", "partner.staying", "partner.following", "partner.fetching_items" -> answer(false)
            "voice_not_understood", "order_ignored", "ask.repeat_voice" -> {
                answer(true)
                if (partner == null) say(message)
            }
            "order_canceled", "order_discarded", "move_cast" -> {
                // The move already has its own performance.
                started = 0
                line = null
            }
            "partner.arrived", "partner.carrying", "partner.returning_item", "partner.delivered_one",
            "partner.delivered_many", "partner.delivered_next" -> line = null
            "partner.inventory_full" -> say(Component.translatable("companions.answer.full"))
            "confirm_prompt", "ask_target_default" -> {
                answer(true)
                say(message)
            }
            else -> when {
                id.startsWith("ask.") || id.startsWith("target.") || id.startsWith("range.") ||
                    id.startsWith("entity.") || id.startsWith("gather.") ||
                    id.startsWith("session.") ||
                    id in setOf(
                        "partner.come_closer", "partner.no_items", "partner.no_path_owner",
                        "partner.path_blocked", "partner.item_unavailable", "partner.no_more_items",
                        "partner.deliver_partial",
                    ) -> {
                    answer(true)
                    say(message)
                }
                id.startsWith("partner.") -> say(message)
                else -> return false
            }
        }
        return true
    }

    fun draw(g: GuiGraphics, state: VoiceFeedback, now: Long) {
        if (client.player == null || client.options.hideGui || client.screen != null) return
        if (stageTime != state.since) {
            stageTime = state.since
            listening = state.stage in listOf(Stage.CONNECTING, Stage.LISTENING, Stage.DECODING)
            when (state.stage) {
                Stage.LISTENING, Stage.CONNECTING -> {
                    heardUntil = 0L
                    started = 0
                    line = null
                    partner = find()
                }
                Stage.UNCERTAIN, Stage.EMPTY -> answer(true)
                Stage.HEARD -> {
                    heardUntil = now + 1000
                    started = now
                    question = false
                    line = null
                    partner = find()
                }
                Stage.SILENT, Stage.OFFLINE, Stage.ERROR, Stage.TIMEOUT, Stage.UNSUPPORTED, Stage.PREPARING, Stage.READY ->
                    say(Component.translatable("companions.voice.${state.stage.name.lowercase()}"))
                else -> Unit
            }
        }
        // The first download takes longer than a line stays up, so its share stays on the screen until it ends.
        if (state.stage == Stage.PREPARING) {
            line = Component.translatable("companions.voice.preparing").append(" ${(state.progress * 100).toInt()}%")
            expiry = now() + 1000
        }
        val center = g.guiWidth() / 2
        val bottom = g.guiHeight() - 72
        val age = now - started
        val understood = now < heardUntil
        if (listening || (question && age in 0..1450) || understood) {
            val pos = anchor
            val x = pos?.let { (center * (1 + it.x)).roundToInt().coerceIn(16, g.guiWidth() - 16) } ?: center
            val y = pos?.let { (g.guiHeight() * .5 * (1 - it.y)).roundToInt().coerceAtLeast(25) } ?: bottom - 8
            if (listening) microphone(g, x, y - 9, state.level)
            else if (understood) check(g, x, y)
            else bubble(g, x, y, min(age / 115f, (1450 - age) / 210f).coerceIn(0f, 1f))
            if (pos == null && now >= expiry) partner?.takeIf { it.isAlive }?.let {
                g.drawCenteredString(client.font, it.pokemon.getDisplayName(), x, y + 2, -1)
            }
        }
        val alpha = ((expiry - now) * 255 / 450).coerceIn(0, 255).toInt()
        if (alpha > 4) line?.let {
            val font = client.font
            val scale = min(1f, (g.guiWidth() - 12f) / font.width(it).coerceAtLeast(1))
            g.pose().pushPose()
            g.pose().translate(center.toFloat(), bottom.toFloat(), 0f)
            g.pose().scale(scale, scale, 1f)
            g.drawCenteredString(font, it, 0, 0, (alpha shl 24) or 0xfff5d4)
            g.pose().popPose()
        }
        if (debug && state.transcript.isNotEmpty()) {
            g.drawWordWrap(client.font, Component.literal(state.transcript), 6, 6, g.guiWidth() - 12, -1)
        }
    }

    private const val INK = 0xff19263a.toInt()
    private const val MINT = 0xff68f5cd.toInt()

    private fun microphone(g: GuiGraphics, x: Int, y: Int, level: Float) {
        fun stroke(a: Int, b: Int, c: Int, d: Int, color: Int) {
            g.fill(x+a-1, y+b-1, x+c+1, y+d+1, INK)
            g.fill(x+a, y+b, x+c, y+d, color)
        }
        stroke(-3, 5, 3, 6, MINT)
        stroke(-4, 2, 4, 3, MINT)
        g.fill(x-1, y+3, x+1, y+6, MINT)
        for (side in listOf(-1, 1)) {
            val edge = x + side * 4
            g.fill(edge-1, y-2, edge+2, y+3, INK)
            g.fill(edge, y-1, edge+1, y+2, MINT)
            for (i in 0..1) {
                val h = (level * (5 - 2*i)).roundToInt()
                val offset = side * (8 + 3*i)
                stroke(offset, -1-h, offset+1, h, MINT)
            }
        }
        stroke(-2, -6, 2, 1, -1)
        g.fill(x-1, y-5, x+1, y, MINT)
    }

    private fun bubble(g: GuiGraphics, x: Int, y: Int, scale: Float) {
        g.pose().pushPose()
        g.pose().translate(x.toFloat(), y.toFloat(), 0f)
        g.pose().scale(scale, scale, 1f)
        val cream = 0xfffff6da.toInt()
        g.fill(-4, -6, 3, -2, INK)
        g.fill(-3, -3, 0, 0, INK)
        for (i in 0..2) {
            g.fill(-6-2*i, -23+i*2, 6+2*i, -4-i*2, INK)
        }
        for (i in 0..2) {
            g.fill(-5-2*i, -22+i*2, 5+2*i, -6-i*2, cream)
        }
        g.fill(-3, -9, 2, -4, cream)
        g.fill(-2, -5, 0, -2, cream)
        g.pose().translate(1f, -18f, 0f)
        g.pose().scale(1.25f, 1.25f, 1f)
        g.drawString(client.font, "?", -3, 0, INK, false)
        g.pose().popPose()
    }

    private fun check(g: GuiGraphics, x: Int, y: Int) {
        g.fill(x - 7, y - 6, x + 8, y + 6, INK)
        g.fill(x - 6, y - 5, x + 7, y + 5, MINT)
        g.fill(x - 4, y - 2, x - 2, y, INK)
        g.fill(x - 2, y, x, y + 2, INK)
        g.fill(x, y - 1, x + 2, y + 1, INK)
        g.fill(x + 2, y - 3, x + 4, y - 1, INK)
        g.fill(x + 4, y - 5, x + 6, y - 3, INK)
    }
}
