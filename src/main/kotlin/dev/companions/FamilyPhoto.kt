package dev.companions

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.Mth
import net.minecraft.world.entity.ai.behavior.EntityTracker
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Pure formation and pose rules for a family photo (zero Minecraft entity state). */
object FamilyPhotoPolicy {
    const val GATHER_LIMIT_TICKS = 80
    const val POSE_TICKS = 60
    const val ARRIVAL_DISTANCE = 1.2
    const val BASE_DISTANCE = 3.2
    const val SLOT_SPACING = 1.25
    const val ARC_CURVE = 0.22

    data class Offset(val x: Double, val z: Double)

    /**
     * Arranges [count] partners in a gentle forward arc facing the camera yaw (Minecraft degrees: 0 = +Z, 90 = -X).
     * Evenly spaced side-by-side so 1..6 partners fit cleanly inside the trainer's frame.
     */
    fun formationOffsets(count: Int, yawDegrees: Float): List<Offset> {
        if (count <= 0) return emptyList()
        val rad = Math.toRadians(yawDegrees.toDouble())
        val forwardX = -sin(rad)
        val forwardZ = cos(rad)
        val rightX = -forwardZ
        val rightZ = forwardX
        val center = (count - 1) / 2.0
        return List(count) { i ->
            val lateral = (i - center) * SLOT_SPACING
            val curveBack = abs(i - center) * ARC_CURVE
            val dist = BASE_DISTANCE - curveBack
            Offset(
                x = forwardX * dist + rightX * lateral,
                z = forwardZ * dist + rightZ * lateral,
            )
        }
    }

    /** Picks an expressive universal gesture from [Gesture] so partners never share identical stiff timing. */
    fun poseClip(index: Int, natureId: String): String {
        val n = natureId.lowercase()
        return when {
            n in setOf("jolly", "naive", "hasty", "quirky") -> Gesture.DANCE
            n in setOf("timid", "bashful", "modest", "calm", "gentle", "quiet") -> Gesture.CURIOUS
            index % 3 == 1 -> Gesture.CURIOUS
            index % 3 == 2 -> Gesture.DANCE
            else -> Gesture.HAPPY
        }
    }

    /** Horizontal yaw (Minecraft degrees) for an entity at (fromX, fromZ) to look straight at (toX, toZ). */
    fun lookYawDegrees(fromX: Double, fromZ: Double, toX: Double, toZ: Double): Float {
        val dx = toX - fromX
        val dz = toZ - fromZ
        return (Math.toDegrees(atan2(-dx, dz))).toFloat()
    }
}

/**
 * "Smile!" All nearby sent-out partners gather in a semi-circle in front of the trainer,
 * look at the camera and hold a pose for three seconds (60 ticks).
 */
object FamilyPhoto {
    enum class Stage { GATHERING, POSING }

    private data class Member(
        val actor: PokemonEntity,
        val slot: Vec3,
        val pose: String,
    )

    private class PhotoSession(
        val trainer: ServerPlayer,
        val members: MutableList<Member>,
        var stage: Stage = Stage.GATHERING,
        var age: Int = 0,
        var poseAge: Int = 0,
    )

    private val sessions = mutableMapOf<UUID, PhotoSession>()
    private var registered = false

