package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.google.gson.JsonElement
import com.mojang.serialization.JsonOps
import dev.companions.CarriedDrop
import dev.companions.action.ProtectionHook
import dev.companions.clipBlock
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents
import net.minecraft.Util
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.BlockTags
import net.minecraft.tags.FluidTags
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.SingleRecipeInput
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.FurnaceBlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

/** How much one use can do. Attack or Special Attack sets it, and Speed sets how soon the next one comes. */
data class FieldPower(val items: Int, val radius: Int, val cooldown: Int) {
    companion object {
        fun of(attack: Int, special: Int, speed: Int, boosted: Boolean): FieldPower {
            val power = maxOf(attack, special) * if (boosted) 1.5 else 1.0
            val tier = listOf(50, 150, 300).count { power >= it }
            return FieldPower(items = 8 shl tier, radius = tier, cooldown = (200 - speed).coerceIn(0, 200))
        }
    }
}

/** Tool tier and vein budget for mining. Any partner can mine softly; Rock, Steel, Ground and Fighting go harder and deeper. */
data class MiningPower(val tier: Int, val maxBlocks: Int, val reach: Int) {
    companion object {
        val SPECIALISTS = setOf("rock", "steel", "ground", "fighting")

        fun of(types: Collection<String>, level: Int, strength: Int, radius: Int): MiningPower {
            val specialist = types.any { it in SPECIALISTS }
            val tier = if (specialist) {
                when {
                    level >= 50 || strength >= 130 -> 3
                    level >= 25 || strength >= 65 -> 2
                    else -> 1
                }
            } else {
                if (level >= 20 || strength >= 50) 1 else 0
            }
            val maxBlocks = if (specialist) (8 + radius * 6).coerceAtMost(24) else (4 + radius * 2).coerceAtMost(10)
            val reach = if (specialist) 4 else 2
            return MiningPower(tier = tier, maxBlocks = maxBlocks, reach = reach)
        }

        fun requiredTier(needsStone: Boolean, needsIron: Boolean, needsDiamond: Boolean): Int = when {
            needsDiamond -> 3
            needsIron -> 2
            needsStone -> 1
            else -> 0
        }
    }
}

private const val TREE_REACH = 8
private const val TREE_HEIGHT = 34
private const val MAX_LOGS = 256

/**
 * One use of field work on one target. [check] says whether it would do something, without changing anything.
 * [apply] looks at the world again and does it, once, at the contact tick.
 */
