package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.Gather
import dev.companions.clipBlock
import kotlin.math.abs
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.SectionPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/**
 * Finds the closest tree, stone or ore around the trainer, as far as the world around them is running.
 *
 * It stays cheap because every chunk section keeps a short list of the kinds of block it holds. Sections without the
 * wanted kind are skipped without looking at their 4096 blocks, and the search stops at the first ring that has enough.
 */
object Scout {
    internal fun supplies(owner: ServerPlayer, actor: PokemonEntity, center: Vec3): List<ItemEntity> =
        owner.serverLevel().getEntitiesOfClass(ItemEntity::class.java, AABB(center, center).inflate(6.0, 2.5, 6.0)) {
            Helping.eligible(owner, center, it) &&
                clipBlock(actor, actor.eyePosition, it.boundingBox.center).type == HitResult.Type.MISS
        }.sortedBy { it.distanceToSqr(actor) }

    internal fun furnaces(owner: ServerPlayer, center: BlockPos): List<BlockPos> {
        val world = owner.serverLevel()
        return BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 2, 6)).asSequence()
            .filter { world.isPositionEntityTicking(it) && world.getBlockState(it).`is`(Blocks.FURNACE) }
            .map { it.immutable() }.filter { clipBlock(owner, owner.eyePosition, Vec3.atCenterOf(it)).blockPos == it }
            .sortedBy { it.distSqr(center) }.toList()
    }

    /** Only loaded farmland and mature crops. Never scan an entire chunk for local work. */
    internal fun garden(p: ServerPlayer, center: BlockPos, water: Boolean, harvest: Boolean): List<Pair<BlockPos, String>> {
        if (!water && !harvest) return emptyList()
        val world = p.serverLevel()
        val jobs = mutableListOf<Pair<BlockPos, String>>()
        for (at in BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 1, 6))) {
            if (!world.isPositionEntityTicking(at)) continue
            val state = world.getBlockState(at)
            val block = state.block
            val kind = when {
                harvest && block is CropBlock && block.isMaxAge(state) -> "harvest"
                water && block is FarmBlock && state.getValue(FarmBlock.MOISTURE) == 0 -> "hydrate"
                else -> continue
            }
            // Trip checks sight to the center of its target. Aim above the furrow, never through dirt.
            val target = if (kind == "hydrate") at.above() else at.immutable()
            if (kind == "hydrate" && !world.isEmptyBlock(target) && world.getBlockState(target).block !is CropBlock) continue
            val ray = clipBlock(p, p.eyePosition, Vec3.atCenterOf(target))
            if (ray.type == HitResult.Type.MISS || ray.blockPos == target) jobs += target to kind
        }
        return jobs.sortedBy { it.first.distSqr(center) }
    }

    /** In blocks. The checks make it small, because their worlds sit side by side. */
    private val RANGE = Integer.getInteger("companions.searchRange", 160)
    private const val HEIGHT = 40
    private const val ENOUGH = 8
    /** Under a roof, only what the trainer can see from this near counts. */
    private const val SIGHT = 32
    /** Lines of sight that one search may check. */
    private const val MAX_LOOKS = 400

    private val ores = mapOf(
        Gather.COAL to BlockTags.COAL_ORES, Gather.IRON to BlockTags.IRON_ORES, Gather.COPPER to BlockTags.COPPER_ORES,
        Gather.GOLD to BlockTags.GOLD_ORES, Gather.REDSTONE to BlockTags.REDSTONE_ORES, Gather.LAPIS to BlockTags.LAPIS_ORES,
        Gather.DIAMOND to BlockTags.DIAMOND_ORES, Gather.EMERALD to BlockTags.EMERALD_ORES,
    )

    fun matches(what: Gather, state: BlockState): Boolean = when (what) {
        Gather.WOOD -> state.`is`(BlockTags.LOGS)
        Gather.STONE -> state.`is`(BlockTags.BASE_STONE_OVERWORLD) || state.`is`(BlockTags.BASE_STONE_NETHER)
        Gather.ORE -> ores.values.any(state::`is`)
        else -> state.`is`(ores.getValue(what))
    }

    /** Closest first. Each result has the side from which it can be reached. */
    @JvmOverloads
    fun find(p: ServerPlayer, what: Gather, skip: List<BlockPos> = emptyList()): List<BlockHitResult> {
        val world = p.serverLevel()
        val here = p.blockPosition()
        val found = mutableListOf<BlockHitResult>()
        val home = SectionPos.of(here)
        val rings = RANGE / 16 + 1
        var looks = 0
        // Under the open sky the surface is enough. In a cave, look around too.
        val roof = what != Gather.WOOD && world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, here.x, here.z) > here.y + 2
        val start = System.nanoTime()
        for (ring in 0..rings) {
            // Everything in this ring is farther than what the last rings already gave.
            if (found.size >= ENOUGH && found.sortedBy { distance(it, here) }[ENOUGH - 1].let { distance(it, here) } < (ring - 1) * 16.0) break
            for (cx in home.x - ring..home.x + ring) for (cz in home.z - ring..home.z + ring) {
                if (maxOf(abs(cx - home.x), abs(cz - home.z)) != ring) continue
                if (!world.isPositionEntityTicking(BlockPos(cx * 16 + 8, here.y, cz * 16 + 8))) continue
                val chunk = world.chunkSource.getChunkNow(cx, cz) ?: continue
                if (what != Gather.WOOD) surface(world, p, chunk, what, here, found)
                if (what != Gather.WOOD && (!roof || ring > SIGHT / 16 + 1)) continue
                for (index in chunk.sections.indices) {
                    val section = chunk.sections[index]
                    val bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index))
                    if (bottom > here.y + HEIGHT || bottom + 15 < here.y - HEIGHT) continue
                    if (section.hasOnlyAir() || !section.maybeHas { matches(what, it) }) continue
                    for (y in 0..15) for (z in 0..15) for (x in 0..15) {
                        if (looks >= MAX_LOOKS || !matches(what, section.getBlockState(x, y, z))) continue
                        val at = BlockPos(cx * 16 + x, bottom + y, cz * 16 + z)
                        if (what == Gather.WOOD) {
                            // Only the foot of a trunk counts, not every log of it.
                            if (at.distSqr(here) > RANGE.toDouble() * RANGE || matches(what, world.getBlockState(at.below())) || !hasCrown(world, at)) continue
                            found += face(at, Direction.getNearest(p.x - at.x - 0.5, 0.0, p.z - at.z - 0.5))
                        } else {
                            if (at.distSqr(here) > minOf(SIGHT, RANGE).toDouble().let { it * it }) continue
                            val side = openSide(world, p, at) ?: continue
                            if (what == Gather.STONE && !natural(world, at, side)) continue
                            looks++
                            if (seen(world, p, at, side)) found += face(at, side)
                        }
                    }
                }
            }
        }
        val took = (System.nanoTime() - start) / 1_000_000
        if (took > 25 || java.lang.Boolean.getBoolean("companions.trace")) dev.companions.LOG.info("FieldLab scout {} found {} in {} ms", what, found.size, took)
        return found.filter { hit -> skip.none { it.closerThan(hit.blockPos, 7.0) } }.sortedBy { distance(it, here) }.take(ENOUGH * 3)
    }

    private fun distance(hit: BlockHitResult, from: BlockPos) = kotlin.math.sqrt(hit.blockPos.distSqr(from))

    fun face(at: BlockPos, side: Direction) =
        BlockHitResult(Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(side.normal).scale(0.5)), side, at, false)

    /** Stone and ore under the open sky. It only visits the skin of the land, so caves below cost nothing. */
    private fun surface(world: ServerLevel, p: ServerPlayer, chunk: LevelChunk, what: Gather, here: BlockPos, found: MutableList<BlockHitResult>) {
        if (chunk.sections.none { !it.hasOnlyAir() && it.maybeHas { state -> matches(what, state) } }) return
        val land = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES
        fun height(x: Int, z: Int) =
            if (x shr 4 == chunk.pos.x && z shr 4 == chunk.pos.z) chunk.getHeight(land, x and 15, z and 15) + 1 else world.getHeight(land, x, z)
        for (x in chunk.pos.minBlockX..chunk.pos.maxBlockX) for (z in chunk.pos.minBlockZ..chunk.pos.maxBlockZ) {
            val top = height(x, z)
            if (abs(top - here.y) > HEIGHT + 24) continue
            // Most of the land is flat, so stop here unless its top or its sides can be the wanted block.
            val north = height(x, z - 1); val south = height(x, z + 1); val west = height(x - 1, z); val east = height(x + 1, z)
            val lowest = minOf(minOf(north, south), minOf(west, east))
            if (lowest >= top - 1 && !matches(what, chunk.getBlockState(BlockPos(x, top - 1, z)))) continue
            val around = mapOf(Direction.NORTH to north, Direction.SOUTH to south, Direction.WEST to west, Direction.EAST to east)
            // Plain numbers on purpose: Java 21.0.7 crashed while compiling Kotlin's min() of a collection in this loop.
            for (y in top - 1 downTo maxOf(minOf(top - 1, lowest), top - 24)) {
                val at = BlockPos(x, y, z)
                if (abs(y - here.y) > HEIGHT || at.distSqr(here) > RANGE.toDouble() * RANGE || !matches(what, chunk.getBlockState(at))) continue
                val to = p.eyePosition.subtract(Vec3.atCenterOf(at))
                val side = around.filterValues { it <= y }.keys.maxByOrNull { Vec3.atLowerCornerOf(it.normal).dot(to) } ?: Direction.UP
                if (what != Gather.STONE || natural(world, at, side)) found += face(at, side)
            }
        }
    }

    /** True when the land is higher on every side a few steps away. */
    fun inPit(world: ServerLevel, at: BlockPos) = listOf(5, 10).any { far ->
        Direction.Plane.HORIZONTAL.all { world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.x + it.stepX * far, at.z + it.stepZ * far) > at.y + 3 }
    }

    /** A tree has natural leaves near the end of its trunk. A log house has none. */
    private fun hasCrown(world: ServerLevel, foot: BlockPos): Boolean {
        var top = foot
        while (top.y < foot.y + 30 && matches(Gather.WOOD, world.getBlockState(top.above()))) top = top.above()
        return BlockPos.betweenClosed(top.offset(-2, -1, -2), top.offset(2, 2, 2)).any {
            val state = world.getBlockState(it)
            state.`is`(BlockTags.LEAVES) && !state.getOptionalValue(BlockStateProperties.PERSISTENT).orElse(false) || state.`is`(BlockTags.WART_BLOCKS)
        }
    }

    /** The free side that looks most toward the trainer. */
    private fun openSide(world: ServerLevel, p: ServerPlayer, at: BlockPos): Direction? {
        val to = p.eyePosition.subtract(Vec3.atCenterOf(at))
        return Direction.entries.filter { it != Direction.DOWN && world.getBlockState(at.relative(it)).getCollisionShape(world, at.relative(it)).isEmpty }
            .maxByOrNull { Vec3.atLowerCornerOf(it.normal).dot(to) }
    }

    /** Partners have eyes, not X-ray: the trainer could see it from here. What lies under the sky is in [surface]. */
    private fun seen(world: ServerLevel, p: ServerPlayer, at: BlockPos, side: Direction): Boolean {
        val front = at.relative(side)
        val to = Vec3.atCenterOf(front)
        return world.clip(ClipContext(p.eyePosition, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).type == HitResult.Type.MISS
    }

    /** A hillside goes on behind the first block. A wall that someone built does not. */
    private fun natural(world: ServerLevel, at: BlockPos, side: Direction): Boolean {
        fun ground(b: BlockPos) = world.getBlockState(b).let {
            matches(Gather.STONE, it) || matches(Gather.ORE, it) || it.`is`(BlockTags.DIRT) || it.`is`(BlockTags.BASE_STONE_OVERWORLD)
        }
        val back = side.opposite
        return (1..3).all { ground(at.relative(back, it)) } && ground(at.below())
    }
}
