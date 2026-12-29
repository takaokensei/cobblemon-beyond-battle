package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.Gather
import dev.companions.RangePolicy
import dev.companions.ServerSettings
import dev.companions.action.MoveCatalog
import dev.companions.action.MoveSpec
import dev.companions.action.ProtectionHook
import dev.companions.action.VanillaProtectionHook
import dev.companions.clipBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.CampfireBlock
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/** Who does what with the thing the trainer is looking at. */
sealed interface FieldPlan {
    class Ready(val partner: PokemonEntity, val work: FieldWork, val spec: MoveSpec) : FieldPlan

    /** [at] is where the partner looks while it shakes its head. */
    class Refused(val key: String, val at: Vec3? = null) : FieldPlan

    companion object {
        /** Every partner knows these two, whatever its type. */
        private const val CHOP = "chop"
        private const val MINE = "mine"

        internal fun fire(p: ServerPlayer, actor: PokemonEntity, at: BlockPos, item: ItemEntity, center: Vec3): Ready? {
            if (!ServerSettings.isWorkTypeAllowed("fire")) return null
            val type = typesOf(actor).firstOrNull { it.name == "fire" } ?: return null
            val smelt = type.steps.firstOrNull { it.kind == "smelt" } ?: return null
            val spec = MoveCatalog.get(type.move) ?: return null
            val fuel = Helping.fuel(item.item)
            val step = if (fuel) FieldStep("smelt", smelt.raw.deepCopy().apply { addProperty("says", "fuel") }) else smelt
            val hit = if (fuel) {
                clipBlock(actor, actor.eyePosition, Vec3.atCenterOf(at)).takeIf { it.blockPos == at } ?: run {
                    if (java.lang.Boolean.getBoolean("companions.trace")) {
                        dev.companions.LOG.info("FieldLab furnace reject={} reason=los_miss eye={}", at, actor.eyePosition)
                    }
                    return null
                }
            } else {
                // The session probes slightly beyond contact. A floor hit would block its view of the food.
                BlockHitResult(item.boundingBox.center, Direction.UP, at, false)
            }
            val work = FieldWork(p, actor, type, step, hit, powerOf(actor, type), VanillaProtectionHook,
                supply = FieldWork.Supply(item, center, if (fuel) p.serverLevel().getBlockEntity(at) else null))
            val count = work.check()
            if (count <= 0 && fuel && java.lang.Boolean.getBoolean("companions.trace")) {
                dev.companions.LOG.info("FieldLab furnace reject={} reason=check_zero count={}", at, count)
            }
            return if (count > 0) Ready(actor, work, spec.copy(cooldownTicks = work.cooldown)) else null
        }

        /** Automatic work can never fall through to chopping, mining or a conversion. */
        internal fun tend(p: ServerPlayer, actor: PokemonEntity, at: BlockPos, kind: String): Ready? {
            val typeName = if (kind == "hydrate") "water" else "grass"
            if (!ServerSettings.isWorkTypeAllowed(typeName)) return null
            val type = typesOf(actor).firstOrNull { it.name == typeName } ?: return null
            val step = type.steps.firstOrNull { it.kind == kind } ?: return null
            val spec = MoveCatalog.get(type.move) ?: return null
            // Limit a helper to one visible plant. Never spread outside the assigned patch.
            val single = FieldStep(kind, step.raw.deepCopy().apply { addProperty("spread", false) })
            val hit = Scout.face(at, if (kind == "hydrate") Direction.DOWN else Direction.UP)
            val work = FieldWork(p, actor, type, single, hit, powerOf(actor, type), VanillaProtectionHook, tending = true)
            return if (work.check() > 0) Ready(actor, work, spec.copy(cooldownTicks = work.cooldown)) else null
        }

        /** With [wood], only trees count. */
        fun make(p: ServerPlayer, team: List<PokemonEntity>, wood: Boolean = false): FieldPlan = make(p, team, if (wood) Gather.WOOD else null)

        /** With [want], only that resource counts. */
        fun make(p: ServerPlayer, team: List<PokemonEntity>, want: Gather?, skip: List<BlockPos> = emptyList()): FieldPlan {
            val aimed = aim(p)
            val wood = want == Gather.WOOD
            // The crosshair decides. Without the wanted thing there, the partner looks around by itself.
            var scouted = false
            val targets = if (want == null) aimed
            else aimed.filter { Scout.matches(want, p.level().getBlockState(it.blockPos)) }.ifEmpty { scouted = true; Scout.find(p, want, skip) }
            if (targets.isEmpty()) return Refused(if (wood) "no_tree" else if (want != null) "none_near" else "aim")
            var denied = false
            var disallowed = false
            var tooHard = false
            var known = false
            for (actor in team) {
                for (type in if (want != null) listOfNotNull(FieldRecipes.types[if (wood) CHOP else MINE]) else typesOf(actor)) {
                    known = true
                    val spec = MoveCatalog.get(type.move) ?: continue
                    val power = powerOf(actor, type)
                    // What lies in a pit is easy to fly to and hard to walk to.
                    val order = if (want == null || actor.canFly()) targets else targets.sortedBy { Scout.inPit(p.serverLevel(), it.blockPos) }
                    for (hit in order) for (step in type.steps) {
                        val access = if (type.name == "normal") {
                            if (!CampfireBlock.isLitCampfire(p.level().getBlockState(hit.blockPos))) continue
                            if (power.radius < (step.raw.get("min_tier")?.asInt ?: 0)) continue
                            campfireAccess(hit.blockPos)
                        } else VanillaProtectionHook
                        val work = FieldWork(p, actor, type, step, hit, power, access)
                        if (work.check() > 0 && (!scouted || Trip.placeNear(p.serverLevel(), actor, hit, spec) != null)) {
                            if (!ServerSettings.isWorkTypeAllowed(type.name)) {
                                disallowed = true
                                continue
                            }
                            return Ready(actor, work, spec.copy(cooldownTicks = work.cooldown))
                        }
                        if (work.tunnelTarget) return Refused(if (work.denied) "protected" else "tunnel_blocked", hit.location)
                        denied = denied || work.denied
                        tooHard = tooHard || work.tooHard
                    }
                }
            }
            return Refused(
                if (disallowed) "not_allowed" else if (denied) "protected" else if (tooHard) "too_hard" else if (wood) "no_tree" else if (known) "nothing" else "no_type",
                targets.first().location,
            )
        }

        // Conversions check access to each ingredient again at contact, after the walk and wind-up.
        // An extinguished or removed campfire must leave the entire stack alone.
        private fun campfireAccess(hearth: BlockPos) = ProtectionHook { world, owner, drop, mutates ->
            CampfireBlock.isLitCampfire(world.getBlockState(hearth)) &&
                VanillaProtectionHook.canActAt(world, owner, hearth, true) &&
                !owner.blockActionRestricted(world, hearth, owner.gameMode.gameModeForPlayer) &&
                VanillaProtectionHook.canActAt(world, owner, drop, mutates)
        }

        /** What the crosshair touches: the surface of water or lava first, then the block behind it. */
        private fun aim(p: ServerPlayer): List<BlockHitResult> {
            val from = dev.companions.SaddleWork.eyePosition(p)
            val to = from.add(p.lookAngle.scale(RangePolicy.TRAINER_AIM_RANGE))
            return listOf(ClipContext.Fluid.ANY, ClipContext.Fluid.NONE)
                .map { p.level().clip(ClipContext(from, to, ClipContext.Block.OUTLINE, it, p)) }
                .filter { it.type == HitResult.Type.BLOCK }
                .distinctBy { it.blockPos }
        }

        private fun boosted(actor: PokemonEntity, type: FieldType): Boolean {
            val held = actor.pokemon.heldItem()
            return !held.isEmpty && BuiltInRegistries.ITEM.getKey(held.item).toString() in type.boosts
        }

        /** The type of the held item goes first. The other types still get their turn, so a dual type is never stuck. */
        private fun typesOf(actor: PokemonEntity): List<FieldType> =
            actor.pokemon.types.mapNotNull { FieldRecipes.types[it.showdownId] }.sortedByDescending { boosted(actor, it) } +
                listOfNotNull(FieldRecipes.types[CHOP], FieldRecipes.types[MINE])

        private fun powerOf(actor: PokemonEntity, type: FieldType) = actor.pokemon.let {
            FieldPower.of(it.attack, it.specialAttack, it.speed, boosted(actor, type))
        }
    }
}
