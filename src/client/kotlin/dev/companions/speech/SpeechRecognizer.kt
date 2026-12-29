package dev.companions.speech

import com.google.gson.JsonParser
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import java.io.IOException
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.Path

data class Speech(val text: String, val confidence: Float)

/** Offline recognition of a fixed list of phrases. Use it from one thread. The model stays loaded until closed or the game closes. */
class SpeechRecognizer @JvmOverloads constructor(
    root: Path,
    private val phrases: List<String>,
    private val retry: List<String>,
    val language: VoiceLanguage = VoiceLanguage.PT,
) : AutoCloseable {
    @Suppress("FunctionName")
    private interface Vosk : Library {
        fun vosk_set_log_level(level: Int)
        fun vosk_model_new(path: ByteArray): Pointer?
        fun vosk_model_free(model: Pointer)
        fun vosk_recognizer_new_grm(model: Pointer, rate: Float, grammar: String): Pointer?
        fun vosk_recognizer_set_words(recognizer: Pointer, words: Int)
        fun vosk_recognizer_accept_waveform_s(recognizer: Pointer, data: ShortArray, length: Int): Int
        fun vosk_recognizer_result(recognizer: Pointer): String
        fun vosk_recognizer_final_result(recognizer: Pointer): String
        fun vosk_recognizer_free(recognizer: Pointer)
    }

    private val vosk = load(SpeechFiles.natives(root, language))
    private var model: Pointer? = vosk.vosk_model_new(narrow(SpeechFiles.model(root, language)))
        ?: throw IOException("The speech model did not load")
    private val grammar = grammar(phrases)
    private val retryGrammar = grammar(retry)

    /** [audio] is 16 kHz mono. Returns empty text when nothing on the list was said. */
    @JvmOverloads
    fun recognize(audio: ShortArray, extra: List<String> = emptyList(), extraRetry: List<String> = emptyList()): Speech {
        // The key is often pressed on the first syllable. A moment of silence before it keeps the first word.
        val padded = ShortArray(LEAD + audio.size) { if (it < LEAD) (it % 7 - 3).toShort() else audio[it - LEAD] }
        val mainGrm = if (extra.isEmpty()) grammar else grammar((phrases + extra).distinct())
        val shortGrm = if (extraRetry.isEmpty()) retryGrammar else grammar((retry + extraRetry).distinct())
        val first = listen(padded, mainGrm)
        return if (first.text.isEmpty()) listen(padded, shortGrm) else first
    }

    override fun close() {
        val handle = model ?: return
        model = null
        vosk.vosk_model_free(handle)
    }

    private fun listen(audio: ShortArray, grammar: String): Speech {
        val handle = model ?: throw IOException("The speech model is closed")
        val recognizer = vosk.vosk_recognizer_new_grm(handle, RATE.toFloat(), grammar)
            ?: throw IOException("The recognizer did not start")
        try {
            vosk.vosk_recognizer_set_words(recognizer, 1)
            val words = mutableListOf<Pair<String, Float>>()
            fun collect(json: String) = JsonParser.parseString(json).asJsonObject.getAsJsonArray("result")?.forEach {
                val word = it.asJsonObject
                words += word["word"].asString to word["conf"].asFloat
            }
            for (from in audio.indices step CHUNK) {
                val part = audio.copyOfRange(from, minOf(from + CHUNK, audio.size))
                if (vosk.vosk_recognizer_accept_waveform_s(recognizer, part, part.size) != 0) {
                    collect(vosk.vosk_recognizer_result(recognizer))
                }
            }
            collect(vosk.vosk_recognizer_final_result(recognizer))
            // An unknown word stays out of the text but keeps its low weight in the confidence.
            val text = words.map { it.first }.filter { it != UNKNOWN }.joinToString(" ")
            val known = words.count { it.first != UNKNOWN }
            val sum = words.filter { it.first != UNKNOWN }.sumOf { it.second.toDouble() }
            return Speech(text, if (known == 0) 0f else (sum / words.size).toFloat().coerceIn(0f, 1f))
        } finally {
            vosk.vosk_recognizer_free(recognizer)
        }
    }

    companion object {
        const val RATE = 16_000
        private const val CHUNK = RATE / 5
        private const val LEAD = RATE / 5
        private const val UNKNOWN = "[unk]"

        private fun grammar(phrases: List<String>) =
            (phrases + UNKNOWN).joinToString("\",\"", "[\"", "\"]")

        private fun load(folder: Path): Vosk {
            // On Windows the library needs the three runtime files next to it, in this order.
            for (name in listOf("libwinpthread-1.dll", "libgcc_s_seh-1.dll", "libstdc++-6.dll")) {
                val file = folder.resolve(name)
                if (Files.isRegularFile(file)) NativeLibrary.getInstance(file.toAbsolutePath().toString())
            }
            val library = listOf("libvosk.dll", "libvosk.so", "libvosk.dylib").map(folder::resolve).first(Files::isRegularFile)
            // Words travel as UTF-8 whatever the system uses. Otherwise every word with an accent is lost.
            val vosk = Native.load(
                library.toAbsolutePath().toString(), Vosk::class.java, mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"),
            )
            vosk.vosk_set_log_level(-1)
            return vosk
        }

        /** Vosk opens files by narrow name. A path relative to the game folder avoids accents in the user's name. */
        private fun narrow(path: Path): ByteArray {
            val here = Path.of("").toAbsolutePath()
            val full = path.toAbsolutePath()
            val short = if (full.startsWith(here)) here.relativize(full) else full
            return short.toString().toByteArray(Charset.forName(System.getProperty("sun.jnu.encoding"))) + 0
        }
    }
}
