package dev.companions

import com.bedrockk.molang.runtime.MoLangRuntime
import com.cobblemon.mod.common.api.molang.MoLangFunctions.setup
import com.cobblemon.mod.common.client.ClientMoLangFunctions.setupClient
import com.cobblemon.mod.common.client.particle.BedrockParticleOptionsRepository
import com.cobblemon.mod.common.client.particle.ParticleStorm
import com.cobblemon.mod.common.client.render.models.blockbench.animation.PrimaryAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockAnimationRepository
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.blaze3d.platform.InputConstants
import dev.companions.action.MoveCatalog
import dev.companions.spectacle.AttackHold
import dev.companions.spectacle.AuraSphere
import dev.companions.spectacle.ChargeUp
import dev.companions.spectacle.FlameShow
import dev.companions.spectacle.RetimedClips
import dev.companions.spectacle.Stage
import dev.companions.spectacle.Scenes
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import org.lwjgl.glfw.GLFW
import org.slf4j.LoggerFactory
import java.util.UUID
import kotlin.math.*

private val log = LoggerFactory.getLogger("companions/client")
private val diagnostics = java.lang.Boolean.getBoolean("companions.trace")
private val SNOWSTORM_STREAM = ResourceLocation.fromNamespaceAndPath("companions", "flamethrower_stream")
private val SNOWSTORM_ACTOR = ResourceLocation.fromNamespaceAndPath("cobblemon", "flamethrower_actor")

/** Our own Flamethrower clip for a species. It goes on top of the idle pose. */
private fun ownMotion(speciesPath: String) =
    BedrockAnimationRepository.tryGetAnimation("companions_$speciesPath", "animation.companions_$speciesPath.flamethrower")

private fun fallbackMotion(speciesPath: String) =
    BedrockAnimationRepository.tryGetAnimation(speciesPath, "animation.$speciesPath.special")
        ?: BedrockAnimationRepository.tryGetAnimation(speciesPath, "animation.$speciesPath.cry")

/** The clip of this body alone, or else the breath that we fitted to it, when Cobblemon has no special one. */
private fun addedMotion(speciesPath: String) = ownMotion(speciesPath) ?: RetimedClips.of(MOVE, speciesPath)?.takeIf {
    BedrockAnimationRepository.tryGetAnimation(speciesPath, "animation.$speciesPath.special") == null
}

private class Visual(val level: ClientLevel, var frame: CastFrame, mc: Minecraft) {
    private val playback = Playback()
    private val sound = FieldSoundController(mc)
    private var phase: Phase = frame.phase
    private var phaseAge: Int = frame.phaseAge
    private var pose: PosableState? = null
    private var clip: BedrockActiveAnimation? = null
    private var primary: PrimaryAnimation? = null
    private var flash = false
    private var contact = false
    private var disposed = false
    private var lastAnchor = ""
    private var lastEnd: Vec3 = frame.end
    private var lastOrigin: Vec3? = null
    private var actorStorm: ParticleStorm? = null
    private val drawn get() = show != null && Stage.enabled
    private val show = if (frame.moveId == MOVE) FlameShow(level) { drawnMouth() }.also { Stage.add(it) } else null

    private fun drawnMouth() = pose?.locatorStates?.let { it["special"] ?: it["mouth"] }?.getOrigin()

    fun receive(next: CastFrame) {
        if (next.totalAge < frame.totalAge || next.actorUuid != frame.actorUuid || next.actorId != frame.actorId) return
        if (!next.end.lengthSqr().isFinite()) return
        val phaseChanged = next.phase != phase
        frame = next
        lastEnd = next.end
        phase = next.phase
        if (phaseChanged) phaseAge = next.phaseAge
        if (playback.update(next.phase, next.phaseAge, next.totalAge, next.canceled, next.contact)) {
            flash = true
        }
        if (next.canceled) {
            dispose()
        }
    }

    fun dispose(finished: Boolean = false) {
        if (disposed) return
        disposed = true
        actorStorm?.let { it.stopped = true; it.remove() }
        actorStorm = null
        stopClip()
        clip = null
        pose = null
        show?.stop()
        if (finished) sound.finish(lastOrigin) else sound.cancel(lastOrigin)
    }

    private fun stopClip() {
        clip?.let { pose?.activeAnimations?.remove(it) }
        pose?.let { if (primary != null && it.primaryAnimation === primary) it.primaryAnimation = null }
        primary = null
    }

