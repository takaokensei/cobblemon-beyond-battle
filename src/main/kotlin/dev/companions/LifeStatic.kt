package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

internal object StaticSparkPolicy {
    private const val MIN_COOLDOWN = 400L
    private const val COOLDOWN_SPREAD = 500L

    fun shouldSpark(
        electric: Boolean,
        dry: Boolean,
        ready: Boolean,
        hasConductor: Boolean,
        now: Long,
        nextAt: Long,
    ) = electric && dry && ready && hasConductor && now >= nextAt

    fun nextAt(now: Long, variation: Int) = now + MIN_COOLDOWN + variation.coerceIn(0, COOLDOWN_SPREAD.toInt())
}

/** A nearby ready Electric partner shares a small static spark with a conductor. */
internal object LifeStatic {
    private val nextAt = WeakHashMap<PokemonEntity, Long>()

    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            for (trainer in server.playerList.players) {
                if ((server.overworld().gameTime + trainer.id) % 10L != 0L) continue
                val level = trainer.serverLevel()
                for (pokemon in Cobblemon.storage.getParty(trainer)) {
                    val actor = pokemon.entity ?: continue
                    if (actor.level() !== level) continue
                    val conductor = adjacentConductor(level, actor.blockPosition()) ?: continue
                    val electric = actor.pokemon.types.any { it.showdownId == "electric" }
                    val ready = PartnerOrder.ready(trainer, actor) && !Turn.ordered(actor)
                    val now = level.gameTime
                    if (!StaticSparkPolicy.shouldSpark(
                            electric = electric,
                            dry = !level.isRainingAt(actor.blockPosition()),
                            ready = ready,
                            hasConductor = true,
                            now = now,
                            nextAt = nextAt[actor] ?: 0L,
                        ) || !Turn.take(actor, 18, "static")
                    ) continue

                    nextAt[actor] = StaticSparkPolicy.nextAt(now, actor.random.nextInt(501))
                    spark(level, trainer, actor, conductor)
                }
            }
        }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is PokemonEntity) nextAt.remove(entity)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register { nextAt.clear() }
    }

    fun coolingDown(actor: PokemonEntity) = (nextAt[actor] ?: 0L) > actor.level().gameTime

    private fun adjacentConductor(level: ServerLevel, origin: BlockPos): BlockPos? =
        Direction.values().asSequence().map { origin.relative(it) }
            .firstOrNull { isConductor(level.getBlockState(it)) }

    private fun isConductor(state: BlockState) =
        state.`is`(Blocks.LIGHTNING_ROD) || state.`is`(Blocks.IRON_BLOCK) || state.soundType == SoundType.COPPER

    private fun spark(level: ServerLevel, trainer: ServerPlayer, actor: PokemonEntity, block: BlockPos) {
        val end = Vec3.atCenterOf(block)
        actor.lookControl.setLookAt(end.x, end.y, end.z, 22f, 18f)
        val start = actor.eyePosition
        for (step in 0..5) {
            val point = start.lerp(end, step / 5.0)
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                point.x, point.y, point.z, 1, 0.025, 0.025, 0.025, 0.015)
        }
    }
}
