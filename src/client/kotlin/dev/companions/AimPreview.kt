package dev.companions

import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.spectacle.Painter
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/** Shows the exact server-resolved target while the trainer is charging a move. */
internal object AimPreview {
    private const val EDGE = 0.018
    private const val FALLBACK_COLOR = 0xD8F4FF

    private var held = false
    private var world: ClientLevel? = null
    private var frame: CastFrame? = null

    fun register() {
        WorldRenderEvents.LAST.register(::draw)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> clear() }
    }

    fun setHeld(value: Boolean) {
        held = value
        if (!value) clear()
    }

    fun receive(level: ClientLevel, next: CastFrame) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return clear()
        val actor = level.getEntity(next.actorId) as? PokemonEntity ?: return
        if (actor.uuid != next.actorUuid || actor.ownerUUID != player.uuid) return
        if (!held) return
        if (next.canceled || (next.phase != Phase.AIM && next.phase != Phase.CHARGE)) {
            if (frame?.action == next.action) clear()
            return
        }
        world = level
        frame = next
    }

    private fun draw(ctx: WorldRenderContext) {
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return clear()
        val current = frame ?: return
        if (!held || mc.screen != null || world !== level || mc.player == null || current.canceled) return clear()
        val box = targetBox(level, current) ?: return clear()
        val color = Moves.getByName(current.moveId)?.elementalType?.hue ?: FALLBACK_COLOR
        Painter.marks(ctx, light = false) { outline(box, color) }
    }

    private fun targetBox(level: ClientLevel, current: CastFrame): AABB? {
        val point = current.end
        if (!point.x.isFinite() || !point.y.isFinite() || !point.z.isFinite()) return null

        // Entity targets are sent as the center of the server-selected entity's bounding box.
        val around = AABB(point.x, point.y, point.z, point.x, point.y, point.z).inflate(1.5)
        val target = level.getEntitiesOfClass(LivingEntity::class.java, around) { it.isAlive && !it.isRemoved }
            .minByOrNull { it.boundingBox.center.distanceToSqr(point) }
            ?.takeIf { it.boundingBox.center.distanceToSqr(point) <= 0.0225 }
        if (target != null) return target.boundingBox.inflate(0.025)

        // Block targets are sent as the face hit point; step inward to choose the block at an exact edge.
        val normal = current.hitNormal
        val inside = if (normal.lengthSqr() > 0.5) normal.scale(-0.002) else Vec3.ZERO
        val pos = BlockPos.containing(point.add(inside))
        val shape = level.getBlockState(pos).getShape(level, pos)
        if (shape.isEmpty) return null
        return shape.bounds().move(pos).inflate(0.003)
    }

    private fun Painter.outline(box: AABB, color: Int) {
        val x0 = box.minX; val x1 = box.maxX
        val y0 = box.minY; val y1 = box.maxY
        val z0 = box.minZ; val z1 = box.maxZ
        for (y in listOf(y0, y1)) {
            edge(Vec3(x0, y, z0), Vec3(x1, y, z0), color)
            edge(Vec3(x0, y, z1), Vec3(x1, y, z1), color)
        }
        for (z in listOf(z0, z1)) {
            edge(Vec3(x0, y0, z), Vec3(x0, y1, z), color)
            edge(Vec3(x1, y0, z), Vec3(x1, y1, z), color)
        }
        for (x in listOf(x0, x1)) {
            edge(Vec3(x, y0, z0), Vec3(x, y0, z1), color)
            edge(Vec3(x, y1, z0), Vec3(x, y1, z1), color)
        }
    }

    private fun Painter.edge(from: Vec3, to: Vec3, color: Int) {
        val along = to.subtract(from)
        if (along.lengthSqr() < 1e-8) return
        val tangent = along.normalize()
        var across = tangent.cross(Vec3(0.0, 0.0, 1.0))
        if (across.lengthSqr() < 1e-6) across = tangent.cross(Vec3(0.0, 1.0, 0.0))
        across = across.normalize().scale(EDGE)
        val depth = tangent.cross(across).normalize().scale(EDGE)
        quad(
            from.add(across).add(depth), to.add(across).add(depth),
            to.subtract(across).subtract(depth), from.subtract(across).subtract(depth), color, 0.94,
        )
    }

    private fun clear() {
        world = null
        frame = null
    }
}
