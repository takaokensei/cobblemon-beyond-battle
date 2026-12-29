package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import java.util.WeakHashMap

/** A few fading surface flecks mark the steps of larger partners on soft ground. */
object PartnerFootprints {
    private const val TICK_INTERVAL = 4L
    private const val HEAVY_WIDTH = 0.95

    private data class Trail(var x: Double, var z: Double, var lastStep: Int)
    private val trails = WeakHashMap<PokemonEntity, Trail>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerLifecycleEvents.SERVER_STOPPED.register { trails.clear() }
    }

    private fun tick(server: MinecraftServer) {
        if (server.overworld().gameTime % TICK_INTERVAL != 0L) return
        for (trainer in server.playerList.players) {
            for (pokemon in Cobblemon.storage.getParty(trainer)) {
                val actor = pokemon.entity ?: continue
                if (actor.ownerUUID != trainer.uuid || actor.level() !== trainer.level() ||
                    !actor.isAlive || actor.isRemoved || actor.isBattling || actor.isSleeping
                ) {
                    trails.remove(actor)
                    continue
                }
                leaveStep(actor)
            }
        }
    }

    private fun leaveStep(actor: PokemonEntity) {
        val level = actor.serverLevel()
        val surface = FootprintRules.surface(level.getBlockState(actor.blockPosition().below()).block) ?: run {
            trails.remove(actor)
            return
        }
        if (!actor.onGround() || actor.bbWidth.toDouble() < HEAVY_WIDTH) {
            trails.remove(actor)
            return
        }

        val now = actor.tickCount
        val old = trails[actor]
        if (old == null) {
            trails[actor] = Trail(actor.x, actor.z, now)
            return
        }
        val dx = actor.x - old.x
        val dz = actor.z - old.z
        if (!FootprintRules.shouldLeave(actor.bbWidth.toDouble(), actor.onGround(), dx * dx + dz * dz, now - old.lastStep)) return

        val flecks = BlockParticleOption(ParticleTypes.BLOCK, surface)
        level.sendParticles(flecks, actor.x, actor.boundingBox.minY + 0.025, actor.z,
            4, 0.12, 0.012, 0.12, 0.008)
        old.x = actor.x
        old.z = actor.z
        old.lastStep = now
    }
}

/** Small pure rules so surface choice and step spacing can be tested without a running world. */
object FootprintRules {
    @JvmStatic
    fun surface(block: Block): BlockState? = when (block) {
        Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW,
        Blocks.SAND, Blocks.RED_SAND, Blocks.MUD -> block.defaultBlockState()
        else -> null
    }

    @JvmStatic
    fun shouldLeave(width: Double, onGround: Boolean, movedSquared: Double, ticksSinceLastStep: Int): Boolean =
        width >= 0.95 && onGround && movedSquared >= 0.20 && ticksSinceLastStep >= 5
}
