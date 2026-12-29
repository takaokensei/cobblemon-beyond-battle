package dev.companions

import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.monster.Monster

/** A small readout for the partner the player is deliberately looking at. */
internal object PartnerCard {
    private val client get() = Minecraft.getInstance()

    fun register() {
        HudRenderCallback.EVENT.register { graphics, _ -> draw(graphics) }
    }

    private fun draw(graphics: GuiGraphics) {
        val player = client.player ?: return
        if (!player.isShiftKeyDown || client.options.hideGui || client.screen != null) return
        val partner = client.crosshairPickEntity as? PokemonEntity ?: return
        if (!partner.isAlive || partner.isInvisible || partner.ownerUUID != player.uuid || partner.level() !== player.level()) return

        val activity = activity(partner)
        val mood = mood(partner, player)
        val name = partner.pokemon.getDisplayName().string
        val font = client.font
        val width = (maxOf(font.width(name), font.width(activity)) + 34).coerceAtLeast(124)
            .coerceAtMost(graphics.guiWidth() - 16)
        val left = (graphics.guiWidth() - width) / 2
        val top = graphics.guiHeight() / 2 + 18
        val shownName = font.plainSubstrByWidth(name, width - 32)
        val shownActivity = font.plainSubstrByWidth(activity, width - 32)

        graphics.fill(left, top, left + width, top + 36, 0xc915202b.toInt())
        graphics.drawString(font, Component.literal("●"), left + 8, top + 5, mood, false)
        graphics.drawString(font, Component.literal(shownName), left + 21, top + 5, 0xfff5f2e8.toInt(), false)
        graphics.drawString(font, Component.literal(shownActivity), left + 21, top + 19, 0xffbdcbd5.toInt(), false)
    }

    private fun activity(partner: PokemonEntity): String {
        val key = when {
            partner.getCurrentPoseType() == PoseType.SLEEP -> "companions.card.activity.sleeping"
            partner.isInWater || partner.getCurrentPoseType() == PoseType.SWIM -> "companions.card.activity.swimming"
            partner.getCurrentPoseType() == PoseType.FLY || partner.getCurrentPoseType() == PoseType.HOVER ->
                "companions.card.activity.flying"
            partner.deltaMovement.horizontalDistanceSqr() > 0.0025 -> "companions.card.activity.moving"
            else -> "companions.card.activity.resting"
        }
        return Component.translatable(key).string
    }

    private fun mood(partner: PokemonEntity, player: net.minecraft.client.player.LocalPlayer): Int {
        val threatened = partner.level().getEntitiesOfClass(
            Monster::class.java, partner.boundingBox.inflate(MoodPolicy.THREAT_RANGE),
        ) { it.isAlive && !it.isInvisible && partner.hasLineOfSight(it) }.isNotEmpty()
        val recentlyHurt = player.lastHurtByMob != null &&
            player.tickCount - player.lastHurtByMobTimestamp in 0..MoodPolicy.HURT_MEMORY_TICKS
        return when (MoodPolicy.evaluate(
            threatened,
            MoodPolicy.isLowHealth(partner.pokemon.currentHealth, partner.pokemon.maxHealth),
            recentlyHurt,
        )) {
            PartnerMood.ANGRY -> 0xffff725e.toInt()
            PartnerMood.SAD -> 0xffffcf69.toInt()
            PartnerMood.CALM -> 0xff73e6ad.toInt()
        }
    }
}
