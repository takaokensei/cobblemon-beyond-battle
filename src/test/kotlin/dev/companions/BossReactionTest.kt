package dev.companions

import dev.companions.fight.BossMood
import dev.companions.fight.BossReactionPolicy
import net.minecraft.world.phys.Vec3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BossReactionTest {
    @Test
    fun allTwentyFiveNaturesArePartitionedWithoutOverlap() {
        val overlap = BossReactionPolicy.ANGER_NATURES intersect BossReactionPolicy.FEAR_NATURES
        assertTrue(overlap.isEmpty(), "Natures should not be in both sets: $overlap")
        assertEquals(25, BossReactionPolicy.ANGER_NATURES.size + BossReactionPolicy.FEAR_NATURES.size)
    }

    @Test
    fun braveAndAdamantReactWithAngerWhileTimidAndGentleReactWithFear() {
        assertEquals(BossMood.ANGER, BossReactionPolicy.moodForNature("brave"))
        assertEquals(BossMood.ANGER, BossReactionPolicy.moodForNature("Adamant"))
        assertEquals(BossMood.ANGER, BossReactionPolicy.moodForNature("bold"))
        assertEquals(BossMood.FEAR, BossReactionPolicy.moodForNature("timid"))
        assertEquals(BossMood.FEAR, BossReactionPolicy.moodForNature("Gentle"))
        assertEquals(BossMood.FEAR, BossReactionPolicy.moodForNature("modest"))
        assertEquals(BossMood.FEAR, BossReactionPolicy.moodForNature("unknown_nature"))
    }

    @Test
    fun onlyWardenAndWitherCountAsBigMonsters() {
        assertTrue(BossReactionPolicy.isBigMonsterId("minecraft:warden"))
        assertTrue(BossReactionPolicy.isBigMonsterId("minecraft:wither"))
        assertFalse(BossReactionPolicy.isBigMonsterId("minecraft:zombie"))
        assertFalse(BossReactionPolicy.isBigMonsterId("minecraft:creeper"))
        assertFalse(BossReactionPolicy.isBigMonsterId("minecraft:villager"))
    }

    @Test
    fun fearBacksBehindTrainerAndAngerStepsInFront() {
        val trainer = Vec3(0.0, 64.0, 0.0)
        val boss = Vec3(10.0, 64.0, 0.0)

        val fearPos = BossReactionPolicy.targetPoint(trainer, boss, BossMood.FEAR)
        assertTrue(fearPos.x < trainer.x, "Fear should move behind trainer away from boss: $fearPos")
        assertEquals(BossReactionPolicy.RETREAT_DISTANCE, fearPos.distanceTo(trainer), 1e-6)

        val angerPos = BossReactionPolicy.targetPoint(trainer, boss, BossMood.ANGER)
        assertTrue(angerPos.x > trainer.x && angerPos.x < boss.x, "Anger should step between trainer and boss: $angerPos")
        assertEquals(BossReactionPolicy.STANDOFF_DISTANCE, angerPos.distanceTo(trainer), 1e-6)
    }

    @Test
    fun angerDoesNotStepTooCloseWhenBossIsAlreadyNear() {
        val trainer = Vec3(0.0, 64.0, 0.0)
        val closeBoss = Vec3(4.5, 64.0, 0.0)
        val angerPos = BossReactionPolicy.targetPoint(trainer, closeBoss, BossMood.ANGER)
        assertTrue(angerPos.distanceTo(closeBoss) >= BossReactionPolicy.MIN_BOSS_CLEARANCE - 1e-6)
    }
}
