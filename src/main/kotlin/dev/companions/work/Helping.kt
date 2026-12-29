package dev.companions.work

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.CarriedDrop
import dev.companions.Gather
import dev.companions.PartnerOrder
import dev.companions.RangePolicy
import java.util.WeakHashMap
import kotlin.math.abs
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3

/** A fixed patch, not a moving search around the trainer. The normal order maps own each leg. */
internal class Helping(
    val owner: ServerPlayer,
    val actor: PokemonEntity,
    val center: Vec3 = owner.position(),
    val farm: Farmhand? = null,
    val role: FarmRole? = null,
) {
    var team: FarmTeam? = null
    private val world = owner.serverLevel()
    private var next = world.gameTime + 6 + (actor.id and 15)
    private val retry = mutableMapOf<BlockPos, Long>()

    fun valid(): Boolean {
        val maxOwner = if (farm != null) Farmhand.OWNER_RANGE else 12.0
        return (owner.level() === world && owner.position().distanceTo(center) <= maxOwner &&
            actor.distanceTo(owner) <= RangePolicy.PARTNER_CONTROL_RANGE &&
            FieldSwitch.isOn(owner) && FieldSwitch.allowed(owner) && PartnerOrder.ready(owner, actor))
            .also { if (it) FieldSwitch.helping(owner.uuid, actor.pokemon.uuid) }
    }

    fun stop() {
        team?.releasePartner(actor.pokemon.uuid)
        farm?.stop()
    }

    fun rest(now: Long) { next = now + 20 }

    fun due(now: Long): Boolean {
        if (now < next) return false
        next = now + 40
        return true
    }

    fun trip(now: Long): Trip? {
        val types = actor.pokemon.types.map { it.showdownId }
        retry.entries.removeIf { it.value <= now }
        if (farm == null && "fire" in types) {
            val supplies = Scout.supplies(owner, actor, center)
            for (item in supplies) {
                val at = item.blockPosition()
                if (at in retry || fuel(item.item)) continue
                val job = FieldPlan.fire(owner, actor, at, item, center) ?: continue
                retry[at] = now + 100
                return Trip.plan(owner, Gather.STONE, job)
            }
            val coal = supplies.firstOrNull { fuel(it.item) }
            val trace = java.lang.Boolean.getBoolean("companions.trace")
            if (coal != null) {
                val furnaces = Scout.furnaces(owner, BlockPos.containing(center))
                if (trace) dev.companions.LOG.info("FieldLab furnace scan actor={} center={} coal={}@({},{},{}) count={} furnaces={}",
                    actor.pokemon.species.name, BlockPos.containing(center), coal.item.item, coal.blockX, coal.blockY, coal.blockZ, coal.item.count, furnaces)
                for (at in furnaces) {
                    if (at in retry) {
                        if (trace) dev.companions.LOG.info("FieldLab furnace skip={} reason=retry until={}", at, retry[at])
                        continue
                    }
                    val job = FieldPlan.fire(owner, actor, at, coal, center) ?: run {
                        if (trace) dev.companions.LOG.info("FieldLab furnace skip={} reason=plan_null", at)
                        continue
                    }
                    retry[at] = now + 100
                    if (trace) dev.companions.LOG.info("FieldLab furnace pick={} now={} retryUntil={}", at, now, retry[at])
                    return Trip.plan(owner, Gather.STONE, job)
                }
            } else if (trace) {
                dev.companions.LOG.info("FieldLab furnace scan actor={} center={} coal=none supplies={}",
                    actor.pokemon.species.name, BlockPos.containing(center), supplies.size)
            }
        }
        val wantWater = "water" in types && (role == null || role == FarmRole.WATER)
        val wantGrass = ("grass" in types || FarmScythePolicy.isBladeActor(actor)) && (role == null || role == FarmRole.HARVEST)
        for ((at, kind) in Scout.garden(owner, BlockPos.containing(center), wantWater, wantGrass)) {
            if (at in retry) continue
            val t = team
            if (t != null && !t.canClaimBlock(actor.pokemon.uuid, at)) continue
            val job = FieldPlan.tend(owner, actor, at, kind) ?: continue
            if (t != null && !t.claimBlock(actor.pokemon.uuid, at)) continue
            // Back off a vetoed or unreachable tile, allowing other crops to get a turn.
            retry[at] = now + 400
            // Same travel mode as an aimed field order. Only the already selected job can run.
            return Trip.plan(owner, Gather.STONE, job)
        }
        return null
    }

    companion object {
        // Vanilla can merge nearby throws regardless of who threw them. Never transform a mixed stack.
        private class Throw(val from: Vec3, var stack: ItemStack)
        private val originals = WeakHashMap<ItemEntity, Throw>()

        fun fuel(stack: ItemStack) = stack.`is`(Items.COAL) || stack.`is`(Items.CHARCOAL)

        private val food = setOf(Items.BEEF, Items.CHICKEN, Items.PORKCHOP, Items.RABBIT, Items.MUTTON,
            Items.COD, Items.SALMON, Items.POTATO, Items.KELP)

        fun ingredient(stack: ItemStack) = fuel(stack) || stack.item in food

        fun trackDrops() {
            ServerEntityEvents.ENTITY_LOAD.register { entity, _ ->
                if (entity is ItemEntity && entity.age == 0 && ingredient(entity.item) && entity.owner is ServerPlayer &&
                    ItemStack.isSameItemSameComponents(entity.item, entity.item.item.defaultInstance)) {
                    originals[entity] = Throw(entity.position(), entity.item.copy())
                }
            }
        }

        fun eligible(owner: ServerPlayer, center: Vec3, item: ItemEntity): Boolean {
            val original = originals[item] ?: return false
            fun inside(point: Vec3) = abs(point.x - center.x) <= 6 && abs(point.z - center.z) <= 6 &&
                abs(point.y - center.y) <= 2.5
            val lease = item as CarriedDrop
            return item.isAlive && item.level() === owner.level() && item.owner === owner &&
                item.onGround() && !item.isPassenger && !item.hasPickUpDelay() && item.age >= 12 &&
                !lease.companionsCarried() && lease.companionsAllows(owner.uuid) &&
                inside(original.from) && inside(item.position()) && ItemStack.matches(original.stack, item.item)
        }

        fun used(item: ItemEntity) {
            if (item.isRemoved || !ingredient(item.item)) originals.remove(item) else originals[item]?.stack = item.item.copy()
        }
    }
}
