package dev.companions.spectacle

import net.minecraft.resources.ResourceLocation
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SceneSoundPolicyTest {
    private fun replaces(id: String) = SceneSoundPolicy.replaces("blizzard", ResourceLocation.parse(id))

    @Test fun `the scene takes the place of the sounds of its own move`() {
        assertTrue(replaces("cobblemon:move.blizzard.actor"))
        assertTrue(replaces("cobblemon:move.blizzard.target"))
        assertTrue(replaces("minecraft:block.amethyst_block.chime"))
    }

    @Test fun `everything else is still heard, the scene first of all`() {
        assertFalse(replaces("companions:scene.articuno.prep"))
        assertFalse(replaces("cobblemon:move.psychic.actor"))
        assertFalse(replaces("minecraft:entity.creeper.primed"))
    }
}
