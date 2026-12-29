package dev.companions

import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.pokemon.activestate.SentOutState
import dev.companions.VoiceFeedback.Stage
import dev.companions.settings.Settings
import dev.companions.speech.Speech
import dev.companions.speech.SpeechFiles
import dev.companions.speech.SpeechRecognizer
import dev.companions.speech.VoiceLanguage
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.Minecraft
import org.lwjgl.openal.ALC10
import org.lwjgl.openal.ALC11
import org.lwjgl.openal.AL10
import org.slf4j.LoggerFactory
import java.nio.ByteBuffer
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Hold a key, speak, release. The microphone is open only in between, and the sound never leaves this computer.
 * The first use downloads the recognizer and only the model for the current game language, see [SpeechFiles].
 */
internal class VoiceInput(gameDir: Path) {
    private val log = LoggerFactory.getLogger("companions/voice")
    private val root = gameDir.resolve("companions-voice")
    private val client = Minecraft.getInstance()
    private val feedback = VoiceFeedback()
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "Companions voice").apply { isDaemon = true } }
    private val setup = Executors.newSingleThreadExecutor { Thread(it, "Companions voice setup").apply { isDaemon = true } }
    private var recognizer: CompletableFuture<SpeechRecognizer>? = null
    private var loadedLanguage: VoiceLanguage? = null
    private var take: Take? = null
    private var held = false
    private var ready = false
    private var voiceFilesChecked = false
    @Volatile private var activeSession = false

    /** Opening the microphone takes longer than a syllable, so it waits open but stopped. Only the worker touches it. */
    private var device = 0L
    private var deviceName: String? = null

    /** One press of the key. */
    private class Take(val id: Long) {
        @Volatile var open = true
        @Volatile var wanted = true
    }

    private fun now() = System.nanoTime() / 1_000_000
    private var chosen: Pair<Any, VoiceLanguage>? = null

    /** Looks at the disk only once for each choice. */
    private fun currentLanguage(): VoiceLanguage {
        val selected = client.languageManager.selected
        val setting = Settings.now.voice
        chosen?.let { (key, voice) -> if (key == selected to setting) return voice }
        return VoiceLanguage.choose(
            selected, System.getProperty("user.language"), System.getProperty("companions.voice") ?: setting.name.lowercase(),
            onlyPortugueseInstalled = SpeechFiles.ready(root, VoiceLanguage.PT) && !SpeechFiles.ready(root, VoiceLanguage.EN),
        ).also {
            chosen = (selected to setting) to it
            log.info("Voice language {} for game language {}", it.code, selected)
        }
    }

    init {
        HudRenderCallback.EVENT.register { graphics, _ -> VoiceHud.draw(graphics, feedback, now()) }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            activeSession = false
            discard()
            held = false
            ready = false
            voiceFilesChecked = false
            worker.execute(::closeDevice)
        }
        ClientTickEvents.START_CLIENT_TICK.register { mc ->
            if (mc.player != null && SpeechFiles.platform != null) {
                val lang = currentLanguage()
                if (loadedLanguage != null && loadedLanguage != lang) {
                    discard()
                    ready = false
                    voiceFilesChecked = false
                    releaseRecognizer()
                }
                if (!ready && !voiceFilesChecked) {
                    voiceFilesChecked = true
                    activeSession = true
                    if (SpeechFiles.ready(root, lang)) {
                        ready = true
                        warmUp(lang)
                    }
                }
            }
            if (feedback.stage == Stage.IDLE || feedback.stage == Stage.PREPARING) return@register
            val time = now()
            when {
                mc.screen != null || mc.player == null ||
                    mc.options.keyMappings.any { it.name == "key.companions.stop" && it.isDown } -> discard()
                feedback.stage == Stage.LISTENING && feedback.remaining(time) == 0L -> {
                    discard()
                    feedback.show(Stage.TIMEOUT, time)
                }
                !held && feedback.stage != Stage.DECODING && time - feedback.since >= 3000 -> feedback.clear()
            }
        }
    }

    fun isRecording() = held

    fun startPtt() {
        if (held) return
        held = true
        activeSession = true
        if (feedback.stage == Stage.PREPARING) return
        if (SpeechFiles.platform == null) return feedback.show(Stage.UNSUPPORTED, now())
        val lang = currentLanguage()
        if (loadedLanguage != null && loadedLanguage != lang) {
            ready = false
            voiceFilesChecked = false
            releaseRecognizer()
        }
        if (!SpeechFiles.ready(root, lang)) return download(lang)

        // Load while the player is already speaking. A failed load is tried again on the next press.
        val loaded = load(lang)
        val (activeSpecies, activeMoves) = activePartners()
        val extraPhrases = VoicePhrases.forPartners(activeSpecies, activeMoves, lang.code)
        val extraShort = VoicePhrases.shortForPartners(activeSpecies, lang.code)
        val take = Take(feedback.begin(now()))
        this.take = take
        val world = client.level
        worker.execute {
            val result = runCatching {
                val audio = record(take)
                if (!take.wanted) return@execute
                if (audio.all { abs(it.toInt()) < SILENCE }) null
                else loaded.get(LOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS).recognize(audio, extraPhrases, extraShort).let { heard ->
                    heard.copy(text = VoicePhrases.resolveHeard(heard.text, activeSpecies, lang.code))
                }
            }
            result.exceptionOrNull()?.let { log.warn("Voice failed", it) }
            client.execute { finish(take, world, result) }
        }
    }

    private fun activePartners(): Pair<List<String>, List<String>> {
        val species = mutableListOf<String>()
        val moves = mutableListOf<String>()
        for (pokemon in CobblemonClient.storage.party) {
            if (pokemon == null || pokemon.isFainted() || pokemon.state !is SentOutState) continue
            species += pokemon.species.name
            pokemon.moveSet.getMoves().forEach { moves += it.name }
        }
        return species.distinct() to moves.distinct()
    }

    private fun releaseRecognizer() {
        val old = recognizer
        recognizer = null
        loadedLanguage = null
        if (old != null) {
            worker.execute {
                runCatching { old.get(LOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS).close() }
            }
        }
    }

    private fun load(lang: VoiceLanguage) = (recognizer?.takeUnless { it.isCompletedExceptionally || loadedLanguage != lang }
        ?: CompletableFuture.supplyAsync({ SpeechRecognizer(root, VoicePhrases.allFor(lang.code), VoicePhrases.shortFor(lang.code), lang) }, setup))
        .also {
            recognizer = it
            loadedLanguage = lang
        }

    /** Once voice is installed, joining a world gets it ready, so the first word of the first order counts. */
    private fun warmUp(lang: VoiceLanguage) {
        load(lang)
        worker.execute {
            if (activeSession) runCatching(::openDevice).exceptionOrNull()?.let { log.info("Microphone not ready: {}", it.message) }
        }
    }

    private fun openDevice() {
        val name = ALC10.alcGetString(0L, ALC11.ALC_CAPTURE_DEFAULT_DEVICE_SPECIFIER)
        if (device != 0L && name == deviceName) return
        closeDevice()
        val rate = SpeechRecognizer.RATE
        device = ALC11.alcCaptureOpenDevice(null as ByteBuffer?, rate, AL10.AL_FORMAT_MONO16, rate)
        check(device != 0L) { "No microphone available" }
        deviceName = name
    }

    private fun closeDevice() {
        if (device != 0L) ALC11.alcCaptureCloseDevice(device)
        device = 0L
    }

    /** Throws away what a stopped microphone still holds, so nothing old gets into the next order. */
    private fun drain() {
        val left = ALC10.alcGetInteger(device, ALC11.ALC_CAPTURE_SAMPLES)
        if (left > 0) ALC11.alcCaptureSamples(device, ShortArray(left), left)
    }

    private var onResult: ((Speech) -> Unit)? = null

    fun stopPtt(onResult: (Speech) -> Unit) {
        held = false
        val current = take ?: return
        if (client.screen != null || client.player == null) return discard()
        this.onResult = onResult
        if (feedback.stage == Stage.LISTENING || feedback.stage == Stage.CONNECTING) feedback.show(Stage.DECODING, now())
        current.open = false
    }

    private fun finish(current: Take, world: Any?, result: Result<Speech?>) {
        if (take === current) take = null
        if (!current.wanted || !feedback.current(current.id)) return
        val speech = result.getOrNull()
        when {
            client.level !== world || client.player == null || client.screen != null -> feedback.clear()
            result.isFailure -> feedback.show(Stage.ERROR, now())
            speech == null -> feedback.show(Stage.SILENT, now())
            feedback.result(current.id, speech.text, speech.confidence, now()) -> onResult?.invoke(speech)
        }
    }

    private fun discard() {
        take?.let {
            it.wanted = false
            it.open = false
        }
        take = null
        feedback.clear()
    }

    private fun download(lang: VoiceLanguage) {
        feedback.show(Stage.PREPARING, now())
        setup.execute {
            val done = runCatching { SpeechFiles.prepare(root, lang) { part -> feedback.progress = part } }
            done.exceptionOrNull()?.let { log.warn("Voice setup failed", it) }
            client.execute {
                if (done.isSuccess) voiceFilesChecked = false
                feedback.show(if (done.isSuccess) Stage.READY else Stage.OFFLINE, now())
            }
        }
    }

    /** Reads the default microphone through the game's own audio library until the key is released. */
    private fun record(take: Take): ShortArray {
        val rate = SpeechRecognizer.RATE
        if (device == 0L) openDevice()
        val device = device
        val audio = ShortArray(rate * VoiceFeedback.LIMIT_MS / 1000)
        var size = 0
        try {
            ALC11.alcCaptureStart(device)
            check(ALC10.alcGetError(device) == ALC10.ALC_NO_ERROR) { "The microphone did not start" }
            client.execute {
                if (feedback.current(take.id) && feedback.stage == Stage.CONNECTING) feedback.show(Stage.LISTENING, now())
            }
            // People let go of the key a little before the last syllable ends.
            var tail = TAIL_MS / STEP_MS
            while (take.wanted && size < audio.size && (take.open || tail-- > 0)) {
                Thread.sleep(STEP_MS.toLong())
                val waiting = ALC10.alcGetInteger(device, ALC11.ALC_CAPTURE_SAMPLES).coerceAtMost(audio.size - size)
                if (waiting <= 0) continue
                val part = ShortArray(waiting)
                ALC11.alcCaptureSamples(device, part, waiting)
                // Meter the same 20 ms samples that go to recognition. Never open a second device.
                val power = part.sumOf { it.toDouble() * it } / waiting
                feedback.level = (kotlin.math.sqrt(power) / 4200).toFloat().coerceIn(0f, 1f)
                part.copyInto(audio, size)
                size += waiting
            }
        } finally {
            ALC11.alcCaptureStop(device)
            drain()
            // A microphone that was unplugged or gave nothing is opened again next time.
            if (size == 0 || ALC10.alcGetError(device) != ALC10.ALC_NO_ERROR) closeDevice()
        }
        // Follow the system when the player picks another microphone, unless already disconnected.
        if (activeSession) worker.execute { if (activeSession) runCatching(::openDevice) }
        return audio.copyOf(size)
    }

    private companion object {
        const val STEP_MS = 20
        const val TAIL_MS = 200
        const val SILENCE = 60
        const val LOAD_TIMEOUT_SECONDS = 15L
    }
}
