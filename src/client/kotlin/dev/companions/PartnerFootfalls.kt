package dev.companions

import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.BlockParticleOption
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.FluidTags
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import org.slf4j.LoggerFactory
import java.util.UUID

/** Local impressions on the walking surface. Never place blocks or move the actor. */
internal object PartnerFootfalls {
    private val atlas = ResourceLocation.fromNamespaceAndPath("companions", "textures/footfalls/steps.png")
    private val soft = setOf(SoundType.SNOW, SoundType.SAND, SoundType.GRAVEL, SoundType.MUD,
        SoundType.GRASS, SoundType.WET_GRASS, SoundType.ROOTED_DIRT, SoundType.SOUL_SAND)
    private val strides = mutableMapOf<UUID, Stride>()
    private val marks = ArrayDeque<Mark>()
    private var level: ClientLevel? = null

    private data class Mark(
        val pos: BlockPos, val floor: BlockState, val center: Vec3, val step: Stride.Step,
        val size: Double, val tile: Int, val opacity: Int, val life: Int, var age: Int = 0
    )

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
        WorldRenderEvents.AFTER_ENTITIES.register(::render)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> reset(null) }
    }

    private fun reset(world: ClientLevel?) {
        level = world
        marks.clear()
        strides.clear()
    }

    private fun tick(mc: Minecraft) {
        if (mc.level !== level) reset(mc.level)
        val world = level ?: return
        val trainer = mc.player ?: return
        if (mc.isPaused) return
        marks.removeAll { ++it.age >= it.life || world.getBlockState(it.pos) != it.floor }
        val walking = mutableSetOf<UUID>()
        for (actor in world.getEntitiesOfClass(PokemonEntity::class.java, trainer.boundingBox.inflate(14.0))) {
            if (actor.ownerUUID != trainer.uuid || !actor.isAlive || actor.isInvisible ||
                actor.isBattling || actor.beamMode != 0 || actor.isPassenger || actor.isVehicle) continue
            WingTrace.tick(world, actor)
            val pose = actor.getCurrentPoseType()
            if (pose != PoseType.WALK && pose != PoseType.STAND && !actor.isInWater) continue
            val shape = AttackMotion.body(actor.exposedSpecies.resourceIdentifier.path)
            if (shape != "biped" && shape != "quadruped") continue
            val water = actor.isInWater
            if (!water && !actor.onGround()) continue
            walking.add(actor.uuid)
            val gait = strides.getOrPut(actor.uuid) { Stride(actor.x, actor.z) }
            val width = actor.bbWidth.toDouble().coerceIn(0.32, 1.65)
            val step = gait.advance(actor.x, actor.z, width, water) ?: continue
            val splay = width * 0.23 * step.side
            val x = actor.x - step.forwardZ * splay
            val z = actor.z + step.forwardX * splay
            val pos = BlockPos.containing(x, actor.y - if (water) 0.0 else 0.05, z)
            val floor = world.getBlockState(pos)
            val material = floor.soundType
            val height = if (water) {
                val fluid = floor.fluidState
                if (!fluid.`is`(FluidTags.WATER) || !world.getFluidState(pos.above()).isEmpty) continue
                fluid.getHeight(world, pos).toDouble()
            } else {
                val support = floor.getCollisionShape(world, pos)
                if (support.isEmpty) continue
                val top = support.bounds().maxY
                if (kotlin.math.abs(pos.y + top - actor.y) > 0.08) continue
                top
            }
            val center = Vec3(x, pos.y + height + 0.012, z)
            val imprint = material in soft
            val flowers = floor.`is`(net.minecraft.tags.BlockTags.SMALL_FLOWERS) ||
                world.getBlockState(pos.above()).`is`(net.minecraft.tags.BlockTags.SMALL_FLOWERS)
            val gain = (1.0 - trainer.distanceToSqr(center) / 144.0).coerceIn(0.0, 1.0)
            val plantPos = if (floor.`is`(net.minecraft.tags.BlockTags.SMALL_FLOWERS)) pos else
                if (world.getBlockState(pos.above()).`is`(net.minecraft.tags.BlockTags.SMALL_FLOWERS)) pos.above() else null
            val grassy = material == SoundType.GRASS || material == SoundType.WET_GRASS
            if (!water && HeavyStepTrace.shouldEmit(width, grassy, flowers)) {
                val plant = plantPos?.let(world::getBlockState) ?: floor
                val plantY = plantPos?.let { it.y + 0.65 } ?: center.y
                repeat(3) {
                    world.addParticle(BlockParticleOption(ParticleTypes.BLOCK, plant),
                        x + world.random.nextGaussian() * width * 0.22, plantY,
                        z + world.random.nextGaussian() * width * 0.22,
                        world.random.nextGaussian() * 0.018, 0.025 + world.random.nextDouble() * 0.025,
                        world.random.nextGaussian() * 0.018)
                }
                if (!actor.isSilent) world.playLocalSound(x, center.y, z, SoundEvents.ANVIL_LAND,
                    SoundSource.NEUTRAL, (gain * 0.12).toFloat(), 0.62f, false)
            }
            val dirt = material == SoundType.SAND || material == SoundType.GRAVEL || material == SoundType.MUD ||
                material == SoundType.SOUL_SAND || material == SoundType.ROOTED_DIRT ||
                material == SoundType.GRASS || material == SoundType.WET_GRASS
            val trace = if (water) null else TraceDust.kind(
                actor.deltaMovement.horizontalDistance(), flowers,
                actor.pokemon.types.any { it.showdownId == "electric" }, dirt,
            )
            val tile = if (water) 2 else if (shape == "quadruped") 0 else 1
            val wetMark = if (water) null else TraceWetFeet.opacity(
                step.wetness,
                stone = floor.`is`(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) ||
                    floor.`is`(net.minecraft.tags.BlockTags.BASE_STONE_NETHER) ||
                    floor.`is`(net.minecraft.tags.BlockTags.STONE_BRICKS) ||
                    floor.`is`(net.minecraft.tags.BlockTags.SLABS) ||
                    floor.`is`(net.minecraft.tags.BlockTags.STAIRS),
                wood = floor.`is`(net.minecraft.tags.BlockTags.PLANKS) ||
                    floor.`is`(net.minecraft.tags.BlockTags.LOGS) ||
                    floor.`is`(net.minecraft.tags.BlockTags.WOODEN_SLABS) ||
                    floor.`is`(net.minecraft.tags.BlockTags.WOODEN_STAIRS),
            )
            if (water || imprint || wetMark != null) {
                val opacity = when {
                    water -> 220
                    wetMark != null -> wetMark
                    material == SoundType.GRASS -> 106
                    else -> 174
                }
                if (marks.size == 96) marks.removeFirst()
                marks.addLast(Mark(pos, floor, center, step, 0.22 + width * 0.31, tile, opacity,
                    if (water) 12 else 62))
            }
            val sound = if (water) SoundEvents.GENERIC_SPLASH else material.stepSound
            val body = PartnerSteps.body(actor.pokemon.species.resourceIdentifier.path,
                actor.pokemon.types.map { it.showdownId }.toSet(), shape)
            val pitch = body.pitch * (1.0 - width * 0.12 + step.side * 0.025 + world.random.nextFloat() * 0.03).toFloat()
            val volume = (gain * (if (water) 0.32 else 0.13) * body.volume).toFloat()
            if (!actor.isSilent && volume > 0f) world.playLocalSound(x, center.y, z, sound, SoundSource.NEUTRAL, volume, pitch, false)
            val particles: ParticleOptions? = when (trace) {
                TraceDust.Kind.PETALS -> ParticleTypes.CHERRY_LEAVES
                TraceDust.Kind.SPARKS -> ParticleTypes.ELECTRIC_SPARK
                TraceDust.Kind.DIRT -> BlockParticleOption(ParticleTypes.BLOCK, floor)
                null -> if (water) ParticleTypes.SPLASH else if (imprint) BlockParticleOption(ParticleTypes.BLOCK, floor) else null
            }
            val splash = if (water) (width / 0.8).coerceIn(0.55, 1.8) else 1.0
            if (particles != null) {
                val count = when (trace) {
                    TraceDust.Kind.PETALS -> 5
                    TraceDust.Kind.SPARKS -> 4
                    TraceDust.Kind.DIRT -> 6
                    null -> if (water) (5 + splash * 5).toInt() else 3
                }
                val trailX = if (trace == null) x else x - step.forwardX * width * 0.22
                val trailZ = if (trace == null) z else z - step.forwardZ * width * 0.22
                repeat(count) {
                    world.addParticle(particles, trailX, center.y, trailZ,
                        world.random.nextGaussian() * 0.04 * splash - step.forwardX * 0.05 * splash,
                        0.06 + world.random.nextDouble() * 0.07 * splash,
                        world.random.nextGaussian() * 0.04 * splash - step.forwardZ * 0.05 * splash)
                }
            }
            if (java.lang.Boolean.getBoolean("companions.trace")) {
                LoggerFactory.getLogger("companions/client").info("FieldLab footfall tile={} sound={} side={} wet={}",
                    tile, sound.location, step.side, step.wetness)
            }
        }
        strides.keys.retainAll(walking)
    }

    private fun render(ctx: WorldRenderContext) {
        if (marks.isEmpty() || ctx.world() !== level) return
        val matrix = ctx.matrixStack()?.last()?.pose() ?: return
        val buffer = ctx.consumers()?.getBuffer(RenderType.entityTranslucent(atlas, false)) ?: return
        for (mark in marks) {
            val p = mark.center.subtract(ctx.camera().position)
            if (p.y > 0 || p.lengthSqr() > 18.0 * 18.0) continue
            val age = mark.age.toDouble() / mark.life
            val ripple = mark.tile == 2
            val fade = if (ripple) 1.0 - age else ((1.0 - age) * 2.5).coerceAtMost(1.0)
            val alpha = (mark.opacity * fade).toInt()
            val radius = if (ripple) 0.10 + age * mark.size else mark.size / 2
            val fx = mark.step.forwardX * radius
            val fz = mark.step.forwardZ * radius
            val light = LevelRenderer.getLightColor(ctx.world(), mark.pos.above())
            fun corner(across: Int, along: Int) {
                val x = p.x + fx * along - fz * across
                val z = p.z + fz * along + fx * across
                buffer.addVertex(matrix, x.toFloat(), p.y.toFloat(), z.toFloat())
                    .setColor(255, 255, 255, alpha)
                    .setUv((mark.tile + (across + 1) * 0.5f) / 3f, (1 - along) * 0.5f)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0f, 1f, 0f)
            }
            corner(-1, 1)
            corner(1, 1)
            corner(1, -1)
            corner(-1, -1)
        }
    }
}
