package dev.companions.work

import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.datafix.DataFixTypes
import net.minecraft.world.level.saveddata.SavedData

/** Where partners watered the soil and until when it stays wet. Saved with the world. */
class WetSoil : SavedData() {
    private val until = mutableMapOf<Long, Long>()

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        val spots = until.entries.toList()
        tag.putLongArray("spots", LongArray(spots.size) { spots[it].key })
        tag.putLongArray("until", LongArray(spots.size) { spots[it].value })
        return tag
    }

    private fun prune(now: Long): Boolean = until.values.removeIf { it <= now }

    companion object {
        /** One Minecraft day. */
        const val TICKS = 24_000L

        private val factory = Factory(::WetSoil, { tag, _ ->
            WetSoil().apply {
                val spots = tag.getLongArray("spots")
                val expires = tag.getLongArray("until")
                val count = minOf(spots.size, expires.size)
                for (i in 0 until count) until[spots[i]] = expires[i]
            }
        }, DataFixTypes.LEVEL)

        private fun of(world: ServerLevel) = world.dataStorage.computeIfAbsent(factory, "companions_wet_soil")

        @JvmStatic
        fun isWet(world: ServerLevel, at: BlockPos): Boolean {
            val soil = of(world)
            val key = at.asLong()
            val exp = soil.until[key] ?: return false
            if (exp > world.gameTime) return true
            soil.until.remove(key)
            soil.setDirty()
            return false
        }

        fun water(world: ServerLevel, at: BlockPos) {
            val soil = of(world)
            soil.prune(world.gameTime)
            soil.until[at.asLong()] = world.gameTime + TICKS
            soil.setDirty()
        }
    }
}