    private fun actor(): LivingEntity? = (level.getEntity(frame.actorId) as? LivingEntity)?.takeIf {
        it.uuid == frame.actorUuid && !it.isRemoved && it.isAlive && !it.isInvisible
    }

    private fun ensureAnimation(actor: LivingEntity) {
        if (actor !is PokemonEntity || clip != null || (phase != Phase.CHARGE && phase != Phase.FIRE)) return
        val current = actor.delegate as? PosableState ?: return
        if (current !== pose) {
            stopClip()
            clip = null
            pose = current
        }
        if (current.currentModel == null) return
        val species = actor.pokemon.species.resourceIdentifier.path
        val own = addedMotion(species)
        val anim = own ?: fallbackMotion(species)
        if (anim != null) {
            val elapsedTicks = if (phase == Phase.CHARGE) {
                phaseAge.coerceIn(0, Timing.CHARGE_TICKS)
            } else {
                Timing.CHARGE_TICKS + phaseAge.coerceIn(0, Timing.FIRE_TICKS)
            }
            val active = BedrockActiveAnimation(anim)
            if (own != null) current.addActiveAnimation(active)
            else {
                // Cobblemon's attack clips already hold the whole pose. On top of the idle one they would bend the neck twice.
                val whole = PrimaryAnimation(active, { t -> minOf(1f, t * 8, (1 - t) * 8).coerceAtLeast(0f) }, setOf("look"), false)
                current.addPrimaryAnimation(whole)
                primary = whole
            }
            active.startedSeconds -= elapsedTicks / 20f
            clip = active
            if (diagnostics) log.info("FieldLab animation attached species={} phase={} phaseAge={}", species, phase, phaseAge)
        }
    }

    private fun mouthInfo(actor: LivingEntity): Triple<Vec3, String, Double> {
        if (actor !is PokemonEntity) {
            val p = actor.eyePosition.add(0.0, -0.25, 0.0).add(actor.lookAngle.scale(0.45))
            return Triple(p, "player", actor.lookAngle.dot(lastEnd.subtract(p).normalize()))
        }
        val current = actor.delegate as? PosableState
        if (current !== pose && pose != null) {
            stopClip()
            clip = null
            pose = current
        }
        for (anchor in listOf("special", "mouth")) {
            val wrapper = current?.locatorStates?.get(anchor) ?: continue
            val point = wrapper.getOrigin()
            if (point.distanceToSqr(actor.eyePosition) < 4.5) {
                val toTarget = lastEnd.subtract(point).let { if (it.lengthSqr() > 1e-6) it.normalize() else actor.lookAngle }
                val mouthFwd = wrapper.matrix.transformDirection(Vector3f(0f, 0f, -1f)).let {
                    Vec3(it.x.toDouble(), it.y.toDouble(), it.z.toDouble())
                }.let { if (it.lengthSqr() > 1e-6) it.normalize() else actor.lookAngle }
                if (diagnostics && anchor != lastAnchor) log.info("FieldLab anchor={}", anchor)
                lastAnchor = anchor
                return Triple(point, anchor, mouthFwd.dot(toTarget))
            }
        }
        if (diagnostics && lastAnchor != "fallback") log.warn("FieldLab missing locator, using eye fallback")
        lastAnchor = "fallback"
        val fallback = actor.eyePosition.add(actor.lookAngle.scale(0.22))
        return Triple(fallback, "fallback", actor.lookAngle.dot(lastEnd.subtract(fallback).normalize()))
    }

