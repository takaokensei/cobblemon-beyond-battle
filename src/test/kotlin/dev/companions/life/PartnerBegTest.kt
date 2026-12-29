package dev.companions.life

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerBegTest {
    init {
        SharedConstants.tryDetectVersion()
        Bootstrap.bootStrap()
    }

    @Test fun foodPreferenceAndAvailabilityGateTheGesture() {
        assertTrue(PartnerBegPolicy.likes(ItemStack(Items.SWEET_BERRIES), listOf("grass")))
        assertTrue(PartnerBegPolicy.likes(ItemStack(Items.COOKED_COD), listOf("water")))
        assertFalse(PartnerBegPolicy.likes(ItemStack(Items.COOKED_COD), listOf("fire")))
        assertFalse(PartnerBegPolicy.likes(ItemStack(Items.STICK), listOf("normal")))

        assertTrue(PartnerBegPolicy.canStart(true, true, true, true, true, true))
        assertFalse(PartnerBegPolicy.canStart(true, true, false, true, true, true))
        assertFalse(PartnerBegPolicy.canStart(true, true, true, true, true, false))
    }
}