class FieldWork(
    private val owner: ServerPlayer,
    private val partner: PokemonEntity,
    val type: FieldType,
    val step: FieldStep,
    val hit: BlockHitResult,
    private val power: FieldPower,
    private val protection: ProtectionHook,
    private val tending: Boolean = false,
    private val supply: Supply? = null,
) {
    private val world = owner.serverLevel()
    private val pos: BlockPos = hit.blockPos
    private val feetY = owner.blockY

    /** A blocked passage must not fall through to mining a patch of the same wall. */
    var tunnelTarget = false
        private set
    private var dry = true
    private val touched = mutableListOf<Vec3>()

    /** Something here would have worked, but the place or the item is not the trainer's to change. */
    var denied = false
        private set

    /** Target is a mineable rock or ore, but above this partner's mining tier. */
    var tooHard = false
        private set

    /** Work that leaves new items on the ground, which the partner then brings. */
    var madeItems = false
        private set
    val cooldown: Int = maxOf(power.cooldown, step.cooldown)

    fun check(): Int { dry = true; return run() }

    fun apply(): Int {
        dry = false
        touched.clear()
        val done = run()
        if (done > 0) show()
        return done
    }

    private fun run(): Int = when (step.kind) {
        "light" -> light()
        "douse" -> douse()
        "smelt" -> smelt()
        "convert" -> convert()
        "replace" -> replace()
        "fill_cauldron" -> fillCauldron()
        "hydrate" -> hydrate()
        "cool_lava" -> coolLava()
        "harvest" -> harvest()
        "pick", "shake", "sweep" -> gust()
        "grow" -> grow()
        "vine" -> vine()
        "strike" -> strike()
        "toggle_bulb" -> toggleBulb()
        "scrape" -> scrape()
        "fell" -> fell()
        "mine" -> mine()
        "tunnel" -> tunnel()
        else -> 0
    }

    // ---- blocks ----

    private fun mayWork(at: BlockPos): Boolean {
        val ok = protection.canActAt(world, owner, at, mutatesBlock = true) &&
            !owner.blockActionRestricted(world, at, owner.gameMode.gameModeForPlayer)
        if (!ok) denied = true
        return ok
    }

    /** Claim mods listen to the break event, so ask it about every block that is about to change. */
    private fun allowed(at: BlockPos, state: BlockState = world.getBlockState(at)): Boolean {
        if (!mayWork(at)) return false
        if (dry) return true
        val ok = PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(world, owner, at, state, world.getBlockEntity(at))
        if (!ok) denied = true
        return ok
    }

    private fun change(at: BlockPos, next: BlockState) = allowed(at) && setAllowed(at, next)

    private fun setAllowed(at: BlockPos, next: BlockState): Boolean {
        if (dry) return true
        val old = world.getBlockState(at)
        val oldEntity = if (next.isAir && !old.isAir) world.getBlockEntity(at) else null
        if (!world.setBlock(at, next, Block.UPDATE_ALL)) return false
        if (next.isAir && !old.isAir) {
            PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(world, owner, at, old, oldEntity)
        }
        touched += Vec3.atCenterOf(at)
        return true
    }

    /** Never behind a cover: at least one side must be open. */
    private fun open(at: BlockPos) = Direction.entries.any { side ->
        val next = at.relative(side)
        !world.getBlockState(next).isCollisionShapeFullBlock(world, next)
    }

    /** The target, and when the step spreads, the same kind of open block connected to it. */
    private fun area(from: BlockPos, wanted: (BlockPos, BlockState) -> Boolean): List<BlockPos> {
        if (!wanted(from, world.getBlockState(from))) return emptyList()
        val radius = if (step.spread) power.radius + (step.raw.get("reach")?.asInt ?: 0) else 0
        val found = linkedSetOf(from)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val here = queue.removeFirst()
            for (next in BlockPos.betweenClosed(here.offset(-1, -1, -1), here.offset(1, 1, 1))) {
                if (next in found || maxOf(abs(next.x - from.x), abs(next.y - from.y), abs(next.z - from.z)) > radius) continue
                if (!open(next) || !wanted(next, world.getBlockState(next))) continue
                next.immutable().let { found += it; queue += it }
            }
        }
        return found.toList()
    }

    private fun each(wanted: (BlockPos, BlockState) -> Boolean, from: BlockPos = pos, work: (BlockPos, BlockState) -> Boolean): Int =
        area(from, wanted).count { work(it, world.getBlockState(it)) }

    private fun light(): Int {
        val state = world.getBlockState(pos)
        if (!CampfireBlock.canLight(state) && !CandleBlock.canLight(state) && !CandleCakeBlock.canLight(state)) return 0
        return if (change(pos, state.setValue(BlockStateProperties.LIT, true))) 1 else 0
    }

    private fun douse(): Int {
        val state = world.getBlockState(pos)
        if (state.`is`(BlockTags.FIRE)) {
            return each({ _, s -> s.`is`(BlockTags.FIRE) }) { at, _ -> change(at, Blocks.AIR.defaultBlockState()) }
        }
        val burning = state.`is`(BlockTags.CAMPFIRES) || state.block is AbstractCandleBlock
        if (!burning || !state.getValue(BlockStateProperties.LIT)) return 0
        if (!allowed(pos)) return 0
        if (!dry) {
            if (state.`is`(BlockTags.CAMPFIRES)) CampfireBlock.dowse(owner, world, pos, state)
            world.setBlock(pos, state.setValue(BlockStateProperties.LIT, false), Block.UPDATE_ALL)
            touched += Vec3.atCenterOf(pos)
        }
        return 1
    }

    private fun replace(): Int {
        val map = step.raw.getAsJsonObject("blocks").entrySet().map { (from, to) -> from to to.asString }
        val underSky = step.raw.get("open_above")?.asBoolean ?: false
        fun target(state: BlockState) = map.firstOrNull { state.matches(it.first) }?.second
        val aimed = target(world.getBlockState(pos)) ?: return 0
        return each({ at, s ->
            target(s) == aimed && !(underSky && world.getBlockState(at.above()).let { it.isSolidRender(world, at.above()) || !it.fluidState.isEmpty })
        }) { at, old ->
            val id = ResourceLocation.tryParse(aimed) ?: return@each false
            val block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null) ?: return@each false
            // Melting ice in the Nether leaves nothing, as in vanilla.
            val next = if (block === Blocks.WATER && world.dimensionType().ultraWarm()) Blocks.AIR else block
            change(at, next.withPropertiesOf(old))
        }
    }

    private fun fillCauldron(): Int {
        val state = world.getBlockState(pos)
        val full = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3)
        if (!state.`is`(Blocks.CAULDRON) && !state.`is`(Blocks.WATER_CAULDRON) || state == full) return 0
        return if (change(pos, full)) 1 else 0
    }

    /** The next stage of a crop that is not ripe yet. */
    private fun growing(at: BlockPos): BlockState? {
        val plant = world.getBlockState(at)
        val crop = plant.block as? CropBlock ?: return null
        return if (crop.isMaxAge(plant)) null else crop.getStateForAge(crop.getAge(plant) + 1)
    }

    private fun hydrate(): Int {
        fun thirsty(at: BlockPos, state: BlockState) = state.block is FarmBlock &&
            (if (tending) state.getValue(FarmBlock.MOISTURE) == 0 else state.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE || !WetSoil.isWet(world, at) && growing(at.above()) != null)
        // Looking at a field usually means looking at the crop, so water the soil under it.
        val soil = if (tending || world.getBlockState(pos).block is BushBlock) pos.below() else pos
        return each(::thirsty, soil) { at, s ->
            val wet = s.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE)
            val done = if (s == wet) allowed(at) else change(at, wet)
            if (done && !dry) {
                WetSoil.water(world, at)
                touched += Vec3.atCenterOf(at)
                // The first watering of the day also makes the crop grow a little.
                growing(at.above())?.let { change(at.above(), it) }
            }
            done
        }
    }

    private fun coolLava(): Int = each({ _, s -> s.block is LiquidBlock && s.fluidState.`is`(FluidTags.LAVA) }) { at, s ->
        change(at, (if (s.fluidState.isSource) Blocks.OBSIDIAN else Blocks.COBBLESTONE).defaultBlockState())
    }

    /** Only the fruit changes. Keep vine segments, the bush and the face holding each cocoa pod. */
    private fun picked(state: BlockState): BlockState? = when (state.block) {
        Blocks.SWEET_BERRY_BUSH -> if (state.getValue(SweetBerryBushBlock.AGE) == SweetBerryBushBlock.MAX_AGE)
            state.setValue(SweetBerryBushBlock.AGE, 1) else null
        Blocks.COCOA -> if (state.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE)
            state.setValue(CocoaBlock.AGE, 0) else null
        Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT -> if (CaveVines.hasGlowBerries(state))
            state.setValue(CaveVines.BERRIES, false) else null
        else -> null
    }

    private fun gustResult(state: BlockState): BlockState? = when (step.kind) {
        "shake" -> state.takeIf {
            it.block is LeavesBlock && BuiltInRegistries.BLOCK.getKey(it.block).namespace == "minecraft" &&
                !it.getValue(LeavesBlock.PERSISTENT) && it.getValue(LeavesBlock.DISTANCE) < 7
        }
        "sweep" -> when (state.block) {
            Blocks.SHORT_GRASS, Blocks.FERN, Blocks.COBWEB -> Blocks.AIR.defaultBlockState()
            else -> null
        }
        else -> picked(state)
    }

    private fun gust(): Int {
        val front = pos.relative(hit.direction)
        if (step.kind == "shake" && !world.getBlockState(front).isAir) return 0
        val plants = step.raw.getAsJsonArray("blocks").map { it.asString }
        val patch = area(pos) { at, state ->
            if (plants.none(state::matches) || gustResult(state) == null) return@area false
            val ray = clipBlock(owner, owner.eyePosition, Vec3.atCenterOf(at))
            ray.type == HitResult.Type.MISS || ray.blockPos == at
        }
        val drops = mutableListOf<ItemStack>()
        var count = 0
        for (at in patch.take(power.items)) {
            val old = world.getBlockState(at)
            val next = gustResult(old) ?: continue
            if (plants.none(old::matches) || !allowed(at, old) || world.getBlockState(at) != old) {
                if (at == pos) break
                continue
            }
            if (dry) return 1
            // Use the vanilla web loot table with a cutting tool so each web yields string.
            val tool = if (old.`is`(Blocks.COBWEB)) ItemStack(Items.WOODEN_SWORD) else ItemStack.EMPTY
            val found = Block.getDrops(old, world, at, null, partner, tool)
            // A pod needs one bean to regrow. Never spend a bean from another pod.
            if (old.`is`(Blocks.COCOA)) {
                val seed = found.firstOrNull { it.`is`(Items.COCOA_BEANS) } ?: continue
                seed.shrink(1)
            }
            if (step.kind == "shake") {
                // A shake rolls the leaf loot once without cutting the canopy.
                touched += Vec3.atCenterOf(at).relative(hit.direction, 0.55)
            } else {
                if (!setAllowed(at, next)) continue
                if (step.kind == "sweep") world.levelEvent(2001, at, Block.getId(old))
            }
            collect(drops, found)
            count++
        }
        if (step.kind == "shake" && count > 0) stirBugs()
        // Sweep the harvest to the exposed side so the partner can collect it in one trip.
        deliver(drops, if (world.getBlockState(front).isAir) front else pos)
        return count
    }

    private fun stirBugs() {
        val bugs = world.getEntitiesOfClass(PokemonEntity::class.java, AABB(pos).inflate(5.0)) {
            it !== partner && it.isAlive && it.pokemon.isWild() && it.ownerUUID == null &&
                !it.isBusy && !it.isBattling && !it.isEvolving && !it.isSleeping && it.beamMode == 0 &&
                !it.isPassenger && !it.isVehicle && !it.isNoAi && it.pokemon.types.any { type -> type.showdownId == "bug" } &&
                partner.hasLineOfSight(it) && protection.canActAt(world, owner, it.blockPosition(), mutatesBlock = false)
        }
        for (bug in bugs.sortedBy { it.distanceToSqr(hit.location) }.take(3)) {
            bug.lookControl.setLookAt(partner, 35f, 25f)
            bug.cry()
            touched += bug.position()
        }
    }

    private fun young(state: BlockState): BlockState? = when (val block = state.block) {
        is CropBlock -> if (block.isMaxAge(state)) block.getStateForAge(0) else null
        is NetherWartBlock -> if (state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE) block.defaultBlockState() else null
        else -> null
    }

    private fun harvest(): Int = each({ _, s -> young(s) != null }) { at, s ->
        if (tending && dry) return@each allowed(at)
        // One seed of the harvest goes back into the soil. Without one, the soil stays empty.
        val drops = Block.getDrops(s, world, at, null, partner, ItemStack.EMPTY)
        val seed = drops.firstOrNull { it.`is`(s.block.asItem()) }
        if (tending && seed == null) return@each false
        val next = if (seed != null) young(s)!! else Blocks.AIR.defaultBlockState()
        change(at, next).also { done ->
            madeItems = madeItems || done
            if (done && !dry) {
                seed?.shrink(1)
                drops.filterNot { it.isEmpty }.forEach { Block.popResource(world, at, it) }
                world.levelEvent(2001, at, Block.getId(s))
            }
        }
    }

    /**
     * A tree reaches far from its sapling and the game does not say where. Grow it, look at what changed, and put
     * everything back if one of those blocks is not the trainer's to change. Trees only replace blocks without data.
     */
    private fun guarded(at: BlockPos, growing: () -> Unit): Boolean {
        val plant = world.getBlockState(at)
        if (plant.block is CropBlock) { // Crops only change themselves.
            growing()
            return true
        }
        val minX = at.x - TREE_REACH
        val minY = at.y - 4
        val minZ = at.z - TREE_REACH
        val spanX = TREE_REACH * 2 + 1
        val spanY = TREE_HEIGHT + 5
        val spanZ = TREE_REACH * 2 + 1
        val before = arrayOfNulls<BlockState>(spanX * spanY * spanZ)
        val cursor = BlockPos.MutableBlockPos()
        var idx = 0
        for (x in minX until minX + spanX) {
            for (y in minY until minY + spanY) {
                for (z in minZ until minZ + spanZ) {
                    before[idx++] = world.getBlockState(cursor.set(x, y, z))
                }
            }
        }
        growing()
        var changed: MutableList<Pair<BlockPos, BlockState>>? = null
        idx = 0
        for (x in minX until minX + spanX) {
            for (y in minY until minY + spanY) {
                for (z in minZ until minZ + spanZ) {
                    val old = before[idx++]!!
                    if (world.getBlockState(cursor.set(x, y, z)) != old) {
                        (changed ?: mutableListOf<Pair<BlockPos, BlockState>>().also { changed = it })
                            .add(cursor.immutable() to old)
                    }
                }
            }
        }
        val diffs = changed ?: return true
        if (diffs.all { (here, old) -> here == at || allowed(here, old) }) return true
        for ((here, old) in diffs) world.setBlock(here, old, Block.UPDATE_CLIENTS or Block.UPDATE_KNOWN_SHAPE)
        return false
    }

    private fun grow(): Int {
        val plants = step.raw.getAsJsonArray("blocks").map { it.asString }
        val times = step.raw.get("times")?.asInt ?: 1
        fun grows(at: BlockPos, s: BlockState) =
            plants.any(s::matches) && (s.block as? BonemealableBlock)?.isValidBonemealTarget(world, at, s) == true
        return each(::grows) { at, first ->
            if (!allowed(at)) return@each false
            if (!dry && !guarded(at) {
                // A sapling needs two pushes to become a tree, and the last one can fail. Stops once it grew.
                repeat(times) {
                    val now = world.getBlockState(at)
                    if (now.block === first.block && grows(at, now)) {
                        (now.block as BonemealableBlock).performBonemeal(world, world.random, at, now)
                    }
                }
            }) return@each false
            if (!dry) touched += Vec3.atCenterOf(at)
            true
        }
    }

    /**
     * The logs of one tree, from the top down, so a partner without the strength for all of it leaves the lower trunk.
     * Leaves that grew by themselves tell a tree from a log house.
     */
    private fun fell(): Int {
        val log = step.raw.get("blocks").asString
        val leaf = step.raw.get("leaves").asString
        if (!world.getBlockState(pos).matches(log)) return 0
        val logs = linkedSetOf(pos.immutable())
        val queue = ArrayDeque(logs)
        var alive = false
        while (queue.isNotEmpty()) {
            val here = queue.removeFirst()
            for (next in BlockPos.betweenClosed(here.offset(-1, -1, -1), here.offset(1, 1, 1))) {
                if (next in logs || abs(next.x - pos.x) > TREE_REACH || abs(next.z - pos.z) > TREE_REACH || abs(next.y - pos.y) > TREE_HEIGHT) continue
                val state = world.getBlockState(next)
                if (state.matches(leaf) && !(state.hasProperty(BlockStateProperties.PERSISTENT) && state.getValue(BlockStateProperties.PERSISTENT))) alive = true
                if (!state.matches(log)) continue
                if (logs.size >= MAX_LOGS) return 0
                next.immutable().let { logs += it; queue += it }
            }
        }
        if (!alive) return 0
        val drops = mutableListOf<ItemStack>()
        var felled = 0
        for (at in logs.sortedByDescending { it.y }.take(power.items * 2)) {
            val old = world.getBlockState(at)
            val found = if (dry) emptyList() else Block.getDrops(old, world, at, null, partner, ItemStack.EMPTY)
            if (!change(at, Blocks.AIR.defaultBlockState())) continue
            felled++
            if (dry) return 1
            if (felled <= 24) world.levelEvent(2001, at, Block.getId(old))
            for (stack in found) {
                val same = drops.firstOrNull { ItemStack.isSameItemSameComponents(it, stack) && it.count + stack.count <= it.maxStackSize }
                if (same != null) same.grow(stack.count) else if (!stack.isEmpty) drops += stack.copy()
            }
        }
        // All of it lands where the partner stands to work, not up in the crown.
        val ground = if (world.getBlockState(pos).isAir) pos else pos.relative(hit.direction)
        drops.forEach { Block.popResource(world, ground, it) }
        madeItems = madeItems || drops.isNotEmpty()
        return felled
    }

    /**
     * Mines a connected vein of the aimed ore or a small patch of natural stone, respecting the partner's tool tier,
     * claims, unbreakable blocks, and containers (never breaks a block entity or any block touching one).
     */
    private fun mine(): Int {
        val ores = step.raw.getAsJsonArray("ores").map { it.asString }
        val stones = step.raw.getAsJsonArray("blocks").map { it.asString }
        val start = world.getBlockState(pos)
        if (start.isAir || start.getDestroySpeed(world, pos) < 0f || start.hasBlockEntity()) return 0
        val isOre = ores.any(start::matches)
        if (!isOre && stones.none(start::matches)) return 0
        val mining = MiningPower.of(
            types = partner.pokemon.types.map { it.showdownId },
            level = partner.pokemon.level,
            strength = maxOf(partner.pokemon.attack, partner.pokemon.specialAttack),
            radius = power.radius,
        )
        fun needed(s: BlockState) = MiningPower.requiredTier(
            needsStone = s.`is`(BlockTags.NEEDS_STONE_TOOL),
            needsIron = s.`is`(BlockTags.NEEDS_IRON_TOOL),
            needsDiamond = s.`is`(BlockTags.NEEDS_DIAMOND_TOOL),
        )
        if (needed(start) > mining.tier) {
            tooHard = true
            return 0
        }
        // Containers, and the frame of a Nether portal, which is obsidian that someone placed.
        fun holdsSomething(at: BlockPos) = Direction.entries.any {
            val next = at.relative(it)
            world.getBlockEntity(next) != null || world.getBlockState(next).`is`(Blocks.NETHER_PORTAL)
        }
        if (holdsSomething(pos)) return 0
        val targetBlock = start.block
        val vein = linkedSetOf(pos.immutable())
        val queue = ArrayDeque(vein)
        while (queue.isNotEmpty() && vein.size < mining.maxBlocks) {
            val here = queue.removeFirst()
            for (next in BlockPos.betweenClosed(here.offset(-1, -1, -1), here.offset(1, 1, 1))) {
                if (vein.size >= mining.maxBlocks) break
                if (next in vein || maxOf(abs(next.x - pos.x), abs(next.y - pos.y), abs(next.z - pos.z)) > mining.reach) continue
                val state = world.getBlockState(next)
                if (state.block !== targetBlock || state.hasBlockEntity() || state.getDestroySpeed(world, next) < 0f) continue
                if (needed(state) > mining.tier || holdsSomething(next)) continue
                // Most of a vein is buried, and mining the ore in front uncovers it. Plain stone only loses its surface.
                if (!open(next) && !(isOre && Direction.entries.any { next.relative(it) in vein })) continue
                next.immutable().let { vein += it; queue += it }
            }
        }
        val tool = toolFor(mining.tier)
        val drops = mutableListOf<ItemStack>()
        var mined = 0
        for (at in vein) {
            val old = world.getBlockState(at)
            val found = if (dry) emptyList() else Block.getDrops(old, world, at, null, partner, tool)
            if (!change(at, Blocks.AIR.defaultBlockState())) continue
            mined++
            if (dry) return 1
            if (mined <= 24) world.levelEvent(2001, at, Block.getId(old))
            collect(drops, found)
            if (isOre) experience(old, at, tool)
        }
        deliver(drops, if (world.getBlockState(pos).isAir) pos else pos.relative(hit.direction))
        return mined
    }

    /** The ore decides how much it gives. The orbs go to the trainer, who may be far from the vein. */
    private fun experience(ore: BlockState, at: BlockPos, tool: ItemStack) {
        val here = AABB(at).inflate(0.5)
        val before = world.getEntitiesOfClass(ExperienceOrb::class.java, here).toSet()
        ore.spawnAfterBreak(world, at, tool, true)
        for (orb in world.getEntitiesOfClass(ExperienceOrb::class.java, here)) {
            if (orb !in before) orb.moveTo(owner.x, owner.y + 0.3, owner.z)
        }
    }

    private fun collect(drops: MutableList<ItemStack>, found: List<ItemStack>) {
        for (stack in found) {
            val same = drops.firstOrNull { ItemStack.isSameItemSameComponents(it, stack) && it.count + stack.count <= it.maxStackSize }
            if (same != null) same.grow(stack.count) else if (!stack.isEmpty) drops += stack.copy()
        }
    }

    private fun deliver(drops: List<ItemStack>, ground: BlockPos) {
        drops.forEach { Block.popResource(world, ground, it) }
        madeItems = madeItems || drops.isNotEmpty()
    }

    /** The clicked face fixes the direction. Never skip a blocked column to cut into the rock behind it. */
    private fun tunnel(): Int {
        if (hit.direction.axis.isVertical || pos.y !in feetY..feetY + 1) return 0
        val stones = step.raw.getAsJsonArray("blocks").map { it.asString }
        if (stones.none(world.getBlockState(pos)::matches)) return 0
        tunnelTarget = true
        val mouth = if (pos.y == feetY) pos else pos.below()
        val depth = (step.raw.get("depth")?.asInt ?: 5).coerceIn(1, 2 + power.radius)
        val drops = mutableListOf<ItemStack>()
        val tool = toolFor(1)
        var removed = 0
        cut@ for (distance in 0 until depth) {
            val feet = mouth.relative(hit.direction.opposite, distance)
            val floor = feet.below()
            if (!world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP)) break
            val pair = listOf(feet, feet.above()).associateWith { world.getBlockState(it) }
            for ((at, old) in pair) {
                if (!world.getBlockState(at.relative(hit.direction)).isAir) break@cut
                if (stones.none(old::matches) || old.hasBlockEntity() || old.getDestroySpeed(world, at) < 0 ||
                    !tool.isCorrectToolForDrops(old) || !safeToExpose(at)) break@cut
            }
            // Ask both claims first. A listener may have changed the world while deciding.
            if (!pair.keys.all { allowed(it) } || pair.any { (at, old) -> world.getBlockState(at) != old }) break
            if (dry) return 2
            for ((at, old) in pair) {
                if (world.getBlockState(at) != old || !setAllowed(at, Blocks.AIR.defaultBlockState())) break@cut
                collect(drops, Block.getDrops(old, world, at, null, partner, tool))
                world.levelEvent(2001, at, Block.getId(old))
                removed++
            }
        }
        // A broad partner may not fit through the opening. Keep the stack within sight on this side.
        val outside = mouth.relative(hit.direction)
        val ground = outside.below()
        deliver(drops, if (world.getBlockState(ground).isFaceSturdy(world, ground, Direction.UP)) outside else mouth)
        return removed
    }

    /** Leave liquids sealed, gravity blocks supported and fragile neighbors (torches, wiring) attached. */
    private fun safeToExpose(at: BlockPos) = Direction.entries.all { side ->
        val next = at.relative(side)
        val state = world.getBlockState(next)
        state.isAir || (state.fluidState.isEmpty && !state.hasBlockEntity() &&
            !(side == Direction.UP && state.block is FallingBlock) && state.isFaceSturdy(world, next, side.opposite))
    }

    private fun toolFor(tier: Int): ItemStack = ItemStack(
        when {
            tier >= 3 -> Items.DIAMOND_PICKAXE
            tier == 2 -> Items.IRON_PICKAXE
            tier == 1 -> Items.STONE_PICKAXE
            else -> Items.WOODEN_PICKAXE
        },
    )

    private fun vine(): Int {
        if (hit.direction.axis.isVertical || !world.getBlockState(pos).isFaceSturdy(world, pos, hit.direction)) return 0
        val vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(hit.direction.opposite), true)
        val top = pos.relative(hit.direction)
        var grown = 0
        for (down in 0..power.radius) {
            val at = top.below(down)
            // Only the first vine exists while checking, so the ones hanging from it are counted on contact.
            if (!world.getBlockState(at).isAir || (!dry || down == 0) && !vine.canSurvive(world, at) || !change(at, vine)) break
            grown++
        }
        return grown
    }

    private fun strike(): Int {
        val state = world.getBlockState(pos)
        val rod = state.block as? LightningRodBlock ?: return 0
        if (!allowed(pos)) return 0
        if (!dry) {
            rod.onLightningStrike(state, world, pos)
            // Only light and thunder. Just above the rod, it does not touch the blocks around it either.
            EntityType.LIGHTNING_BOLT.create(world)?.let { bolt ->
                bolt.moveTo(pos.x + 0.5, pos.y + 1.01, pos.z + 0.5)
                bolt.setVisualOnly(true)
                world.addFreshEntity(bolt)
            }
            touched += Vec3.atCenterOf(pos)
        }
        return 1
    }

    private fun toggleBulb(): Int {
        val state = world.getBlockState(pos)
        if (state.block !is CopperBulbBlock) return 0
        return if (change(pos, state.cycle(CopperBulbBlock.LIT))) 1 else 0
    }

    private fun scrape(): Int = each({ _, s -> WeatheringCopper.getPrevious(s).isPresent }) { at, s ->
        change(at, WeatheringCopper.getPrevious(s).get())
    }

    // ---- items on the ground ----

    private fun drops(wanted: (ItemStack) -> Boolean): List<ItemEntity> {
        val point = hit.location
        return world.getEntitiesOfClass(ItemEntity::class.java, AABB(point, point).inflate(ITEM_RANGE)) { item ->
            item.isAlive && !item.item.isEmpty && item.distanceToSqr(point) <= ITEM_RANGE * ITEM_RANGE &&
                !(item as CarriedDrop).companionsCarried() && wanted(item.item) &&
                clipBlock(partner, partner.eyePosition, item.boundingBox.center).type == HitResult.Type.MISS
        }.filter { item ->
            (item as CarriedDrop).companionsAllows(owner.uuid).also { if (!it) denied = true }
        }.sortedBy { it.distanceToSqr(point) }
    }

    /**
     * Turns up to [limit] of the items into [result], [per] old ones for each new one. What does not fit in the
     * limit stays as it was, in the same entity.
     */
    private fun turn(limit: Int, per: Int, result: (ItemStack) -> ItemStack?): Int {
        var left = limit
        var made = 0
        val cache = java.util.IdentityHashMap<ItemStack, ItemStack>()
        for (item in drops { it.count >= per && result(it)?.also { res -> cache[it] = res } != null }) {
            val stack = item.item
            val uses = minOf(left, stack.count) / per
            if (uses == 0) continue
            if (!mayWork(item.blockPosition())) continue
            left -= uses * per
            made += uses
            madeItems = true
            if (dry) continue
            val one = cache[stack] ?: continue
            touched += item.position()
            val reserved = !(item as CarriedDrop).companionsAllows(Util.NIL_UUID)
            val rest = stack.copyWithCount(stack.count - uses * per)
            if (rest.isEmpty) item.discard() else item.item = rest
            var count = uses * one.count
            while (count > 0) {
                val new = ItemEntity(world, item.x, item.y, item.z, one.copyWithCount(minOf(count, one.maxStackSize)), 0.0, 0.12, 0.0)
                count -= new.item.count
                new.setDefaultPickUpDelay()
                if (reserved) new.setTarget(owner.uuid)
                world.addFreshEntity(new)
            }
        }
        return made
    }

    class Supply(val item: ItemEntity, val center: Vec3, val furnace: BlockEntity?) {
        val start = item.blockPosition()
        val stack = item.item.copy()
        val input = (furnace as? FurnaceBlockEntity)?.getItem(0)?.copy()
    }

    private fun recipe(stack: ItemStack): ItemStack? {
        val input = SingleRecipeInput(stack.copyWithCount(1))
        return world.recipeManager.getRecipeFor(RecipeType.SMELTING, input, world).orElse(null)
            ?.value()?.assemble(input, world.registryAccess())?.takeUnless { it.isEmpty }
    }

    private fun smelt(): Int {
        // An aimed order sweeps. Autonomous work binds exactly one trainer throw through contact.
        val job = supply ?: return turn(power.items, per = 1, result = ::recipe)
        val item = job.item
        if (!Helping.eligible(owner, job.center, item) || item.blockPosition() != job.start ||
            !ItemStack.matches(job.stack, item.item) || !allowed(job.start) ||
            clipBlock(partner, partner.eyePosition, item.boundingBox.center).type != HitResult.Type.MISS) return 0
        val stack = item.item
        if (Helping.fuel(stack)) {
            val furnace = job.furnace as? FurnaceBlockEntity ?: return 0
            if (!allowed(pos) || world.getBlockEntity(pos) !== furnace || !furnace.canOpen(owner) ||
                !world.getBlockState(pos).`is`(Blocks.FURNACE) || world.getBlockState(pos).getValue(BlockStateProperties.LIT) ||
                !furnace.getItem(1).isEmpty || !furnace.canPlaceItem(1, stack)) return 0
            val input = furnace.getItem(0)
            if (input.isEmpty || !ItemStack.matches(input, job.input ?: return 0)) return 0
            val result = recipe(input) ?: return 0
            val out = furnace.getItem(2)
            if (!out.isEmpty && (!ItemStack.isSameItemSameComponents(out, result) ||
                    out.count + result.count > out.maxStackSize)) return 0
            if (dry) return 1
            furnace.setItem(1, stack.copyWithCount(1))
            furnace.setChanged()
            if (stack.count == 1) item.discard() else item.item = stack.copyWithCount(stack.count - 1)
            Helping.used(item)
            touched += hit.location
            return 1
        }
        val result = recipe(stack) ?: return 0
        if (result.count != 1 || !result.has(net.minecraft.core.component.DataComponents.FOOD)) return 0
        val count = minOf(power.items, stack.count, result.maxStackSize)
        if (dry) return count
        val cooked = result.copyWithCount(count)
        if (count == stack.count) item.item = cooked
        else {
            val portion = ItemEntity(world, item.x, item.y, item.z, cooked, 0.0, 0.1, 0.0)
            portion.setTarget(owner.uuid)
            portion.setDefaultPickUpDelay()
            if (!world.addFreshEntity(portion)) return 0
            item.item = stack.copyWithCount(stack.count - count)
        }
        Helping.used(item)
        madeItems = true
        touched += item.position()
        return count
    }

    private fun convert(): Int {
        val from = step.raw.get("from").asString
        val to = stack(step.raw.get("to"))
        val limit = minOf(power.items, step.raw.get("limit")?.asInt ?: Int.MAX_VALUE)
        // Items with their own name or contents are never raw material.
        return turn(limit, step.raw.get("per")?.asInt ?: 1) { old -> to.takeIf { old.matches(from) && old.componentsPatch.isEmpty } }
    }

    private fun stack(json: JsonElement): ItemStack {
        if (json.isJsonPrimitive) return ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(json.asString)))
        return ItemStack.CODEC.parse(world.registryAccess().createSerializationContext(JsonOps.INSTANCE), json).orThrow
    }

    // ---- what the player notices ----

    private fun show() {
        if (type.name in setOf("chop", "mine", "water")) WorkSounds.play(partner)
        val particle = BuiltInRegistries.PARTICLE_TYPE.get(ResourceLocation.parse(type.particle)) as? SimpleParticleType
        if (particle != null) for (at in touched.distinct().take(96)) {
            world.sendParticles(particle, at.x, at.y + 0.35, at.z, 8, 0.32, 0.25, 0.32, 0.02)
        }
        BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(type.sound))?.let { sound ->
            world.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8f, 0.9f + world.random.nextFloat() * 0.2f)
        }
    }

    companion object {
        const val ITEM_RANGE = 2.5
        val kinds = setOf(
            "light", "douse", "smelt", "convert", "replace", "fill_cauldron", "hydrate", "cool_lava",
            "harvest", "pick", "shake", "sweep", "grow", "vine", "strike", "toggle_bulb", "scrape", "fell", "mine", "tunnel",
        )
    }
}
