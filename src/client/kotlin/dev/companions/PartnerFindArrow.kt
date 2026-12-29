package dev.companions

import com.mojang.math.Axis
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.*

/** A short-lived edge hint for a partner that just received an order. */
internal object PartnerFindArrow {
    private const val LIFE_TICKS = 200L
    private val INK = 0xff172532.toInt()
    private val MINT = 0xff79f0c1.toInt()

    private var world: ClientLevel? = null
    private var actorId = -1
    private var actorUuid: UUID? = null
    private var lastPosition: Vec3? = null
    private var expiresAt = 0L

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(FindPartnerFrame.TYPE) { frame, context ->
            receive(context.client(), frame)
        }
        HudRenderCallback.EVENT.register { graphics, _ -> draw(Minecraft.getInstance(), graphics) }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> clear() }
    }

    private fun receive(client: Minecraft, frame: FindPartnerFrame) {
        val level = client.level ?: return
        if (frame.actorId < 0 || !frame.position.x.isFinite() || !frame.position.y.isFinite() || !frame.position.z.isFinite()) return
        world = level
        actorId = frame.actorId
        actorUuid = frame.actorUuid
        lastPosition = frame.position.add(0.0, 0.7, 0.0)
        expiresAt = level.gameTime + LIFE_TICKS
    }

    private fun draw(client: Minecraft, graphics: GuiGraphics) {
        val player = client.player ?: return clear()
        val level = client.level ?: return clear()
        val targetUuid = actorUuid ?: return
        var target = lastPosition ?: return clear()
        if (world !== level || level.gameTime > expiresAt) {
            clear()
            return
        }
        if (client.options.hideGui || client.screen != null) return

        val actor = level.getEntity(actorId)
        if (actor != null && (actor.uuid != targetUuid || !actor.isAlive || actor.isRemoved)) return clear()
        if (actor != null) {
            target = actor.eyePosition
            lastPosition = target
        }
        val toTarget = target.subtract(player.eyePosition)
        if (toTarget.lengthSqr() < 2.25) return clear()
        val direction = toTarget.normalize()
        val clearView = actor != null && player.hasLineOfSight(actor)
        if (!PartnerFindPolicy.shouldShow(actor != null, clearView, player.lookAngle.dot(direction))) return

        val yaw = Math.toRadians(player.yRot.toDouble())
        val forwardX = -sin(yaw)
        val forwardZ = cos(yaw)
        val rightX = -cos(yaw)
        val rightZ = -sin(yaw)
        val forward = forwardX * toTarget.x + forwardZ * toTarget.z
        val right = rightX * toTarget.x + rightZ * toTarget.z
        val angle = atan2(right, forward)
        val dx = sin(angle)
        val dy = -cos(angle)
        val limitX = (graphics.guiWidth() / 2.0 - 18.0).coerceAtLeast(2.0)
        val limitY = (graphics.guiHeight() / 2.0 - 20.0).coerceAtLeast(2.0)
        val scale = min(limitX / abs(dx).coerceAtLeast(1e-5), limitY / abs(dy).coerceAtLeast(1e-5))
        val x = graphics.guiWidth() / 2f + (dx * scale).toFloat()
        val y = graphics.guiHeight() / 2f + (dy * scale).toFloat()

        graphics.pose().pushPose()
        graphics.pose().translate(x, y, 0f)
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(Math.toDegrees(angle).toFloat()))
        graphics.drawCenteredString(client.font, "▲", 0, -5, INK)
        graphics.drawCenteredString(client.font, "▲", 0, -6, MINT)
        graphics.pose().popPose()
    }

    private fun clear() {
        world = null
        actorId = -1
        actorUuid = null
        lastPosition = null
        expiresAt = 0L
    }
}
