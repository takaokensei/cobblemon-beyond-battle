package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.client.sounds.SoundEventListener
import net.minecraft.client.sounds.WeighedSoundEvents
import net.minecraft.core.BlockPos
import net.minecraft.tags.BlockTags
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.util.Collections
import java.util.IdentityHashMap

/** Replays qualifying Cobblemon sounds once after a short, stone-roofed reflection delay. */
internal object CaveEcho {
    private val echoes = Collections.newSetFromMap(IdentityHashMap<SoundInstance, Boolean>())
    private val listener = object : SoundEventListener {
        override fun onPlaySound(instance: SoundInstance, sound: WeighedSoundEvents, volume: Float) {
            if (echoes.remove(instance) || instance.isLooping || instance.isRelative) return
            val client = Minecraft.getInstance()
            val player = client.player ?: return
            val level = client.level ?: return
            val id = instance.location
            val kind = CaveEchoPolicy.kind(id.namespace, id.path, instance.volume) ?: return
            val at = Vec3(instance.x, instance.y, instance.z)
            val radius = if (kind == CaveEchoKind.CRY) 5.0 else 14.0
            val partner = level.getEntitiesOfClass(
                PokemonEntity::class.java,
                AABB(at, at).inflate(radius),
            ) { actor ->
                actor.ownerUUID != null && actor.isAlive && !actor.isRemoved && !actor.isInvisible &&
                    actor.distanceToSqr(at) <= radius * radius
            }.minByOrNull { it.distanceToSqr(at) } ?: return
            val roofDistance = stoneRoofDistance(level, at.add(0.0, 0.15, 0.0), partner) ?: return
            if (!CaveEchoPolicy.shouldEcho(kind, partnerNearby = true, roofDistance = roofDistance)) return

            val echo = SimpleSoundInstance(
                id,
                instance.source,
                CaveEchoPolicy.echoVolume(instance.volume),
                instance.pitch,
                SoundInstance.createUnseededRandom(),
                false,
                0,
                instance.attenuation,
                instance.x,
                instance.y,
                instance.z,
                false,
            )
            echoes += echo
            client.soundManager.playDelayed(echo, CaveEchoPolicy.delayTicks(roofDistance))
        }
    }

    fun register() {
        // The sound manager does not exist yet while mods are loading.
        ClientLifecycleEvents.CLIENT_STARTED.register { it.soundManager.addListener(listener) }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            if (client.player == null) echoes.clear()
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> echoes.clear() }
    }

    private fun stoneRoofDistance(level: net.minecraft.client.multiplayer.ClientLevel, from: Vec3, partner: PokemonEntity): Double? {
        val to = from.add(0.0, 12.0, 0.0)
        val hit = level.clip(ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, partner))
        if (hit.type != HitResult.Type.BLOCK) return null
        val state = level.getBlockState(BlockPos.containing(hit.location))
        if (!state.`is`(BlockTags.BASE_STONE_OVERWORLD) && !state.`is`(BlockTags.BASE_STONE_NETHER)) return null
        return hit.location.y - from.y
    }
}
