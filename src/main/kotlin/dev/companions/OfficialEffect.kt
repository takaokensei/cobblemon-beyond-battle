package dev.companions

import com.bedrockk.molang.runtime.MoLangRuntime
import com.bedrockk.molang.runtime.value.DoubleValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.setup
import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.moves.animations.ActionEffectContext
import com.cobblemon.mod.common.api.moves.animations.ActionEffectTimeline
import com.cobblemon.mod.common.api.moves.animations.ActionEffects
import com.cobblemon.mod.common.api.moves.animations.TargetsProvider
import com.cobblemon.mod.common.api.moves.animations.UsersProvider
import com.cobblemon.mod.common.api.moves.animations.keyframes.ActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.AnimationActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.ConditionalActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.EntityConditionalActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.EntityMoLangActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.EntityParticlesActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.EntitySoundActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.ForkActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.ParallelActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.PauseActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.animations.keyframes.SequenceActionEffectKeyframe
import com.cobblemon.mod.common.api.moves.categories.DamageCategories
import com.cobblemon.mod.common.entity.PosableEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket
import dev.companions.action.MoveMechanism
import dev.companions.action.MoveSpec
import net.minecraft.nbt.CompoundTag
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.Vec3
import java.util.concurrent.CompletableFuture
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Plays Cobblemon's own battle effect for a move (model animation, sounds and particles) outside battle.
 *
 * Idea learned from Cobblemon Environment Interactions by heb75sushi (Apache-2.0): run the action effect with a
 * hidden target entity. No code was copied. Here the loaded timeline itself is wrapped, so timing always matches
 * the effect, a canceled order stops the remaining steps, and the hidden entity is never written to the world.
 */
