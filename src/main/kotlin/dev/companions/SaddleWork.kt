package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.action.MoveCatalog
import dev.companions.action.MoveSpec
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3

/**
 * Work and combat orders issued while riding a partner Pokémon.
 *
 * Pressing G from the saddle aims ahead from the rider's eyes and commands the mount directly:
 * ram or breathe fire at a hostile monster, or cut, mine, or perform elemental field work on
 * what is ahead (behind the two field-work switches and ProtectionHook).
 */
object SaddleWork {
    /** Ranged fire/breath moves favored when breathing fire from the saddle. */
    val FIRE_BREATH_MOVES: List<String> = listOf(
        "flamethrower",
        "fireblast",
        "heatwave",
        "incinerate",
        "ember",
        "dragonbreath",
        "overheat",
        "mysticalfire",
    )

    /** Physical ram/charge moves favored when ramming from the saddle. */
    val RAM_MOVES: List<String> = listOf(
        "takedown",
        "doubleedge",
        "bodyslam",
        "flareblitz",
        "wildcharge",
        "ironhead",
        "headbutt",
        "hornattack",
        "stomp",
        "flamecharge",
        "flamewheel",
        "quickattack",
        "tackle",
        "bulldoze",
        "gigaimpact",
        "crunch",
        "aerialace",
    )

    private val ramSet = RAM_MOVES.toSet()
    internal var primaryHandler: ((ServerPlayer) -> Int)? = null

    /**
     * Safe rider eye position. Cobblemon's riding mixin can return (0, 0, 0) from [ServerPlayer.getEyePosition]
     * on the server; computing directly from `position() + eyeHeight` avoids raycasting from world origin.
     */
    fun eyePosition(p: ServerPlayer): Vec3 {
        val pos = p.position()
        val raw = p.eyePosition
        return if (p.vehicle is PokemonEntity || raw.distanceToSqr(pos) > 16.0) {
            Vec3(pos.x, pos.y + p.eyeHeight.toDouble(), pos.z)
        } else {
            raw
        }
    }

    /** True when [p] is currently riding [mount] (even while an action animation is still finishing). */
    fun isRiding(p: ServerPlayer, mount: PokemonEntity): Boolean = p.vehicle === mount

    /** Invokes the primary saddle order handler for [p] (same path as pressing G while riding). */
    fun triggerPrimary(p: ServerPlayer): Int = primaryHandler?.invoke(p) ?: 0

    /** Returns the partner Pokémon [p] is currently riding if it belongs to [p] and is ready to act. */
    fun mountedPartner(p: ServerPlayer): PokemonEntity? {
        val mount = p.vehicle as? PokemonEntity ?: return null
        val mon = mount.pokemon
        if (!mount.isAlive || mount.isRemoved || mount.level() !== p.level()) return null
        if (mon.getOwnerUUID() != p.uuid || mon.entity !== mount) return null
        if (mount.isBusy || mount.isBattling || mount.isEvolving || mon.isFainted() ||
            mount.beamMode != 0 || mount.isSleeping
        ) return null
        return mount
    }

    /** True when [moveId] is a ramming or charging physical strike. */
    fun isRamMove(moveId: String): Boolean = moveId in ramSet

    /**
     * Pure rule choosing the best move from [knownMoves] for a saddle order.
     * - Against a hostile monster: prefer a ram move, then a fire-breath move, then any field-effect move.
     * - Without a monster (aiming ahead with field work off): prefer fire breath, then ram, then any field-effect move.
     */
    fun chooseSaddleMove(knownMoves: List<String>, hasHostileMob: Boolean): String? {
        val known = knownMoves.map { it.lowercase() }
        val knownSet = known.toSet()
        val ordered = if (hasHostileMob) {
            RAM_MOVES + FIRE_BREATH_MOVES
        } else {
            FIRE_BREATH_MOVES + RAM_MOVES
        }
        for (candidate in ordered) {
            if (candidate in knownSet && isCastable(candidate)) return candidate
        }
        return known.firstOrNull(::isCastable)
    }

    private fun isCastable(moveId: String): Boolean =
        moveId == MoveCatalog.FLAMETHROWER.id ||
            moveId == MoveCatalog.SOLAR_BEAM.id ||
            MoveCatalog.get(moveId)?.officialEffect == true

    /** Gives the mount a short, safe horizontal forward lunge and cry when ramming from the saddle. */
    fun lungeIfRam(mount: PokemonEntity, spec: MoveSpec, target: Vec3) {
        if (!isRamMove(spec.id)) return
        val horiz = Vec3(target.x - mount.x, 0.0, target.z - mount.z)
        if (horiz.lengthSqr() > 1e-4) {
            val impulse = horiz.normalize().scale(0.55)
            mount.deltaMovement = Vec3(impulse.x, mount.deltaMovement.y, impulse.z)
            mount.hurtMarked = true
        }
        mount.cry()
    }
}
