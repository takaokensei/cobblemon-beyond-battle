package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.api.EnvType
import net.fabricmc.api.Environment
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.tags.BlockTags
import org.slf4j.LoggerFactory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Local ground and leaf response to a large owned flyer landing. No blocks are changed. */
@Environment(EnvType.CLIENT)
internal object PartnerLanding {
    private data class Flight(var grounded: Boolean, var airTicks: Int, var peakY: Double)

    private val flights = mutableMapOf<Int, Flight>()
    private val nextTraceAt = mutableMapOf<Int, Long>()
    private var level: ClientLevel? = null
    private val trace = java.lang.Boolean.getBoolean("companions.trace")

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> reset(null) }
    }

    private fun reset(world: ClientLevel?) {
        level = world
        flights.clear()
        nextTraceAt.clear()
    }

    private fun tick(mc: Minecraft) {
        if (mc.level !== level) reset(mc.level)
        val world = level ?: return
        val trainer = mc.player ?: return
        if (mc.isPaused) return

        val seen = mutableSetOf<Int>()
        for (actor in world.entitiesForRendering()) {
            if (actor !is PokemonEntity || actor.ownerUUID != trainer.uuid || !actor.isAlive || actor.isInvisible ||
                actor.isPassenger || actor.isVehicle ||
                AttackMotion.body(actor.exposedSpecies.resourceIdentifier.path) != "flying" || actor.bbWidth < 1.0f) continue

            seen += actor.id
            val grounded = actor.onGround()
            val flight = flights.getOrPut(actor.id) { Flight(grounded, 0, actor.y) }
            if (!grounded) {
                if (flight.grounded) flight.peakY = actor.y
                flight.airTicks++
                flight.peakY = maxOf(flight.peakY, actor.y)
                flight.grounded = false
            } else {
                val drop = flight.peakY - actor.y
                if (!flight.grounded && world.gameTime >= (nextTraceAt[actor.id] ?: 0L) &&
                    LandingTracePolicy.shouldEmit(
                        flight.airTicks, drop, largeFlyer = true,
                        orderActive = actor.isBattling || actor.beamMode != 0,
                    )) {
                    land(world, actor, drop)
                    nextTraceAt[actor.id] = world.gameTime + LANDING_COOLDOWN_TICKS
                }
                flight.grounded = true
                flight.airTicks = 0
                flight.peakY = actor.y
            }
        }
        flights.keys.retainAll(seen)
        nextTraceAt.keys.retainAll(seen)
    }

    private fun land(world: ClientLevel, actor: PokemonEntity, drop: Double) {
        val feet = actor.boundingBox.minY
        val floorPos = BlockPos.containing(actor.x, feet - 0.05, actor.z)
        val floor = world.getBlockState(floorPos)
        if (floor.getCollisionShape(world, floorPos).isEmpty) return

        val width = actor.bbWidth.toDouble().coerceIn(1.0, 2.5)
        val count = (10 + width * 4 + drop * 1.5).toInt().coerceIn(14, 22)
        val speed = (0.09 + drop * 0.018).coerceIn(0.1, 0.2)
        repeat(count) { i ->
            val angle = i * (2.0 * PI / count)
            world.addParticle(
                BlockParticleOption(ParticleTypes.BLOCK, floor),
                actor.x + cos(angle) * width * 0.32,
                feet + 0.06,
                actor.z + sin(angle) * width * 0.32,
                cos(angle) * speed,
                0.05 + world.random.nextDouble() * 0.06,
                sin(angle) * speed,
            )
        }
        val leaves = shakeNearbyLeaves(world, actor, width)
        if (trace) log.info("FieldLab landing species={} drop={} leaves={}", actor.pokemon.species.name, drop, leaves)
    }

    private fun shakeNearbyLeaves(world: ClientLevel, actor: PokemonEntity, width: Double): Int {
        val center = actor.blockPosition()
        var clusters = 0
        for (pos in BlockPos.betweenClosed(
            center.x - LEAF_RANGE, center.y - LEAF_RANGE, center.z - LEAF_RANGE,
            center.x + LEAF_RANGE, center.y + LEAF_RANGE, center.z + LEAF_RANGE,
        )) {
            if (!world.hasChunkAt(pos)) continue
            val state = world.getBlockState(pos)
            if (!state.`is`(BlockTags.LEAVES)) continue
            clusters++
            repeat(2) {
                val x = pos.x + 0.25 + world.random.nextDouble() * 0.5
                val y = pos.y + 0.45 + world.random.nextDouble() * 0.4
                val z = pos.z + 0.25 + world.random.nextDouble() * 0.5
                val dx = (x - actor.x).let { if (it == 0.0) 0.05 else it }
                val dz = (z - actor.z).let { if (it == 0.0) 0.05 else it }
                val scale = 0.06 * width / maxOf(1.0, kotlin.math.sqrt(dx * dx + dz * dz))
                world.addParticle(BlockParticleOption(ParticleTypes.BLOCK, state), x, y, z,
                    dx * scale, 0.04 + world.random.nextDouble() * 0.05, dz * scale)
            }
            if (clusters >= MAX_LEAF_CLUSTERS) break
        }
        return clusters
    }

    private const val LEAF_RANGE = 4
    private const val MAX_LEAF_CLUSTERS = 4
    private const val LANDING_COOLDOWN_TICKS = 40L
    private val log = LoggerFactory.getLogger("companions/client")
}