    private fun spawnActorSnowstorm(actor: LivingEntity) {
        if (actorStorm != null || actor !is PokemonEntity || frame.moveId != MOVE || drawn) return
        val effect = BedrockParticleOptionsRepository.getEffect(SNOWSTORM_STREAM)
            ?: BedrockParticleOptionsRepository.getEffect(SNOWSTORM_ACTOR)
            ?: return
        val effectId = effect.id
        val state = actor.delegate as? PosableState ?: return
        val rootMatrix = state.locatorStates["root"] ?: return
        val locatorName = listOf("special", "mouth").firstOrNull { state.locatorStates.containsKey(it) } ?: return
        val locatorMatrix = state.locatorStates[locatorName] ?: return
        try {
            val emitterMatrix = effect.emitter.space.initializeEmitterMatrix(rootMatrix, locatorMatrix)
            val runtime = MoLangRuntime().setup().setupClient()
            runtime.environment.query.addFunction("entity") { state.runtime.environment.query }
            val storm = ParticleStorm(
                effect = effect,
                emitterSpaceMatrix = emitterMatrix,
                attachedMatrix = locatorMatrix,
                world = level,
                runtime = runtime,
                sourceVelocity = { actor.deltaMovement },
                sourceAlive = { !disposed && phase == Phase.FIRE && !actor.isRemoved },
                sourceVisible = { !actor.isInvisible },
                targetPos = { lastEnd },
                entity = actor,
            )
            storm.spawn()
            // Warm the emitter immediately so the opening FIRE frames show flames leaving the mouth
            // instead of waiting for later client particle ticks.
            repeat(2) { storm.tick() }
            actorStorm = storm
            if (diagnostics) log.info("FieldLab snowstorm_actor spawned effect={} locator={}", effectId, locatorName)
        } catch (e: Exception) {
            if (diagnostics) log.warn("FieldLab snowstorm_actor failed, using particle fallback: {}", e.message)
        }
    }

    fun tick(client: Minecraft): Boolean {
        if (disposed || client.level !== level || playback.ended || phase == Phase.DONE) return false
        val actor = actor()
        if (actor == null) {
            val loaded = level.getEntity(frame.actorId)
            if (loaded != null && (loaded.uuid != frame.actorUuid || !loaded.isAlive)) return false
            dispose()
            return false
        }

        if (actor is PokemonEntity && (phase == Phase.AIM || phase == Phase.CHARGE || phase == Phase.FIRE) && actor.yHeadRot.isFinite()) {
            // Stationary mobs do not receive yBodyRot updates from the server, so BodyRotationControl
            // lets the body lag up to ~75 deg behind the head. Mirror the server-smoothed head yaw.
            actor.setYBodyRot(actor.yHeadRot)
        }

        if (phase == Phase.CHARGE || phase == Phase.FIRE) ensureAnimation(actor)

        val (start, anchorName, mouthDot) = mouthInfo(actor)
        lastOrigin = start
        val hit = clipBlock(actor, start, frame.end)
        val end = if (hit.type == net.minecraft.world.phys.HitResult.Type.MISS) frame.end else hit.location
        lastEnd = end

        if (diagnostics && (phaseAge % 4 == 0 || phase == Phase.FIRE && phaseAge == 0)) {
            log.info(
                "FieldLab client phase={} pAge={} anchor={} bodyYaw={} headYaw={} pitch={} mouthDot={} storm={}",
                phase, phaseAge, anchorName,
                String.format(java.util.Locale.ROOT, "%.1f", actor.yBodyRot),
                String.format(java.util.Locale.ROOT, "%.1f", actor.yHeadRot),
                String.format(java.util.Locale.ROOT, "%.1f", actor.xRot),
                String.format(java.util.Locale.ROOT, "%.3f", mouthDot),
                actorStorm != null,
            )
        }

        val length = end.distanceTo(start)
        val axis = if (length > 1e-4) end.subtract(start).normalize() else actor.lookAngle
        val side = axis.cross(if (abs(axis.y) < 0.99) Vec3(0.0, 1.0, 0.0) else Vec3(1.0, 0.0, 0.0)).normalize()
        val up = side.cross(axis)

        if (frame.moveId == MOVE) {
            sound.updatePhase(phase, start) { if (!disposed) lastOrigin else null }
            show?.update(phase, actor.position(), actor.bbWidth.toDouble(), start, end, frame.power)
        }

        when (phase) {
            Phase.CHARGE -> {
                if (frame.moveId == MOVE && phaseAge % 2 == 0 && length in 0.01..16.0) {
                    repeat(2) {
                        val angle = phaseAge * 0.95 + it * PI
                        val r = (0.12 - 0.01 * phaseAge).coerceAtLeast(0.04)
                        val d = side.scale(r * cos(angle)).add(up.scale(r * sin(angle)))
                        val p = start.add(axis.scale(0.14)).add(d)
                        level.addParticle(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, axis.x * 0.03, axis.y * 0.03, axis.z * 0.03)
                    }
                }
            }
            Phase.FIRE -> {
                if (frame.moveId == MOVE) {
                    spawnActorSnowstorm(actor)
                    // Use vanilla flame sprites only as a fallback when Snowstorm is unavailable;
                    // otherwise they clash visually and linger mid-air after cancel.
                    if (!drawn && actorStorm == null && length in 0.01..16.0) {
                        for (s in Jet.sample(Phase.FIRE, phaseAge, 22)) {
                            val p = start.add(axis.scale(s.along * length)).add(side.scale(s.across)).add(up.scale(s.up))
                            level.addParticle(
                                if (s.hot) ParticleTypes.FLAME else ParticleTypes.SMALL_FLAME,
                                p.x, p.y, p.z,
                                axis.x * 0.06, axis.y * 0.06, axis.z * 0.06,
                            )
                        }
                    }
                    if (flash && !contact && end.distanceToSqr(frame.end) < 0.85) {
                        contact = true
                        val normal = if (frame.hitNormal.lengthSqr() > 0.1) frame.hitNormal.normalize() else axis.scale(-1.0)
                        show?.hit(end, normal)
                        sound.playImpact(Phase.FIRE, end)
                    }
                } else {
                    // Utility Cut safe visual cue.
                    if (phaseAge % 2 == 0) {
                        level.addParticle(ParticleTypes.SWEEP_ATTACK, end.x, end.y, end.z, 0.0, 0.0, 0.0)
                    }
                }
                flash = false
            }
            Phase.REST -> {
                actorStorm?.let { it.stopped = true; it.remove() }
                actorStorm = null
                if (frame.moveId == MOVE) {
                    if (phaseAge % 2 == 0) {
                        level.addParticle(ParticleTypes.SMOKE, start.x, start.y, start.z, 0.0, 0.03, 0.0)
                    }
                    if (contact && phaseAge % 2 == 0) {
                        level.addParticle(ParticleTypes.SMOKE, end.x, end.y, end.z, 0.0, 0.05, 0.0)
                    }
                }
            }
            else -> Unit
        }
        phaseAge++
        return true
    }
}

