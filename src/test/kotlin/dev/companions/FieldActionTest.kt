package dev.companions

import dev.companions.action.*
import java.util.UUID
import kotlin.math.abs
import kotlin.test.*

class FieldActionTest {
    private val a = UUID(0, 1)
    private val b = UUID(0, 2)

    @Test
    fun phaseBoundariesMatchAnimationTimeline() {
        val spec = MoveCatalog.FLAMETHROWER
        assertEquals(40, spec.castDurationTicks) // 2.00s @ 20 tps
        val frames = (0 until spec.castDurationTicks).map { Timing.phase(it, spec) }
        assertEquals(8, frames.count { it == Phase.CHARGE })
        assertEquals(24, frames.count { it == Phase.FIRE })
        assertEquals(8, frames.count { it == Phase.REST })
        assertEquals(Phase.DONE, Timing.phase(-1, spec))
        assertEquals(Phase.DONE, Timing.phase(40, spec))
        assertEquals(0.22, Timing.reach(0.0, spec.contactDelayTicks), 1e-6)
        assertEquals(1.0, Timing.reach(spec.contactDelayTicks.toDouble(), spec.contactDelayTicks), 1e-6)
    }

    @Test
    fun moveCatalogLoadsJsonSpecsAndEnforcesWoodSafety() {
        val flame = MoveCatalog.loadResourceOrDefault("flamethrower")
        val cut = MoveCatalog.loadResourceOrDefault("cut")
        assertEquals(MoveMechanism.BEAM, flame.mechanism)
        assertEquals(MoveMechanism.UTILITY, cut.mechanism)
        assertEquals(GatherCheckResult.DENY_FIRE_FOR_WOOD, SafetyPolicy.SAFE_DEFAULT.isGatherAllowed(flame, ResourceKind.WOOD))
        assertEquals(GatherCheckResult.ALLOW_DRY_RUN, SafetyPolicy.SAFE_DEFAULT.isGatherAllowed(cut, ResourceKind.WOOD))
        assertEquals(GatherCheckResult.ALLOW_DRY_RUN, SafetyPolicy.SAFE_DEFAULT.isGatherAllowed(cut, ResourceKind.FOLIAGE))
        assertEquals(GatherCheckResult.DENY_UNSUPPORTED_MOVE, SafetyPolicy.SAFE_DEFAULT.isGatherAllowed(cut, ResourceKind.MINERAL))
    }

    @Test
    fun safetyPolicyDefaultsKeepEverythingRestricted() {
        val p = SafetyPolicy.SAFE_DEFAULT
        assertFalse(p.allowDamage)
        assertFalse(p.allowFireSpread)
        assertFalse(p.allowBlockBreak)
        assertFalse(p.allowPpConsume)
        assertFalse(p.allowPvp)
        assertFalse(p.allowOtherPlayersPets)
        assertFalse(p.allowGatherMutation)
        assertFalse(p.allowAutonomousCombat)

        assertEquals(EntityCheckResult.DENY_PVP_DISABLED, p.isEntityAllowed(true, false, false, false, false, false))
        assertEquals(EntityCheckResult.DENY_OTHER_PLAYER_PET, p.isEntityAllowed(false, true, false, false, false, false))
        assertEquals(EntityCheckResult.DENY_ALLIED, p.isEntityAllowed(false, false, true, false, false, false))
        assertEquals(EntityCheckResult.DENY_INVALID_STATE, p.isEntityAllowed(false, false, false, true, false, false))
        assertEquals(EntityCheckResult.DENY_MOUNTED, p.isEntityAllowed(false, false, false, false, false, true))
        assertEquals(EntityCheckResult.ALLOW, p.isEntityAllowed(false, false, false, false, false, false))
    }

    @Test
    fun rangePolicySeparatesFiringApproachAndControlBounds() {
        val spec = MoveCatalog.FLAMETHROWER
        assertEquals(RangeVerdict.IN_RANGE, RangePolicy.classify(9.0, 4.0, spec, lineBlockedByTrainer = false, hasLineOfSight = true))
        assertEquals(RangeVerdict.NEED_APPROACH, RangePolicy.classify(15.0, 5.0, spec, lineBlockedByTrainer = false, hasLineOfSight = true))
        assertEquals(RangeVerdict.NEED_APPROACH, RangePolicy.classify(6.0, 2.5, spec, lineBlockedByTrainer = true, hasLineOfSight = true))
        assertEquals(RangeVerdict.NEED_APPROACH, RangePolicy.classify(6.0, 2.5, spec, lineBlockedByTrainer = false, hasLineOfSight = false))
        assertEquals(RangeVerdict.TOO_CLOSE, RangePolicy.classify(0.4, 2.0, spec, lineBlockedByTrainer = false, hasLineOfSight = true))
        assertEquals(RangeVerdict.TOO_FAR, RangePolicy.classify(19.0, 2.0, spec, lineBlockedByTrainer = false, hasLineOfSight = true))
        assertEquals(RangeVerdict.TRAINER_TOO_FAR, RangePolicy.classify(6.0, 23.0, spec, lineBlockedByTrainer = false, hasLineOfSight = true))
    }