    fun register() {
        if (registered) return
        registered = true
        ServerTickEvents.START_SERVER_TICK.register { tickStart() }
        ServerTickEvents.END_SERVER_TICK.register { tickEnd() }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> stop(handler.player) }
        ServerLifecycleEvents.SERVER_STOPPED.register { clear() }
    }

    fun isActive(actor: PokemonEntity): Boolean =
        sessions.values.any { session -> session.members.any { it.actor === actor } }

    fun hasSession(trainer: ServerPlayer): Boolean = trainer.uuid in sessions

    fun isPosing(trainer: ServerPlayer): Boolean = sessions[trainer.uuid]?.stage == Stage.POSING

    /** Starts a family photo with all ready sent-out partners in range. Returns 1 if started, 0 if refused. */
    fun start(trainer: ServerPlayer): Int {
        if (!trainer.isAlive || trainer.isRemoved || trainer.isSpectator) return 0
        val out = Cobblemon.storage.getParty(trainer).mapNotNull { it.entity }
            .filter { it.isAlive && !it.isRemoved && it.level() === trainer.level() }
        if (out.isEmpty()) {
            trainer.displayClientMessage(Component.translatable("msg.companions.send_out_first"), true)
            return 0
        }
        val ready = out.filter {
            PartnerOrder.ready(trainer, it) && it.distanceTo(trainer) <= RangePolicy.PARTNER_CONTROL_RANGE
        }.sortedBy { it.distanceToSqr(trainer) }
        if (ready.isEmpty()) {
            trainer.displayClientMessage(Component.translatable("msg.companions.partner.come_closer"), true)
            return 0
        }

        stop(trainer)
        val offsets = FamilyPhotoPolicy.formationOffsets(ready.size, trainer.yRot)
        val origin = trainer.position()
        val holdTicks = FamilyPhotoPolicy.GATHER_LIMIT_TICKS + FamilyPhotoPolicy.POSE_TICKS + 10
        val members = ready.mapIndexed { idx, actor ->
            HideBehind.yieldToOrder(actor)
            PartnerMind.yieldToOrder(actor)
            Turn.hold(actor, holdTicks)
            val off = offsets[idx]
            val slot = Vec3(origin.x + off.x, origin.y, origin.z + off.z)
            val pose = FamilyPhotoPolicy.poseClip(idx, actor.pokemon.nature.name.path)
            Member(actor, slot, pose)
        }.toMutableList()

        val session = PhotoSession(trainer, members)
        sessions[trainer.uuid] = session
        trainer.displayClientMessage(Component.translatable("msg.companions.partner.photo_gather"), true)
        return 1
    }

    fun stop(trainer: ServerPlayer) {
        val removed = sessions.remove(trainer.uuid) ?: return
        release(removed)
    }

    fun clear() {
        sessions.values.forEach(::release)
        sessions.clear()
    }

    private fun release(session: PhotoSession) {
        for (m in session.members) {
            if (!m.actor.isRemoved) {
                m.actor.navigation.stop()
                m.actor.brain.eraseMemory(MemoryModuleType.LOOK_TARGET)
            }
            Turn.done(m.actor)
        }
    }

    private fun tickStart() {
        val it = sessions.entries.iterator()
        while (it.hasNext()) {
            val session = it.next().value
            if (!session.trainer.isAlive || session.trainer.isRemoved || session.trainer.isSpectator) {
                release(session)
                it.remove()
                continue
            }
            session.members.removeIf { m ->
                val drop = !PartnerOrder.ready(session.trainer, m.actor) ||
                    m.actor.distanceTo(session.trainer) > RangePolicy.PARTNER_CONTROL_RANGE + 4.0
                if (drop) Turn.done(m.actor)
                drop
            }
            if (session.members.isEmpty()) {
                it.remove()
                continue
            }
            if (session.stage == Stage.POSING) {
                val tracker = EntityTracker(session.trainer, true)
                for (m in session.members) {
                    m.actor.brain.setMemory(MemoryModuleType.LOOK_TARGET, tracker)
                }
            }
        }
    }

    private fun tickEnd() {
        val it = sessions.entries.iterator()
        while (it.hasNext()) {
            val session = it.next().value
            session.age++
            when (session.stage) {
                Stage.GATHERING -> {
                    var allArrived = true
                    for (m in session.members) {
                        val dx = m.slot.x - m.actor.x
                        val dz = m.slot.z - m.actor.z
                        val dist = kotlin.math.hypot(dx, dz)
                        if (dist > FamilyPhotoPolicy.ARRIVAL_DISTANCE) {
                            allArrived = false
                            PartnerOrder.passTrainer(m.actor, session.trainer)
                            if (m.actor.navigation.isDone || session.age % 10 == 1) {
                                m.actor.navigation.moveTo(m.slot.x, m.slot.y, m.slot.z, 1.15)
                            }
                        } else {
                            m.actor.navigation.stop()
                            faceCamera(m.actor, session.trainer)
                        }
                    }
                    if (allArrived || session.age >= FamilyPhotoPolicy.GATHER_LIMIT_TICKS) {
                        beginPose(session)
                    }
                }
                Stage.POSING -> {
                    session.poseAge++
                    for (m in session.members) {
                        m.actor.navigation.stop()
                        faceCamera(m.actor, session.trainer)
                    }
                    if (session.poseAge >= FamilyPhotoPolicy.POSE_TICKS) {
                        val level = session.trainer.serverLevel()
                        level.playSound(
                            null,
                            session.trainer.x, session.trainer.y, session.trainer.z,
                            SoundEvents.UI_BUTTON_CLICK.value(),
                            SoundSource.PLAYERS,
                            0.55f,
                            1.35f,
                        )
                        release(session)
                        it.remove()
                    }
                }
            }
        }
    }

    private fun beginPose(session: PhotoSession) {
        session.stage = Stage.POSING
        session.poseAge = 0
        val trainer = session.trainer
        val level = trainer.serverLevel()
        trainer.displayClientMessage(Component.translatable("msg.companions.partner.photo_pose"), true)
        level.playSound(
            null,
            trainer.x, trainer.y, trainer.z,
            SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS,
            0.7f,
            1.25f,
        )
        for ((idx, m) in session.members.withIndex()) {
            m.actor.navigation.stop()
            faceCamera(m.actor, trainer)
            val clips = if (idx == 0 && !m.actor.isSilent) linkedSetOf(m.pose, "cry") else linkedSetOf(m.pose)
            Viewers.playGesture(m.actor, clips, trainer)
            level.sendParticles(
                trainer, ParticleTypes.HAPPY_VILLAGER, false,
                m.actor.x, m.actor.boundingBox.maxY + 0.25, m.actor.z,
                3, 0.25, 0.15, 0.25, 0.0,
            )
        }
    }

    private fun faceCamera(actor: PokemonEntity, trainer: ServerPlayer) {
        val eye = trainer.eyePosition
        actor.lookControl.setLookAt(eye.x, eye.y, eye.z, 45f, 45f)
        val yaw = FamilyPhotoPolicy.lookYawDegrees(actor.x, actor.z, eye.x, eye.z)
        actor.yRot = Mth.rotLerp(0.45f, actor.yRot, yaw)
        actor.yBodyRot = actor.yRot
        actor.yHeadRot = actor.yRot
    }
}
