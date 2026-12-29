package dev.companions

import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartnerGroupTest {
    @Test
    fun sixPartnersGetSixDistinctWellSpacedSlotsAwayFromTrainer() {
        val trainer = Vec3(0.5, 64.0, 0.5)
        val occupied = mutableSetOf<BlockPos>()
        val chosen = mutableListOf<BlockPos>()
        for (i in 0 until 6) {
            val ideal = trainer.add(PartnerGroupPolicy.slotOffset(i, 0f))
            val slot = PartnerGroupPolicy.findClearSlot(
                ideal = ideal,
                trainer = trainer,
                occupied = occupied,
                isWalkable = { true },
                isDoorway = { false },
            )
            assertFalse(slot in occupied, "Slot $i collided with an existing partner slot: $slot")
            occupied += slot
            chosen += slot
        }

        for (i in chosen.indices) {
            val a = Vec3(chosen[i].x + 0.5, chosen[i].y.toDouble(), chosen[i].z + 0.5)
            assertTrue(
                PartnerGroupPolicy.horizontalDistance(a, trainer) >= PartnerGroupPolicy.TRAINER_BUFFER,
                "Slot $i ($a) is too close to trainer",
            )
            for (j in i + 1 until chosen.size) {
                val b = Vec3(chosen[j].x + 0.5, chosen[j].y.toDouble(), chosen[j].z + 0.5)
                assertTrue(
                    PartnerGroupPolicy.horizontalDistance(a, b) >= PartnerGroupPolicy.MIN_PARTNER_SPACING,
                    "Slots $i and $j are stacked too closely: $a vs $b",
                )
            }
        }
    }

    @Test
    fun doorwayBlocksAreAvoidedWhenChoosingSlot() {
        val trainer = Vec3(0.5, 64.0, 0.5)
        val ideal = trainer.add(PartnerGroupPolicy.slotOffset(0, 0f))
        val doorPos = BlockPos.containing(ideal)
        val slot = PartnerGroupPolicy.findClearSlot(
            ideal = ideal,
            trainer = trainer,
            occupied = emptySet(),
            isWalkable = { true },
            isDoorway = { it == doorPos || it.distManhattan(doorPos) <= 1 },
        )
        assertTrue(slot != doorPos && slot.distManhattan(doorPos) > 1, "Expected slot clear of doorway, got $slot")
    }

    @Test
    fun needsAdjustmentDetectsStackingDoorwayAndTrainerCrowding() {
        val trainer = Vec3(0.0, 64.0, 0.0)
        val wellPlaced = Vec3(-2.5, 64.0, -2.0)
        val peerFar = Vec3(2.5, 64.0, -2.0)
        val peerStacked = Vec3(-2.4, 64.0, -2.0)

        assertFalse(PartnerGroupPolicy.needsAdjustment(wellPlaced, trainer, listOf(peerFar), inDoorway = false))
        assertTrue(PartnerGroupPolicy.needsAdjustment(wellPlaced, trainer, listOf(peerStacked), inDoorway = false))
        assertTrue(PartnerGroupPolicy.needsAdjustment(wellPlaced, trainer, listOf(peerFar), inDoorway = true))
        assertTrue(PartnerGroupPolicy.needsAdjustment(Vec3(0.5, 64.0, 0.5), trainer, listOf(peerFar), inDoorway = false))
    }
}
