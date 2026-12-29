package dev.companions

import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import org.joml.Vector4f
import kotlin.math.abs
import kotlin.math.roundToInt

/** Puts a small, screen-facing status badge beside the visible partner's name. */
internal object PartnerStatusHints {
    private data class Badge(val name: String, val hint: PartnerStatusHint, val x: Int, val y: Int, val distance: Double)

    private var badges: List<Badge> = emptyList()

    fun register() {
        WorldRenderEvents.AFTER_ENTITIES.register(::collect)
        HudRenderCallback.EVENT.register { graphics, _ -> draw(graphics) }
    }

    private fun collect(context: WorldRenderContext) {
        val client = Minecraft.getInstance()
        val player = client.player ?: return clear()
        val level = client.level ?: return clear()
        val camera = context.camera().position
        val partial = context.tickCounter().getGameTimeDeltaPartialTick(false)
        val next = mutableListOf<Badge>()

        for (entity in level.entitiesForRendering()) {
            val actor = entity as? PokemonEntity ?: continue
            if (actor.ownerUUID != player.uuid || !actor.isAlive || actor.isRemoved || actor.isInvisible) continue
            val distanceSquared = actor.distanceToSqr(player)
            if (distanceSquared > 48.0 * 48.0 || !player.hasLineOfSight(actor)) continue
            val resting = actor.isSleeping || actor.getCurrentPoseType() == PoseType.SLEEP
            val hint = PartnerStatusHintPolicy.choose(distanceSquared, resting) ?: continue
            val position = actor.getPosition(partial).add(0.0, actor.bbHeight + 0.28, 0.0)
            val projected = Vector4f(
                (position.x - camera.x).toFloat(),
                (position.y - camera.y).toFloat(),
                (position.z - camera.z).toFloat(),
                1f,
            ).mul(context.positionMatrix()).mul(context.projectionMatrix())
            if (projected.w <= 0f || abs(projected.x) >= projected.w || abs(projected.y) >= projected.w) continue
            val x = ((projected.x / projected.w + 1f) * client.window.guiScaledWidth / 2f).roundToInt()
            val y = ((1f - projected.y / projected.w) * client.window.guiScaledHeight / 2f).roundToInt()
            next += Badge(actor.pokemon.getDisplayName().string, hint, x, y, distanceSquared)
        }
        badges = next.sortedBy { it.distance }.take(4)
    }

    private fun draw(graphics: GuiGraphics) {
        val client = Minecraft.getInstance()
        if (client.player == null || client.options.hideGui || client.screen != null) return
        val font = client.font
        for (badge in badges) {
            val name = badge.name
            val nameWidth = font.width(name)
            val width = nameWidth + 16
            if (width > graphics.guiWidth() - 8) continue
            val centerX = badge.x.coerceIn(width / 2 + 4, graphics.guiWidth() - width / 2 - 4)
            val top = (badge.y - 10).coerceIn(4, graphics.guiHeight() - font.lineHeight - 8)
            val left = centerX - width / 2
            graphics.fill(left - 3, top - 2, left + width + 3, top + font.lineHeight + 3, 0xb8182630.toInt())
            graphics.drawString(font, name, left + 2, top, 0xfffff5d8.toInt(), false)
            val iconX = left + nameWidth + 8
            val iconY = top + 2
            when (badge.hint) {
                PartnerStatusHint.TOO_FAR -> arrow(graphics, iconX, iconY)
                PartnerStatusHint.RESTING -> clock(graphics, iconX, iconY)
            }
        }
    }

    private fun arrow(graphics: GuiGraphics, x: Int, y: Int) {
        val ink = 0xff10202b.toInt()
        val mint = 0xff68f5cd.toInt()
        graphics.fill(x - 4, y + 3, x + 5, y + 7, ink)
        graphics.fill(x - 1, y + 4, x + 2, y + 10, mint)
        graphics.fill(x - 4, y + 3, x + 5, y + 5, mint)
        graphics.fill(x - 3, y + 2, x + 4, y + 4, mint)
        graphics.fill(x - 2, y + 1, x + 3, y + 3, mint)
        graphics.fill(x - 1, y, x + 2, y + 2, mint)
    }

    private fun clock(graphics: GuiGraphics, x: Int, y: Int) {
        val ink = 0xff10202b.toInt()
        val cream = 0xffffd879.toInt()
        graphics.fill(x - 4, y + 1, x + 4, y + 9, ink)
        graphics.fill(x - 2, y, x + 2, y + 1, cream)
        graphics.fill(x - 3, y + 1, x + 3, y + 2, cream)
        graphics.fill(x - 4, y + 2, x - 3, y + 7, cream)
        graphics.fill(x + 3, y + 2, x + 4, y + 7, cream)
        graphics.fill(x - 3, y + 7, x + 3, y + 8, cream)
        graphics.fill(x - 2, y + 8, x + 2, y + 9, cream)
        graphics.fill(x, y + 2, x + 1, y + 5, ink)
        graphics.fill(x, y + 4, x + 2, y + 5, ink)
    }

    private fun clear() {
        badges = emptyList()
    }
}
