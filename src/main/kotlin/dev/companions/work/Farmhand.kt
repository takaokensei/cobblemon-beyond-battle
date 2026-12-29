package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CarriedDrop
import dev.companions.CarryVisual
import dev.companions.Gesture
import dev.companions.PartnerOrder
import dev.companions.RangePolicy
import dev.companions.action.VanillaProtectionHook
import dev.companions.clipBlock
import java.util.UUID
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Container
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.BarrelBlock
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.level.block.entity.BarrelBlockEntity
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/**
 * Keeps a partner tending one marked field and storing its harvest into a nearby chest or barrel.
 * All mutations stay behind [FieldSwitch] and [VanillaProtectionHook], and items stay real entities until stored.
 */
internal class Farmhand(
    val owner: ServerPlayer,
    val actor: PokemonEntity,
    val center: Vec3,
    var chest: BlockPos?,
    val role: FarmRole? = null,
) {
    var team: FarmTeam? = null
    private val world = owner.serverLevel()
    private var cargo: ItemEntity? = null
    private var seeking: ItemEntity? = null
    private var sowing: Sowing? = null
    private var blockedPlot: BlockPos? = null
    private var retryPlotAt = 0L
    private var ticks = 0
    private var walking = false
    private var fullSaid = false
    private var chestRetry = 0L
    private var ended = false

    val isBusy: Boolean get() = cargo != null || seeking != null || sowing != null

    /**
     * Drives carrying a picked-up drop to the chest. Returns true while a store/pickup leg owns the partner.
     */
    fun tick(now: Long): Boolean = CarryVisual.withCarrier(actor) { stepTick(now) }

    private fun stepTick(now: Long): Boolean {
        if (ended) return false
        sowing?.let { return advanceSowing(it, now) }
        val item = cargo
        if (item != null) {
            if (!item.isAlive || item.item.isEmpty || item.level() !== world ||
                !(item as CarriedDrop).companionsAllows(owner.uuid)
            ) {
                releaseCargo()
                return false
            }
            val pos = chest
            if (pos == null || !validChest(world, owner, pos)) {
                chest = findChest(world, owner, BlockPos.containing(center))
                if (chest == null) {
                    releaseCargo()
                    return false
                }
            }
            val targetPos = chest!!
            ticks++
            if (ticks > LEG_LIMIT) {
                releaseCargo()
                chestRetry = now + 200
                return false
            }
            carry(item)
            val targetVec = Vec3.atCenterOf(targetPos)
            if (near(targetVec, 1.9)) {
                halt()
                actor.lookControl.setLookAt(targetVec)
                val container = openContainer(world, owner, targetPos)
                if (container == null) {
                    chest = null
                    releaseCargo()
                    return false
                }
                val moved = insert(container, item.item)
                if (moved > 0) {
                    fullSaid = false
                    container.setChanged()
                    val sound = if (world.getBlockState(targetPos).block is BarrelBlock) {
                        SoundEvents.BARREL_CLOSE
                    } else {
                        SoundEvents.CHEST_CLOSE
                    }
                    world.playSound(null, targetPos, sound, SoundSource.BLOCKS, 0.6f, 1.0f)
                    if (item.item.isEmpty) {
                        team?.releaseDrop(actor.pokemon.uuid, item.uuid)
                        (item as CarriedDrop).companionsCarry(false)
                        item.discard()
                        cargo = null
                        ticks = 0
                        if (!actor.isSilent) {
                            dev.companions.Viewers.playGesture(actor, linkedSetOf(Gesture.HAPPY), owner)
                        }
                        // Chain straight to the next harvest drop so multi-drop harvests don't stall.
                        tryStore(now)
                        return true
                    }
                }
                // Container had no room for the rest: drop safely and stop retrying until something frees space.
                chestRetry = now + 200
                if (!fullSaid) {
                    fullSaid = true
                    owner.say("farm_storage_full")
                }
                releaseCargo()
                return false
            }
            walk(targetVec)
            return true
        }

        val target = seeking ?: return false
        if (!eligibleDrop(target, owner, center)) {
            seeking = null
            halt()
            return false
        }
        ticks++
        if (ticks > LEG_LIMIT) {
            seeking = null
            halt()
            return false
        }
        if (near(target.position(), 1.2) &&
            clipBlock(actor, actor.eyePosition, target.boundingBox.center.add(0.0, 0.25, 0.0)).type == HitResult.Type.MISS
        ) {
            halt()
            cargo = target
            seeking = null
            (target as CarriedDrop).companionsCarry(true)
            carry(target)
            ticks = 0
            return true
        }
        walk(target.position())
        return true
    }

    private fun advanceSowing(job: Sowing, now: Long): Boolean {
        val goal = if (job.collected) job.plot else job.chest
        val point = Vec3.atCenterOf(goal)
        if (++ticks > LEG_LIMIT || team?.canClaimBlock(actor.pokemon.uuid, job.plot) == false) {
            blockedPlot = job.plot
            retryPlotAt = now + 400
        } else {
            if (job.collected && ticks % 6 == 0) job.preview(this)
            val hit = clipBlock(actor, actor.eyePosition, point)
            if (!near(point, 1.6) || (hit.type != HitResult.Type.MISS && hit.blockPos != goal)) {
                walk(point)
                return true
            }
            halt()
            actor.lookControl.setLookAt(point.x, point.y, point.z)
            if (job.visit(this)) {
                ticks = 0
                return true
            }
        }
        cancelSowing()
        halt()
        return true
    }

    fun cancelSowing() {
        val job = sowing ?: return
        team?.releaseBlock(actor.pokemon.uuid, job.plot)
        sowing = null
        ticks = 0
    }

    /** A lone Grass partner alternates jobs. In a team a dedicated sower takes priority. */
    fun tryStore(now: Long): Boolean {
        if (ended || isBusy || now < chestRetry) return false
        val t = team
        val canSow = actor.pokemon.types.any { it.showdownId == "grass" } &&
            (role == FarmRole.SOW || t?.members?.none { it.role == FarmRole.SOW } != false)
        val canStore = t == null || role == FarmRole.CARRY || !t.hasActiveCarrier()
        if (!canSow && !canStore) return false
        val pos = chest?.takeIf { validChest(world, owner, it) }
            ?: findChest(world, owner, BlockPos.containing(center)).also {
                chest = it
                if (it == null) fullSaid = false
            }
            ?: return false
        if (canSow) {
            sowing = Sowing.plan(this, pos, blockedPlot?.takeIf { now < retryPlotAt })
            if (sowing != null) {
                ticks = 0
                return true
            }
        }
        if (!canStore) return false
        val drop = world.getEntitiesOfClass(ItemEntity::class.java, AABB(center, center).inflate(6.0, 2.5, 6.0)) {
            eligibleDrop(it, owner, center) &&
                clipBlock(actor, actor.eyePosition, it.boundingBox.center.add(0.0, 0.25, 0.0)).type == HitResult.Type.MISS &&
                (t == null || t.canClaimDrop(actor.pokemon.uuid, it.uuid))
        }.minByOrNull { it.distanceToSqr(actor) } ?: return false
        if (t != null && !t.claimDrop(actor.pokemon.uuid, drop.uuid)) return false
        seeking = drop
        ticks = 0
        walk(drop.position())
        return true
    }

    fun stop() {
        if (ended) return
        ended = true
        cancelSowing()
        seeking?.let { team?.releaseDrop(actor.pokemon.uuid, it.uuid) }
        seeking = null
        releaseCargo()
        if (!actor.isRemoved) halt()
    }

    private fun carry(item: ItemEntity) {
        item.setPos(actor.x, actor.boundingBox.maxY + 0.65, actor.z)
        item.deltaMovement = Vec3.ZERO
        item.hasImpulse = true
    }

    private fun releaseCargo() {
        val item = cargo ?: return
        cargo = null
        team?.releaseDrop(actor.pokemon.uuid, item.uuid)
        (item as CarriedDrop).companionsCarry(false)
        if (!item.isRemoved) {
            if (!item.hasPickUpDelay()) item.setPickUpDelay(20)
            item.hasImpulse = true
        }
        ticks = 0
    }

    private fun near(pos: Vec3, radius: Double) =
        actor.position().distanceTo(pos) <= radius + actor.bbWidth * 0.5

    private fun halt() {
        actor.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
        actor.navigation.stop()
        actor.moveControl.setWantedPosition(actor.x, actor.y, actor.z, 0.0)
        actor.zza = 0f
        actor.xxa = 0f
        actor.speed = 0f
        walking = false
    }

    private fun walk(goal: Vec3) {
        if (!walking || ticks % 8 == 0) {
            actor.brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, WalkTarget(goal, 1.3f, 0), 12L)
            actor.navigation.moveTo(goal.x, goal.y, goal.z, 1.3)
            PartnerOrder.passTrainer(actor, owner)
            walking = true
        }
    }

    companion object {
        private const val LEG_LIMIT = 240
        const val OWNER_RANGE = 22.0

        fun isFarmType(actor: PokemonEntity): Boolean {
            val types = actor.pokemon.types.map { it.showdownId }
            return types.any { it in setOf("water", "grass", "ground", "rock") } || FarmScythePolicy.isBladeActor(actor)
        }

        /** Finds the farmland or crop block under the trainer's crosshair. */
        fun findField(p: ServerPlayer): BlockPos? {
            val from = p.eyePosition
            val to = from.add(p.lookAngle.scale(RangePolicy.TRAINER_AIM_RANGE))
            val hit = p.level().clip(ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p))
            if (hit.type != HitResult.Type.BLOCK) return null
            val pos = hit.blockPos
            val block = p.level().getBlockState(pos).block
            return when (block) {
                is CropBlock -> pos.immutable()
                is FarmBlock -> pos.above().immutable()
                else -> null
            }
        }

        fun canTouch(world: ServerLevel, owner: ServerPlayer, pos: BlockPos): Boolean {
            if (!VanillaProtectionHook.canActAt(world, owner, pos, mutatesBlock = true)) return false
            val state = world.getBlockState(pos)
            return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(world, owner, pos, state, world.getBlockEntity(pos))
        }

        fun validChest(world: ServerLevel, owner: ServerPlayer, pos: BlockPos): Boolean {
            if (!world.isPositionEntityTicking(pos)) return false
            if (!canTouch(world, owner, pos)) return false
            val be = world.getBlockEntity(pos) ?: return false
            return be is ChestBlockEntity || be is BarrelBlockEntity
        }

        fun findChest(world: ServerLevel, owner: ServerPlayer, center: BlockPos): BlockPos? =
            BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 2, 6)).asSequence()
                .map { it.immutable() }
                .filter { validChest(world, owner, it) }
                .minByOrNull { it.distSqr(center) }

        private fun openContainer(world: ServerLevel, owner: ServerPlayer, pos: BlockPos): Container? {
            if (!validChest(world, owner, pos)) return null
            val state = world.getBlockState(pos)
            val block = state.block
            if (block is ChestBlock) return ChestBlock.getContainer(block, state, world, pos, true)
            return world.getBlockEntity(pos) as? BarrelBlockEntity
        }

        private fun eligibleDrop(item: ItemEntity, owner: ServerPlayer, center: Vec3): Boolean {
            if (!item.isAlive || item.item.isEmpty || item.isPassenger || item.level() !== owner.level()) return false
            if (!item.onGround() || item.hasPickUpDelay() || item.age < 12) return false
            if (item.owner != null && item.owner !== owner) return false
            val drop = item as CarriedDrop
            if (drop.companionsCarried() || !drop.companionsAllows(owner.uuid)) return false
            val pos = item.position()
            return kotlin.math.abs(pos.x - center.x) <= 6 &&
                kotlin.math.abs(pos.z - center.z) <= 6 &&
                kotlin.math.abs(pos.y - center.y) <= 2.5
        }

        /**
         * Pure slot-packing plan: fills matching partial stacks first, then empty slots.
         * Returns the amount added to each slot and the leftover that did not fit.
         */
        fun planInsert(existing: IntArray, matching: BooleanArray, maxPerSlot: Int, incoming: Int): Pair<IntArray, Int> {
            val deltas = IntArray(existing.size)
            var left = incoming.coerceAtLeast(0)
            if (left == 0 || maxPerSlot <= 0) return deltas to left
            // Pass 1: merge onto existing matching stacks.
            for (i in existing.indices) {
                if (left == 0) break
                if (!matching[i] || existing[i] <= 0 || existing[i] >= maxPerSlot) continue
                val add = minOf(left, maxPerSlot - existing[i])
                deltas[i] += add
                left -= add
            }
            // Pass 2: use empty slots.
            for (i in existing.indices) {
                if (left == 0) break
                if (existing[i] != 0 || deltas[i] != 0) continue
                val add = minOf(left, maxPerSlot)
                deltas[i] += add
                left -= add
            }
            return deltas to left
        }

        /** Inserts as much of [stack] as fits into [container], shrinking [stack] by the exact amount moved. */
        fun insert(container: Container, stack: ItemStack): Int {
            if (stack.isEmpty) return 0
            val size = container.containerSize
            val maxPerSlot = minOf(stack.maxStackSize, container.maxStackSize)
            val existing = IntArray(size)
            val matching = BooleanArray(size)
            for (i in 0 until size) {
                val slot = container.getItem(i)
                existing[i] = if (slot.isEmpty) 0 else slot.count
                matching[i] = !slot.isEmpty && ItemStack.isSameItemSameComponents(slot, stack)
            }
            val (deltas, left) = planInsert(existing, matching, maxPerSlot, stack.count)
            val moved = stack.count - left
            if (moved <= 0) return 0
            for (i in 0 until size) {
                val add = deltas[i]
                if (add <= 0) continue
                val slot = container.getItem(i)
                if (slot.isEmpty) {
                    container.setItem(i, stack.copyWithCount(add))
                } else {
                    slot.grow(add)
                    container.setItem(i, slot)
                }
            }
            stack.shrink(moved)
            return moved
        }
    }
}