    @Test
    fun aimGeometryTurnsSmoothlyAcrossWrapBoundary() {
        val targetPlusZ = AimGeometry.desiredOrientation(0.0, 0.0, 6.0)
        assertEquals(0f, targetPlusZ.yaw, 0.1f)
        assertEquals(0f, targetPlusZ.pitch, 0.1f)

        val targetPlusX = AimGeometry.desiredOrientation(6.0, 0.0, 0.0)
        assertEquals(-90f, targetPlusX.yaw, 0.1f)

        var head = 179f
        var body = -179f
        var pitch = 0f
        var ticks = 0
        while (!AimGeometry.isAligned(head, body, pitch, targetPlusZ) && ticks < 20) {
            head = AimGeometry.stepAngle(head, targetPlusZ.yaw, AimGeometry.MAX_HEAD_YAW_STEP)
            body = AimGeometry.stepAngle(body, targetPlusZ.yaw, AimGeometry.MAX_BODY_YAW_STEP)
            ticks++
        }
        assertTrue(ticks in 7..12, "Expected 180-deg turn convergence in 7..12 ticks, got $ticks")
        assertTrue(abs(AimGeometry.angleDiff(head, 0f)) <= AimGeometry.HEAD_ALIGN_TOLERANCE_DEG)
        assertTrue(abs(AimGeometry.angleDiff(body, 0f)) <= AimGeometry.BODY_ALIGN_TOLERANCE_DEG)
    }

    @Test
    fun firstContactConsumedBeforeReentry() {
        val action = FieldAction(a, 20)
        action.enterPhase(Phase.CHARGE, 20)
        val hits = mutableListOf<Long>()
        for (t in 20L..65L) repeat(2) {
            action.stepCast(t, a, true) {
                hits.add(t)
                assertTrue(action.attempted)
                action.stepCast(t, a, true) { fail("recursive hit") }
            }
        }
        assertEquals(listOf(32L), hits) // 20 + 8 (charge) + 4 (contactDelay)
        assertTrue(action.stopped)
    }

    @Test
    fun cancellationAtEveryTickOfCast() {
        for (cut in 0L..42L) {
            val action = FieldAction(null, 0)
            action.enterPhase(Phase.CHARGE, 0)
            var count = 0
            for (t in 0L..45L) {
                if (t == cut) {
                    action.cancel()
                    action.cancel()
                }
                val phase = action.stepCast(t, null, true) { count++ }
                if (t >= cut) assertEquals(Phase.DONE, phase)
            }
            assertEquals(if (cut > 12L) 1 else 0, count, "cut=$cut")
        }
    }

    @Test
    fun gatherActionTransitionsToReturnInsteadOfDone() {
        val action = FieldAction(null, 0, MoveCatalog.CUT, requiresReturn = true)
        action.enterPhase(Phase.CHARGE, 0)
        var lastPhase = Phase.CHARGE
        var contacts = 0
        for (t in 0L..MoveCatalog.CUT.castDurationTicks.toLong()) {
            lastPhase = action.stepCast(t, null, true) { contacts++ }
        }
        assertEquals(1, contacts)
        assertEquals(Phase.RETURN, lastPhase)
        assertFalse(action.stopped)
    }

    @Test
    fun targetDeathSwapObstructionAndRollback() {
        for (newTarget in listOf(null, b)) {
            val s = FieldAction(a, 0)
            s.enterPhase(Phase.CHARGE, 0)
            s.stepCast(8, a, true) {}
            assertEquals(Phase.DONE, s.stepCast(12, newTarget, true) { fail() })
            assertEquals(Phase.DONE, s.stepCast(13, a, true) { fail() })
        }
        val ob = FieldAction(a, 0)
        ob.enterPhase(Phase.CHARGE, 0)
        ob.stepCast(11, a, true) {}
        ob.stepCast(12, a, false) { fail() }
        ob.stepCast(13, a, true) { fail() }
        assertFalse(ob.attempted)

        val rb = FieldAction(a, 0)
        rb.enterPhase(Phase.CHARGE, 0)
        rb.stepCast(10, a, true) {}
        assertEquals(Phase.DONE, rb.stepCast(9, a, true) { fail() })
        rb.stepCast(12, a, true) { fail() }
    }

