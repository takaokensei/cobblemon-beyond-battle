package dev.companions

import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormEntityParticlePacket
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.behavior.BlockPosTracker
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.phys.Vec3
import kotlin.math.sin
import kotlin.math.tan

/** Owned by one movement order. No global timers or new client requests. */
internal class PartnerPresence(private val trainer: ServerPlayer, private val actor: PokemonEntity) {
    private var anchor = Vec3.ZERO
    private var restingSpot = Vec3.ZERO
    var napping = false
        private set
    private var still = 0
    private var napAt = 0
    private var preNapDone = false
    private var lastPreNap: PreNapIdle? = null
    private var preNapLookUntil = -1
    private var focus = Vec3.ZERO
    private var attention: BlockPosTracker? = null
    private val eyeContact = EyeContactPolicy()
    private var eyeTiltUntil = -1
    private var eyeTiltDirection = 1f
    private var mood = PartnerMood.CALM
    private var lastReactionTick = -MoodPolicy.REACTION_COOLDOWN_TICKS
    private var lastTrainerHurtTick = -MoodPolicy.HURT_MEMORY_TICKS - 1
    private var stampAt = -1
    private var reactedToHit = -1
    private var threat: LivingEntity? = null

    val answeredEyeContact get() = eyeContact.answered

    private fun isNight(): Boolean = trainer.serverLevel().isNight

    private fun rollNapDelay(): Int = MoodPolicy.napDelayTicks(
        isNight = isNight(),
        natureId = actor.pokemon.nature.name.path,
        roll = actor.random.nextDouble(),
    )