class FieldClient : ClientModInitializer {
    private val visuals = mutableMapOf<UUID, Visual>()
    private val ended = mutableMapOf<UUID, Long>()
    private var tick = 0L
    private var sequence = 0L
    private var checked = false
    private var holding = false
    private var voiceBridge: VoiceInput? = null
    private lateinit var firstSteps: FirstSteps

    /** The server only starts our clip for an official move, so a canceled one would finish its gesture without an effect. */
    private fun stopOwnMotion(actor: PokemonEntity?, move: String) {
        val state = actor?.delegate as? PosableState ?: return
        val group = "companions_${actor.pokemon.species.showdownId()}"
        val ours = listOfNotNull(
            BedrockAnimationRepository.tryGetAnimation(group, "animation.$group.$move"),
            RetimedClips.of(move, actor.pokemon.species.showdownId()),
        )
        state.activeAnimations.removeIf { it is BedrockActiveAnimation && it.animation in ours }
    }

    override fun onInitializeClient() {
        PartnerBreath.register()
        PartnerFootfalls.register()
        PartnerSwimGestures.register()
        SurfWake.register()
        PartnerFindArrow.register()
        PartnerStatusHints.register()
        CaveEcho.register()
        VoiceHud.register()
        PartnerCard.register()
        dev.companions.settings.Settings.load()
        voiceBridge = VoiceInput(FabricLoader.getInstance().gameDir)
        firstSteps = FirstSteps(FabricLoader.getInstance().configDir)
        fun key(id: String, code: Int) = KeyBindingHelper.registerKeyBinding(
            KeyMapping("key.companions.$id", InputConstants.Type.KEYSYM, code, "category.companions")
        )
        // Non-conflicting defaults with Cobblemon (R, M, O, Up, Down, LAlt) and Vanilla.
        val orderKey = key("train", GLFW.GLFW_KEY_G)
        val stopKey = key("stop", GLFW.GLFW_KEY_BACKSPACE)
        val selectKey = key("select", GLFW.GLFW_KEY_H)
        val voiceKey = key("voice", GLFW.GLFW_KEY_V)

        ClientPlayNetworking.registerGlobalReceiver(CastFrame.TYPE) { message, ctx ->
            val client = ctx.client()
            val world = client.level ?: return@registerGlobalReceiver
            AimPreview.receive(world, message)
            AttackHold.receive(message)
            if (message.moveId == SurfCourse.ID) {
                SurfWake.receive(world, message)
                return@registerGlobalReceiver
            }
            ChargeUp.receive(world, message)
            // Cobblemon plays the official pose and audio. Only the discharge needs the field contact packet.
            if (MoveCatalog.get(message.moveId)?.officialEffect == true) {
                if (message.moveId == "thunderbolt" || message.moveId == "thunder") Stage.thunder(world, message)
                if (message.moveId == "shadowball") Stage.shadow(world, message)
                if (message.moveId == AuraSphere.MOVE) Stage.aura(world, message)
                Scenes.receive(world, message)
                if (message.canceled) stopOwnMotion(world.getEntity(message.actorId) as? PokemonEntity, message.moveId)
                return@registerGlobalReceiver
            }
            if (message.canceled || message.phase == Phase.DONE) {
                visuals.remove(message.action)?.dispose(finished = !message.canceled)
                ended[message.action] = tick + 100
            } else if (message.action !in ended && message.end.lengthSqr().isFinite()) {
                visuals.getOrPut(message.action) { Visual(world, message, client) }.receive(message)
            }
        }

        WorldRenderEvents.LAST.register(Stage::paint)
        Scenes.register()
        AimPreview.register()
        ChargeUp.register()
        PartnerDance.register()

        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (!checked && mc.overlay == null && mc.screen != null) {
                checked = true
                val snowReady = BedrockParticleOptionsRepository.getEffect(SNOWSTORM_STREAM) != null ||
                    BedrockParticleOptionsRepository.getEffect(SNOWSTORM_ACTOR) != null
                val soundsReady = CompanionsSounds.ALL.all { mc.soundManager.getSoundEvent(it.location) != null }
                log.info(
                    "FieldLab clip={} snowstorm={} soundsReady={}",
                    if (ownMotion("charmeleon") != null && ownMotion("charizard") != null) "ready" else "missing",
                    snowReady,
                    soundsReady,
                )
            }
            Stage.tick(mc)
            firstSteps.tick(mc)
            if (!mc.isPaused) {
                tick++
                ended.entries.removeIf { it.value <= tick }
                visuals.entries.removeIf { (id, v) ->
                    if (v.tick(mc)) false else { v.dispose(); ended[id] = tick + 100; true }
                }
            }
            if (mc.player == null || !ClientPlayNetworking.canSend(DirectOrder.TYPE)) {
                AimPreview.setHeld(false)
                return@register
            }
            AimPreview.setHeld(orderKey.isDown && mc.screen == null)

            // Push-to-talk strictly while holding V with no GUI open.
            val bridge = voiceBridge
            if (bridge != null && mc.screen == null) {
                if (voiceKey.isDown && !bridge.isRecording()) {
                    bridge.startPtt()
                } else if (!voiceKey.isDown && bridge.isRecording()) {
                    bridge.stopPtt { res ->
                        if (ClientPlayNetworking.canSend(DirectOrder.TYPE)) {
                            ClientPlayNetworking.send(
                                DirectOrder(
                                    sequence = ++sequence,
                                    kind = OrderPacketKind.TEXT_OR_VOICE_ORDER,
                                    text = res.text,
                                    confidence = res.confidence,
                                    fromVoice = true,
                                )
                            )
                        }
                    }
                }
            } else if (bridge != null && bridge.isRecording()) {
                bridge.stopPtt { }
            }

            // A closed key or an open screen both let go, so a move can never stay charged behind a menu.
            if (holding && !(orderKey.isDown && mc.screen == null)) {
                holding = false
                ClientPlayNetworking.send(DirectOrder(++sequence, OrderPacketKind.RELEASE_PRIMARY))
            }
            if (mc.screen != null) return@register
            var cancel = false
            var cast = false
            var cycle = false
            while (stopKey.consumeClick()) cancel = true
            while (orderKey.consumeClick()) cast = true
            while (selectKey.consumeClick()) cycle = true
            when {
                cancel -> ClientPlayNetworking.send(DirectOrder(++sequence, OrderPacketKind.CANCEL))
                cycle -> ClientPlayNetworking.send(DirectOrder(++sequence, OrderPacketKind.CYCLE_PARTNER))
                cast -> {
                    ClientPlayNetworking.send(DirectOrder(++sequence, OrderPacketKind.TRIGGER_PRIMARY))
                    if (orderKey.isDown) {
                        holding = true
                        ClientPlayNetworking.send(DirectOrder(++sequence, OrderPacketKind.HOLD_PRIMARY))
                    }
                }
            }
        }

        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            visuals.values.forEach { it.dispose() }
            visuals.clear()
            ended.clear()
            sequence = 0
            holding = false
        }
    }
}