    @Test
    fun orderGatePlaybackAndParticleEnvelope() {
        val g = OrderGate()
        assertTrue(g.open(1, 100))
        assertFalse(g.open(1, 101))
        g.cancel(2)
        assertFalse(g.take(1, 103))
        assertFalse(g.open(2, 104))
        assertTrue(g.open(3, 105))
        assertFalse(g.take(3, 206))
        assertTrue(g.open(4, 207))
        assertTrue(g.take(4, 210))
        assertFalse(g.take(4, 211))

        val owner = Playback()
        val late = Playback()
        assertFalse(owner.update(Phase.CHARGE, 0, 10, false, false))
        assertFalse(owner.update(Phase.FIRE, 0, 18, false, false))
        assertTrue(owner.update(Phase.FIRE, 4, 22, false, true))
        assertFalse(owner.update(Phase.FIRE, 4, 22, false, true)) // duplicate contact
        assertFalse(owner.update(Phase.FIRE, 2, 20, false, true)) // stale frame
        assertFalse(late.update(Phase.FIRE, 4, 22, false, true)) // late joiner cannot replay contact
        owner.update(Phase.REST, 0, 42, true, false)
        assertTrue(owner.ended)
        assertFalse(owner.update(Phase.FIRE, 5, 43, false, true))

        assertTrue(Jet.sample(Phase.CHARGE, 0).isEmpty())
        assertTrue(Jet.sample(Phase.REST, 0).isEmpty())
        val sparks = Jet.sample(Phase.FIRE, 4, 20)
        assertEquals(20, sparks.size)
        assertTrue(sparks.all { it.along in 0.0..1.0 && it.up.isFinite() && it.across.isFinite() })
    }

    @Test
    fun negatedMoveAndGatherVerbsStopEvenWithUncertainSpeech() {
        val names = listOf("Chama")
        val verbs = listOf(
            "usa", "use", "solta", "solte", "manda", "mande", "mande um", "lance", "lança",
            "dispare", "dispara", "atira", "atire", "faz", "faça", "quero que use", "usar",
            "corta", "corte", "cortar", "coleta", "colete", "coletar", "pega", "pegue", "derruba", "derrube",
        )
        for (verb in verbs) {
            val phrase = "Chama, NÃO $verb!"
            assertEquals(Intent.STOP, Orders.parse(phrase, names), phrase)
            assertEquals(Intent.STOP, Orders.parseOrder(phrase, names, fromVoice = true, confidence = 0f).intent, phrase)
        }
        assertEquals(Intent.DENY, Orders.parse("não"))
        assertEquals(Intent.IGNORE, Orders.parse("não coletei madeira"))
        assertEquals(Intent.IGNORE, Orders.parse("ele disse não dispare lança-chamas"))
    }

    @Test
    fun ordersParsePtBrEnGatherAndLowConfidenceVoice() {
        assertEquals(Intent.IGNORE, Orders.parse("Ele disse ‘ataca o zumbi’"))
        val exec = Orders.parseOrder("Chama, lança-chamas naquele ali", listOf("Chama"))
        assertEquals(Intent.EXECUTE, exec.intent)
        assertEquals("flamethrower", exec.moveId)

        val cut = Orders.parseOrder("corta essa árvore", listOf("Charmeleon"))
        assertEquals(Intent.EXECUTE, cut.intent)
        assertEquals("cut", cut.moveId)
        assertTrue(cut.isGatherRequest)

        val badWood = Orders.parseOrder("queima a árvore para coletar madeira")
        assertEquals(Intent.ASK, badWood.intent)
        assertEquals("cut", badWood.moveId)
        assertTrue(badWood.needsConfirmation)

        val lowVoice = Orders.parseOrder("usa lança-chamas aqui", fromVoice = true, confidence = 0.45f)
        assertEquals(Intent.ASK, lowVoice.intent)
        assertTrue(lowVoice.needsConfirmation)

        val highVoice = Orders.parseOrder("usa lança-chamas aqui", fromVoice = true, confidence = 0.91f)
        assertEquals(Intent.EXECUTE, highVoice.intent)

        assertEquals(Intent.CONFIRM, Orders.parse("sim"))
        assertEquals(Intent.DENY, Orders.parse("não"))
        assertEquals(Intent.STOP, Orders.parse("Não usa fogo, espera"))
        assertEquals(Intent.STOP, Orders.parse("Para!", listOf("Para")))
        assertNotEquals(Intent.EXECUTE, Orders.parse("Nunca, usa flamethrower", listOf("nunca")))
        assertNotEquals(Intent.EXECUTE, Orders.parse("Chama, usa flamethrower", listOf("Outro")))
    }

    @Test fun aContactMoveStopsWhereItsBodyReachesTheTarget() {
        // A small body comes close, a wide one stays farther, and never inside the target.
        val small = RangePolicy.touch(0.45, 0.6)
        val wide = RangePolicy.touch(2.3, 0.6)
        assertTrue(small in 0.9..1.1 && wide in 2.4..2.8, "$small $wide")
        // Cobblemon rolls the whole body 2.8 blocks ahead in Flame Wheel, so it needs the room.
        assertTrue(RangePolicy.touch(0.45, 0.6, "flamewheel") > small + 2)
        assertTrue(RangePolicy.touch(0.45, 0.6, "flamewheel", 0.5) < RangePolicy.touch(0.45, 0.6, "flamewheel"))
    }
}