internal class OfficialEffect private constructor(
    private val source: LivingEntity,
    private val victim: LivingEntity?,
    private val original: ActionEffectTimeline,
    base: MoveSpec,
) {
    private val world = source.level() as ServerLevel
    private val runtime = MoLangRuntime().setup().also { runtime ->
        // Battle results that the effects ask about. Outside battle the move simply reaches its target.
        for (name in listOf("missed", "failed", "target_fainted")) {
            runtime.environment.query.addFunction(name) { DoubleValue(0.0) }
        }
        runtime.environment.query.addFunction("hurt") { DoubleValue(1.0) }
        runtime.environment.query.addFunction("hit_count") { DoubleValue(1.0) }
    }

    /** A pause of the effect, in seconds since the start. Server ticks finish it, so it never drifts from [Session]. */
    private class Wait(val due: Float, val future: CompletableFuture<Unit>)

    private val waits = mutableListOf<Wait>()
    private var clock = 0f
    private var canceled = false
    private var charge: ElementCharge? = null
    private var target = Vec3.ZERO
    private var anchor: EffectAnchor? = null
    private var impactSeconds: Float? = null
    private var visibleSeconds = 0f
    private var travelSoundTick = 0
    private var travelSoundPlayed = false

    /** In a battle every hit has the sound of its type. A move without a sound of its own borrows it. */
    private val impactSound: String?
    private val layeredSoundType: String?
    val spec: MoveSpec

    init {
        val total = measure(original.timeline, 0f, context(original, source, source))
        val impact = ticks(impactSeconds ?: (visibleSeconds * 0.6f)).coerceAtLeast(1)
        // The last pause only lets particles fade, so the partner is free shortly after the last visible step.
        val visible = ticks(visibleSeconds).coerceIn(impact, max(impact, ticks(total)))
        val emit = visible - impact + 6
        val scene = (source as? PokemonEntity)?.let { SignatureScene.ticks(it.pokemon.species.showdownId(), base.id) } ?: 0
        spec = base.copy(chargeTicks = impact, emitTicks = emit, contactDelayTicks = 0, restTicks = max(8, scene - impact - emit))
        val move = Moves.getByName(base.id)
        layeredSoundType = move?.elementalType?.showdownId()?.takeIf(MoveSoundLayers::supports)
        travelSoundTick = (impact / 2).coerceAtLeast(1)
        impactSound = move?.takeIf {
            // The client plays each falling rock of Rock Slide.
            base.id != "rockslide" && it.damageCategory != DamageCategories.STATUS &&
                (!hasSound(original.timeline) ||
                    it.elementalType.showdownId in ELEMENTAL_IMPACT_FALLBACKS &&
                    !hasTargetSound(original.timeline, context(original, source, source)))
        }?.let { "impact.${it.elementalType.showdownId}" }
    }

    fun start(at: Vec3) {
        if (anchor != null || canceled) return
        target = at
        layeredSoundType?.let { MoveSoundLayers.play(world, source.position(), it, MoveSoundLayers.Stage.GATHER, source.bbWidth.toDouble()) }
        val hidden = EffectAnchor(world, at, ::tick)
        anchor = hidden
        val added = world.addFreshEntity(hidden)
        val timeline = ActionEffectTimeline(original.timeline.map(::wrap), original.condition)
        // A Pokémon has the locators the effect wants. Anything else is represented by the hidden entity.
        val receiver: Entity = victim?.takeIf { it is PosableEntity } ?: hidden
        timeline.run(context(timeline, source, receiver)).whenComplete { _, error ->
            hidden.finished = true
            if (diagnostics) LOG.info("FieldLab official end move={} canceled={} error={}", spec.id, canceled, error?.toString())
        }
        if (diagnostics) LOG.info("FieldLab official start move={} impact={} end={} target={}", spec.id, spec.chargeTicks, spec.castDurationTicks, added)
    }

    fun follow(at: Vec3) {
        target = at
        anchor?.setPos(at)
    }

    private fun tick(age: Int) {
        if (!canceled && source.isAlive) charge?.emit(world, source, target, age)
        if (!canceled && source.isAlive && !travelSoundPlayed && age >= travelSoundTick) {
            layeredSoundType?.let {
                MoveSoundLayers.play(world, source.position().lerp(target, 0.55), it, MoveSoundLayers.Stage.TRAVEL, source.bbWidth.toDouble())
            }
            travelSoundPlayed = true
        }
        if (!canceled && age == spec.chargeTicks) impactSound?.let {
            if (layeredSoundType != null && victim == null) playMaterialImpact(it) else playAtTarget(it)
        }
        while (true) {
            val next = waits.filter { ticks(it.due) <= age }.minByOrNull { it.due } ?: return
            waits.remove(next)
            // Completing it plays the next step right away, which continues from the exact time, not the rounded tick.
            clock = next.due
            next.future.complete(Unit)
        }
    }

    /** Cobblemon plays target sounds on the model of a Pokémon. A wall or a monster has none, so they play at the point. */
    private fun playAtTarget(sound: String) {
        val id = ResourceLocation.parse(if (':' in sound) sound else "cobblemon:$sound")
        val holder = BuiltInRegistries.SOUND_EVENT.getHolder(id).orElse(null) ?: return
        val seed = world.random.nextLong()
        for (listener in world.players()) {
            val distanceSquared = listener.distanceToSqr(target)
            if (distanceSquared > FAR_SOUND_RANGE * FAR_SOUND_RANGE) continue
            val farAway = distanceSquared > CLEAR_SOUND_RANGE * CLEAR_SOUND_RANGE
            // Packet volume also controls Minecraft's audible radius. Scale it with distance so the
            // deep, quieter far sound remains audible across the full range instead of cutting off early.
            val volume = if (farAway) kotlin.math.sqrt(distanceSquared).toFloat() / 16f + FAR_SOUND_GAIN else 1f
            listener.connection.send(ClientboundSoundPacket(
                holder,
                SoundSource.NEUTRAL,
                target.x, target.y, target.z,
                volume,
                if (farAway) FAR_SOUND_PITCH else 1f,
                seed,
            ))
        }
        if (diagnostics) LOG.info("FieldLab official sound move={} age={} sound={}", spec.id, anchor?.tickCount, id)
    }

    private fun playMaterialImpact(fallback: String) {
        playAtTarget(fallback)
        val state = world.getBlockState(BlockPos.containing(target))
        if (!state.isAir)
            world.playSound(null, target.x, target.y, target.z, state.soundType.breakSound, SoundSource.NEUTRAL, 0.7f, 0.9f)
    }

    private fun hasSound(steps: List<ActionEffectKeyframe>): Boolean = steps.any { step ->
        when (step) {
            is SequenceActionEffectKeyframe -> hasSound(step.keyframes)
            is ParallelActionEffectKeyframe -> hasSound(step.keyframes)
            is ForkActionEffectKeyframe -> hasSound(step.ifTrue) || hasSound(step.ifFalse)
            else -> soundsOf(step).isNotEmpty()
        }
    }

    /** A launch or travel cue should not suppress a missing hit cue for these types. */
    private fun hasTargetSound(steps: List<ActionEffectKeyframe>, context: ActionEffectContext): Boolean =
        steps.any { step ->
            when (step) {
                is SequenceActionEffectKeyframe -> hasTargetSound(step.keyframes, context)
                is ParallelActionEffectKeyframe -> hasTargetSound(step.keyframes, context)
                is ForkActionEffectKeyframe -> hasTargetSound(
                    if (step.condition.resolveBoolean(runtime)) step.ifTrue else step.ifFalse, context
                )
                is EntityConditionalActionEffectKeyframe -> onTarget(step, context) && soundsOf(step).isNotEmpty()
                else -> false
            }
        }

    private fun soundsOf(step: ActionEffectKeyframe): List<String> = when (step) {
        is EntitySoundActionEffectKeyframe -> listOfNotNull(step.sound)
        is EntityMoLangActionEffectKeyframe -> step.expressions.flatMap { line -> SOUND.findAll(line).map { it.groupValues[1] } }
        else -> emptyList()
    }

    private fun wait(seconds: Float): CompletableFuture<Unit> {
        if (seconds <= 0f) return CompletableFuture.completedFuture(Unit)
        return CompletableFuture<Unit>().also { waits.add(Wait(clock + seconds, it)) }
    }

    fun cancel() {
        if (canceled) return
        canceled = true
        waits.clear()
        anchor?.discard()
        if (diagnostics) LOG.info("FieldLab official canceled move={} started={}", spec.id, anchor != null)
    }

    private fun context(timeline: ActionEffectTimeline, user: Entity, receiver: Entity) = ActionEffectContext(
        actionEffect = timeline,
        providers = mutableListOf(UsersProvider(user), TargetsProvider(receiver)),
        runtime = runtime,
        level = world,
    )

    private fun onTarget(step: ActionEffectKeyframe, context: ActionEffectContext) =
        step is EntityConditionalActionEffectKeyframe && step.test(context, source, false) && !step.test(context, source, true)

    /** Adds up the waits of [steps], noting the first thing that happens on the target and the last visible step. */
    private fun measure(steps: List<ActionEffectKeyframe>, from: Float, context: ActionEffectContext): Float {
        var at = from
        for (step in steps) {
            if (step is ConditionalActionEffectKeyframe && !step.condition.resolveBoolean(runtime)) continue
            at = when (step) {
                is SequenceActionEffectKeyframe -> measure(step.keyframes, at, context)
                is ParallelActionEffectKeyframe -> step.keyframes.maxOfOrNull { measure(listOf(it), at, context) } ?: at
                is ForkActionEffectKeyframe ->
                    measure(if (step.condition.resolveBoolean(runtime)) step.ifTrue else step.ifFalse, at, context)
                is EntityConditionalActionEffectKeyframe -> {
                    if (onTarget(step, context)) impactSeconds = minOf(impactSeconds ?: at, at)
                    visibleSeconds = max(visibleSeconds, at)
                    at + duration(step)
                }
                else -> at + duration(step)
            }
        }
        return at
    }

    private fun duration(step: ActionEffectKeyframe): Float = when (step) {
        is PauseActionEffectKeyframe -> step.pause
        is AnimationActionEffectKeyframe -> step.delay
        is EntityParticlesActionEffectKeyframe -> step.delay
        is EntitySoundActionEffectKeyframe -> step.delay
        is EntityMoLangActionEffectKeyframe -> step.delay
        else -> null
    }?.resolveFloat(runtime) ?: 0f

    private fun wrap(step: ActionEffectKeyframe): ActionEffectKeyframe = when (step) {
        is SequenceActionEffectKeyframe ->
            SequenceActionEffectKeyframe(step.keyframes.map(::wrap)).also { it.condition = step.condition }
        is ParallelActionEffectKeyframe -> ParallelActionEffectKeyframe().also {
            it.condition = step.condition
            it.keyframes = step.keyframes.mapTo(mutableListOf(), ::wrap)
        }
        is ForkActionEffectKeyframe ->
            ForkActionEffectKeyframe(step.condition, step.ifTrue.map(::wrap), step.ifFalse.map(::wrap))
        is AnimationActionEffectKeyframe -> attackFrame(step)
        else -> Step(step)
    }

    // The registry is shared by battles and by concurrent casts. Copy only the default user frame.
    private fun attackFrame(frame: AnimationActionEffectKeyframe): Step {
        val species = (source as? PokemonEntity)?.pokemon?.species?.showdownId() ?: return Step(frame)
        val copy = AnimationActionEffectKeyframe()
        if (frame.entityCondition.toString() != copy.entityCondition.toString()) return Step(frame)
        copy.condition = frame.condition
        copy.variables = frame.variables
        copy.visibilityRange = frame.visibilityRange
        copy.delay = frame.delay
        copy.animation = AttackMotion.candidates(frame.animation, species, spec.mechanism == MoveMechanism.CONTACT, spec.id)
        return Step(copy, userAnimation = true)
    }

    /** Waits in server ticks, skips what is left after a cancel, and draws target particles by position when the target has no model. */
    private inner class Step(
        private val inner: ActionEffectKeyframe,
        private val userAnimation: Boolean = false,
    ) : ActionEffectKeyframe {
        override fun play(context: ActionEffectContext): CompletableFuture<Unit> {
            if (canceled || source.isRemoved) return skip()
            if (inner is ConditionalActionEffectKeyframe && !inner.condition.resolveBoolean(runtime)) return skip()
            if (inner is PauseActionEffectKeyframe) return wait(duration(inner))
            // The stock actor hides and translates root_part. Keep its delay for the single target hit.
            if (inner is EntityMoLangActionEffectKeyframe && spec.id == "quickattack" &&
                source is PokemonEntity && source.pokemon.species.showdownId() == "eevee" &&
                inner.expressions.any { "q.bedrock_stateful('quickattack', 'actor')" in it }
            ) return wait(duration(inner))
            // Lapras follows its mouth every rendered frame. The fixed pilot would leave a second ray behind.
            if (inner is EntityParticlesActionEffectKeyframe && spec.id == "icebeam" &&
                source is PokemonEntity && source.pokemon.species.showdownId() == "lapras" &&
                inner.effect?.substringAfter(':') == "icebeam_actorpilot"
            ) return wait(duration(inner))
            // The twin barrels replace only the field emitter. Keep the sound, target burst and clock.
            if (inner is EntityParticlesActionEffectKeyframe && spec.id == "hydropump" &&
                source is PokemonEntity && source.pokemon.species.showdownId() == "blastoise" &&
                inner.effect?.substringAfter(':') in setOf("hydropump_actor", "hydropump_actorpulse")
            ) return wait(duration(inner))
            if (inner is EntityParticlesActionEffectKeyframe && victim !is PosableEntity && onTarget(inner, context)) {
                val effect = inner.effect ?: return skip()
                val id = ResourceLocation.parse(if (':' in effect) effect else "cobblemon:$effect")
                // Cobblemon's psychic_target disc reads q.entity_radius, which is 0 without an entity and crashes
                // DiscParticleEmitterShape (bound must be finite and positive). PsychicWave renders the ring burst.
                if (id != PSYCHIC_TARGET) {
                    val range = inner.visibilityRange.toDouble()
                    SpawnSnowstormParticlePacket(id, target)
                        .sendToPlayers(world.players().filter { it.distanceToSqr(target) <= range * range })
                }
                if (diagnostics) LOG.info("FieldLab official target move={} age={} effect={}", spec.id, anchor?.tickCount, effect)
                return wait(duration(inner))
            }
            if (victim !is PosableEntity && inner is EntityConditionalActionEffectKeyframe) {
                val sounds = soundsOf(inner)
                if (sounds.isNotEmpty() && onTarget(inner, context)) {
                    sounds.forEach(::playAtTarget)
                    return wait(duration(inner))
                }
            }
            val played = inner.play(context)
            // Known steps only return their own delay as wall clock time.
            if (inner !is EntityConditionalActionEffectKeyframe) return played
            val delay = duration(inner)
            if (userAnimation && clock == 0f && charge == null) {
                val typeName = com.cobblemon.mod.common.api.moves.Moves.getByName(spec.id)?.elementalType?.name
                val scene = source is PokemonEntity && SignatureScene.ticks(source.pokemon.species.showdownId(), spec.id) > 0
                charge = ElementCharge.opening(spec.id, ticks(delay), typeName, scene = scene)
                if (diagnostics && charge != null) LOG.info("FieldLab windup move={} el={} ticks={}", spec.id, charge?.element?.name?.lowercase(), ticks(delay))
            }
            return wait(delay)
        }

        override fun interrupt(context: ActionEffectContext) = inner.interrupt(context)
    }

    companion object {
        private val diagnostics = java.lang.Boolean.getBoolean("companions.trace")
        private val PSYCHIC_TARGET = ResourceLocation.fromNamespaceAndPath("cobblemon", "psychic_target")
        private val ELEMENTAL_IMPACT_FALLBACKS = setOf("electric", "ice")

        private val SOUND = Regex("""q(?:uery)?\.sound\(\s*'([^']+)'""")

        private const val CLEAR_SOUND_RANGE = 12.0
        private const val FAR_SOUND_RANGE = 48.0
        private const val FAR_SOUND_GAIN = 0.35f
        private const val FAR_SOUND_PITCH = 0.55f

        private fun ticks(seconds: Float) = (seconds * 20).roundToInt()

        /** Null when the installed Cobblemon or a data pack has no effect for this move. */
        fun load(source: LivingEntity, victim: LivingEntity?, spec: MoveSpec): OfficialEffect? {
            // Like in battle, a species version such as Greninja's Water Shuriken comes first.
            val species = (source as? PokemonEntity)?.pokemon?.species?.showdownId()
            val timeline = sequenceOf("${spec.id}_$species", spec.id).firstNotNullOfOrNull {
                ActionEffects.actionEffects[ResourceLocation.fromNamespaceAndPath("cobblemon", "moves/$it")]
                    ?: ActionEffects.actionEffects[ResourceLocation.fromNamespaceAndPath("cobblemon", it)]
                    // Cobblemon has no effect of its own for a few moves. Ours never plays in a battle.
                    ?: ActionEffects.actionEffects[ResourceLocation.fromNamespaceAndPath("companions", it)]
            } ?: return null
            return OfficialEffect(source, victim, timeline, spec)
        }
    }
}

/** Invisible point that beams and projectiles aim at. It is never saved and removes itself. */
internal class EffectAnchor(world: ServerLevel, at: Vec3, private val onTick: (Int) -> Unit) : ArmorStand(world, at.x, at.y, at.z) {
    var finished = false

    init {
        val flags = CompoundTag()
        for (flag in listOf("Marker", "Invisible", "NoGravity", "Silent", "Invulnerable")) flags.putBoolean(flag, true)
        readAdditionalSaveData(flags)
        isInvisible = true
        isSilent = true
        isInvulnerable = true
        isNoGravity = true
    }

    override fun tick() {
        super.tick()
        onTick(tickCount)
        if (finished || tickCount > MAX_TICKS) discard()
    }

    override fun shouldBeSaved() = false

    private companion object {
        const val MAX_TICKS = 20 * 12
    }
}