    private fun performPreNap(kind: PreNapIdle) {
        val level = trainer.serverLevel()
        when (kind) {
            PreNapIdle.LOOK_AROUND -> {
                preNapLookUntil = actor.tickCount + 36
                val side = sideOffset().scale(2.5 * if (actor.random.nextBoolean()) 1.0 else -1.0)
                focus = actor.eyePosition.add(side).add(actor.lookAngle.scale(2.0))
            }
            PreNapIdle.SIT -> {
                level.sendParticles(ParticleTypes.CLOUD,
                    actor.x, actor.y + 0.15, actor.z, 3, 0.18, 0.05, 0.18, 0.01)
            }
            PreNapIdle.STRETCH -> {
                if (actor.onGround()) actor.jumpControl.jump()
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    actor.x, actor.boundingBox.maxY + 0.1, actor.z, 3, 0.2, 0.1, 0.2, 0.0)
            }
            PreNapIdle.HABIT -> {
                if (!actor.isSilent) actor.cry()
                level.sendParticles(ParticleTypes.NOTE,
                    actor.x, actor.boundingBox.maxY + 0.1, actor.z, 0, 0.4, 0.0, 0.0, 1.0)
            }
            PreNapIdle.SHORT_WALK -> {
                val side = sideOffset().scale(if (actor.random.nextBoolean()) 1.6 else -1.6)
                val dest = actor.position().add(side)
                actor.navigation.moveTo(dest.x, dest.y, dest.z, 0.9)
            }
        }
    }

    // Ask the trainer's renderer for the species' sleep pose. Setting it on the server
    // would also change gravity and compete with Cobblemon's pose recalculation.
    // The client draws the Zzz and closes the eyes from this pose, and stops both with it.
    private fun showNap(sleep: Boolean) {
        if (napping == sleep) return
        napping = sleep
        if (actor.isRemoved || trainer.isRemoved || trainer.level() !== actor.level()) return
        val pose = if (sleep) PoseType.SLEEP else actor.getCurrentPoseType()
        val value = SynchedEntityData.DataValue.create(PokemonEntity.POSE_TYPE, pose)
        Viewers.sendPacket(actor, ClientboundSetEntityDataPacket(actor.id, listOf(value)), trainer)
    }

    private fun reaction(effect: String) {
        Viewers.playSnowstorm(actor, ResourceLocation.fromNamespaceAndPath("cobblemon", effect), listOf("middle"), trainer)
    }

    private fun sideOffset(): Vec3 {
        val dx = trainer.z - actor.z
        val dz = actor.x - trainer.x
        val norm = Vec3(dx, 0.0, dz)
        return if (norm.lengthSqr() > 1e-6) norm.normalize() else Vec3(1.0, 0.0, 0.0)
    }

    private fun findNearbyThreat(): LivingEntity? {
        // A ranged attacker takes priority over a closer bystander, even with auto-defense off.
        val recent = trainer.lastHurtByMob?.takeIf { mob ->
            trainer.tickCount - trainer.lastHurtByMobTimestamp <= MoodPolicy.HURT_MEMORY_TICKS &&
                mob.level() === actor.level() && mob.isAlive && !mob.isInvisible && Defense.isMonster(mob, trainer) &&
                actor.distanceToSqr(mob) <= 16 * 16 && actor.hasLineOfSight(mob)
        }
        // Center the scan on the trainer so an enemy behind them is found even when the partner stands in front.
        val box = trainer.boundingBox.inflate(MoodPolicy.THREAT_RANGE)
        val nearby = actor.level().getEntitiesOfClass(LivingEntity::class.java, box) { target ->
            Defense.isMonster(target, trainer) && target.isAlive && !target.isRemoved && !target.isInvisible &&
                target.uuid != trainer.uuid && target.uuid != actor.uuid &&
                target.distanceToSqr(trainer) <= MoodPolicy.THREAT_RANGE * MoodPolicy.THREAT_RANGE &&
                actor.distanceToSqr(target) <= 16 * 16 && actor.hasLineOfSight(target)
        }
        val threats = (nearby + listOfNotNull(recent)).distinctBy { it.uuid }
        val facing = trainer.lookAngle
        return threats.filter { target ->
            TrainerThreatPolicy.isBehind(facing.x, facing.z, target.x - trainer.x, target.z - trainer.z)
        }.minByOrNull { it.distanceToSqr(trainer) }
            ?: recent
            ?: nearby.minByOrNull { it.distanceToSqr(trainer) }
    }

    /** Shared by free partners and the ordered stay/follow pose. Never selects an attack. */
    fun senseMood(comforted: Boolean): PartnerMood {
        val memory = PartnerMind.feelings(actor)
        val now = actor.tickCount
        memory.observe(now, actor.pokemon.currentHealth, actor.distanceToSqr(trainer) >= 49)
        threat = findNearbyThreat()?.takeUnless { memory.reassured(now, it.uuid, trainer.lastHurtByMobTimestamp) }
        memory.watching = threat?.uuid
        val low = MoodPolicy.isLowHealth(actor.pokemon.currentHealth, actor.pokemon.maxHealth)
        if (trainer.hurtTime > 0) lastTrainerHurtTick = trainer.tickCount
        val hurt = trainer.tickCount - lastTrainerHurtTick <= MoodPolicy.HURT_MEMORY_TICKS
        val quiet = memory.soothed(now) || comforted && !memory.sad(now)
        return MoodPolicy.evaluate(threat != null, (low || memory.sad(now)) && !quiet, hurt && !quiet)
    }

    fun attend(next: PartnerMood) {
        reactToMood(next)
        if (next == PartnerMood.ANGRY) {
            threat?.takeIf { it.isAlive && !it.isInvisible }?.let { lookAt(it.eyePosition) }
        } else {
            val delta = trainer.eyePosition.subtract(actor.eyePosition)
            val yaw = AimGeometry.desiredOrientation(delta.x, delta.y, delta.z).yaw
            turn(trainer.eyePosition, delta, yaw, droop())
        }
    }

    private fun droop() = 32f + 4f * sin(actor.tickCount * 0.12f)

    private fun reactToMood(next: PartnerMood) {
        val previous = mood
        mood = next
        if (next != previous) stampAt = -1
        if (next == PartnerMood.CALM) return
        still = 0
        showNap(false)
        val now = actor.tickCount
        val hit = next == PartnerMood.ANGRY && threat != null && threat === trainer.lastHurtByMob &&
            reactedToHit != trainer.lastHurtByMobTimestamp
        val repeatDroop = next == PartnerMood.SAD && MoodPolicy.shouldReact(previous, next, now, lastReactionTick)
        if (previous != next || repeatDroop || hit && now - lastReactionTick >= 20) {
            lastReactionTick = now
            reactedToHit = trainer.lastHurtByMobTimestamp
            val angry = next == PartnerMood.ANGRY
            val clip = if (angry) "stamp" else "droop"
            val ref = "q.bedrock_stateful('companions_mood', '$clip')"
            // Swimmers and hovering partners have no ground to push against.
            val clips = if (actor.onGround()) setOf(ref) else MoodPolicy.moodClips(next) ?: return
            Viewers.playGesture(actor, clips, trainer)
            if (angry && actor.onGround()) stampAt = now + 9
            if (!actor.isSilent && (previous != next || hit)) {
                if (angry) trainer.playNotifySound(SoundEvents.WOLF_GROWL, SoundSource.NEUTRAL, 0.48f, 0.82f)
                else {
                    val species = actor.pokemon.species.resourceIdentifier
                    val cry = SoundEvent.createVariableRangeEvent(species.withPath("pokemon.${species.path}.cry"))
                    trainer.playNotifySound(cry, SoundSource.NEUTRAL, 0.42f, 0.68f)
                }
            }
        }
        // Contact on frame nine, owned by this attention span. No scheduled callback after an order.
        if (stampAt >= 0 && now >= stampAt) {
            stampAt = -1
            if (!actor.onGround()) return
            if (!actor.isSilent) trainer.playNotifySound(SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 0.42f, 1.15f)
            val foot = actor.position().add(actor.lookAngle.multiply(1.0, 0.0, 1.0).scale(actor.bbWidth * .38))
            trainer.serverLevel().sendParticles(ParticleTypes.POOF,
                foot.x, foot.y + .04, foot.z, 6, .16, .025, .16, .025)
        }
    }

    private fun greet(lookingAtFace: Boolean) {
        if (!eyeContact.update(actor.tickCount, lookingAtFace)) return
        // A small turn of the head makes the answer readable even on species without a happy clip.
        eyeTiltDirection = if (actor.id and 1 == 0) 1f else -1f
        eyeTiltUntil = actor.tickCount + 12
        // Animation still reads for silent partners. Cry is the small gesture; blink is optional per species.
        Viewers.playGesture(actor, setOf("blink", "cry"), trainer)
        reaction("infatuate_actorresidual")
    }

    fun called() {
        trainer.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.65f, 1.4f)
        trainer.serverLevel().sendParticles(ParticleTypes.NOTE,
            actor.x, actor.boundingBox.maxY, actor.z, 0, 0.35, 0.0, 0.0, 1.0)
    }

    /** Only celebrate an arrival or a completed handoff. Face the arc toward its viewer. */
    fun celebrate(delivery: Boolean) {
        if (delivery) dev.companions.work.WorkSounds.play(actor)
        if (!actor.isSilent) {
            Viewers.playGesture(actor, linkedSetOf(Gesture.HAPPY, "cry"), trainer)
        }
        val level = trainer.serverLevel()
        val top = actor.boundingBox.maxY
        val side = sideOffset()
        val width = actor.bbWidth.toDouble().coerceIn(0.72, 1.7)
        // Keep the face and the nameplate clear, even when the trainer is standing close.
        for (sign in -1..1 step 2) {
            val wing = side.scale(sign * width)
            if (delivery) {
                for (i in 0..2) {
                    val offset = wing.scale(0.68 + 0.14 * i)
                    level.sendParticles(ParticleTypes.END_ROD,
                        actor.x + offset.x, top - 0.24 - 0.09 * i * i,
                        actor.z + offset.z, 0, 0.0, 0.01, 0.0, 1.0)
                }
            }
            level.sendParticles(ParticleTypes.HEART,
                actor.x + wing.x * 0.78, top - 0.08, actor.z + wing.z * 0.78, 1, 0.0, 0.0, 0.0, 0.0)
        }
        trainer.playNotifySound(SoundEvents.ALLAY_ITEM_GIVEN, SoundSource.NEUTRAL, 0.5f, if (delivery) 1.3f else 1f)
    }

    /** Use the same native poses and trainer-only cues as ordered presence. */
    fun idleReaction(kind: Pastime) {
        val level = trainer.serverLevel()
        when (kind) {
            Pastime.NAP -> showNap(true)
            Pastime.ALERT -> reactToMood(PartnerMood.ANGRY)
            Pastime.PLAY -> BoredGames.show(trainer, actor)
            Pastime.VISIT -> {
                if (!Turn.take(actor, 24, Gesture.HAPPY)) return
                if (!actor.isSilent)
                    Viewers.playGesture(actor, linkedSetOf(Gesture.HAPPY, "cry"), trainer)
                reaction("infatuate_actorresidual")
            }
            Pastime.SNIFF -> {
                if (!Turn.take(actor, 16, "sniff")) return
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, actor.x, actor.eyeY, actor.z,
                    4, 0.20, 0.12, 0.20, 0.0)
                trainer.playNotifySound(SoundEvents.FOX_SNIFF, SoundSource.NEUTRAL, 0.4f, 1.3f)
            }
            Pastime.BEE -> Unit
            Pastime.WARM -> {
                // The sleep pose gives grounded bodies a visible settle without moving their hitbox.
                if (actor.onGround() && actor.getCurrentPoseType() == PoseType.STAND) showNap(true)
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    actor.x, actor.eyeY, actor.z, 2, 0.05, 0.05, 0.05, 0.01)
            }
            Pastime.WATCH, Pastime.FETCH -> Unit
        }
    }

    fun release() {
        showNap(false)
        still = 0
        napAt = 0
        preNapDone = false
        preNapLookUntil = -1
        eyeContact.update(actor.tickCount, false)
        eyeTiltUntil = -1
        mood = PartnerMood.CALM
        stampAt = -1
        threat = null
        val ours = attention ?: return
        attention = null
        if (!actor.isRemoved && actor.brain.isMemoryValue(MemoryModuleType.LOOK_TARGET, ours)) {
            actor.brain.eraseMemory(MemoryModuleType.LOOK_TARGET)
        }
    }

    /** Check the trainer's sight line five times per second. Let navigation steer while walking. */
    fun besideTrainer() {
        if (actor.distanceToSqr(trainer) > 16 * 16) return release()
        if (actor.distanceTo(trainer) > 5.0 + actor.bbWidth / 2) {
            val next = if (actor.tickCount % 4 == 0) senseMood(false) else mood
            if (next == PartnerMood.CALM) release() else attend(next)
            return
        }
        if (trainer.hurtTime > 0) lastTrainerHurtTick = trainer.tickCount
        val checkTick = if (mood == PartnerMood.CALM) still % 4 == 0 else actor.tickCount % 4 == 0
        if (checkTick) {
            if (!actor.hasLineOfSight(trainer)) return release()
            val nextMood = senseMood(comforted = false)
            reactToMood(nextMood)
            if (nextMood == PartnerMood.ANGRY) {
                focus = threat?.eyePosition ?: trainer.eyePosition
            } else {
                val direction = trainer.lookAngle
                // Measure from the start of the pause so even a slow walk counts. A partner that already sleeps
                // does not mind a turned head or a few steps, only a trainer that walks away.
                val walked = restingSpot.distanceToSqr(trainer.position()) > (if (napping) 6.25 else 0.04)
                if (still == 0 || walked || !napping && anchor.dot(direction) < 0.985) {
                    restingSpot = trainer.position()
                    anchor = direction
                    still = 0
                    napAt = rollNapDelay()
                    preNapDone = false
                    preNapLookUntil = -1
                }
                val eye = trainer.eyePosition
                val hit = trainer.pick(RangePolicy.TRAINER_AIM_RANGE, 1f, false).location
                val meetsEyes = actor.boundingBox.inflate(0.12).clip(eye, hit).isPresent
                if (nextMood == PartnerMood.CALM) greet(meetsEyes)
                if (!napping && actor.tickCount >= preNapLookUntil) {
                    focus = if (meetsEyes) eye else clipBlock(actor, actor.eyePosition, hit).location
                }
            }
        }
        if (mood == PartnerMood.CALM) {
            if (napAt <= 0) napAt = rollNapDelay()
            still++
            // Keep swimmers and fliers in their native poses. Only grounded, idle partners settle.
            val grounded = actor.onGround() && actor.getCurrentPoseType() == PoseType.STAND
            val preNapAt = (napAt - MoodPolicy.PRE_NAP_LEAD_TICKS).coerceAtLeast(160)
            if (grounded && !preNapDone && still >= preNapAt && still < napAt) {
                preNapDone = true
                val chosen = MoodPolicy.pickPreNapIdle(lastPreNap, actor.random.nextInt())
                lastPreNap = chosen
                performPreNap(chosen)
            }
            showNap(still >= napAt && grounded)
        } else if (!checkTick) reactToMood(mood)
        val delta = focus.subtract(actor.eyePosition)
        val desired = AimGeometry.desiredOrientation(delta.x, delta.y, delta.z)
        val pitch = when (mood) {
            PartnerMood.ANGRY -> (desired.pitch - 8f).coerceIn(-35f, 35f)
            PartnerMood.SAD -> droop()
            PartnerMood.CALM -> {
                // Ease into the nap. The head dip also works on rigs with no sleep pose.
                val rest = ((still - (napAt - 16)) / 16f).coerceIn(0f, 1f)
                desired.pitch * (1 - rest) + (22f + 4f * sin(still * 0.10f)) * rest
            }
        }
        val tilt = if (actor.tickCount < eyeTiltUntil) eyeTiltDirection * 12f else 0f
        turn(focus, delta, desired.yaw + tilt, pitch)
    }

    fun lookAt(point: Vec3) {
        val delta = point.subtract(actor.eyePosition)
        val desired = AimGeometry.desiredOrientation(delta.x, delta.y, delta.z)
        turn(point, delta, desired.yaw, desired.pitch.coerceIn(-35f, 35f))
    }

    private fun turn(focus: Vec3, delta: Vec3, yaw: Float, pitch: Float) {
        val bodyStep = if (mood == PartnerMood.ANGRY) 14f else 9f
        val headStep = if (mood == PartnerMood.ANGRY) 22f else 16f
        val body = AimGeometry.stepAngle(actor.yBodyRot, yaw, bodyStep)
        val head = AimGeometry.stepAngle(actor.yHeadRot, yaw, headStep)
        actor.yRot = body
        actor.yBodyRot = body
        actor.yHeadRot = body + AimGeometry.angleDiff(body, head).coerceIn(-55f, 55f)
        actor.xRot += (pitch - actor.xRot).coerceIn(-9f, 9f)
        val targetY = actor.eyeY - delta.horizontalDistance() * tan(Math.toRadians(pitch.toDouble()))
        if (actor.tickCount % 4 == 1) {
            val tracker = BlockPosTracker(Vec3(focus.x, targetY, focus.z))
            attention = tracker
            actor.brain.setMemoryWithExpiry(MemoryModuleType.LOOK_TARGET, tracker, 5L)
        }
        actor.lookControl.setLookAt(focus.x, targetY, focus.z, 12f, 4f)
    }
}
