package dev.companions.speech

import java.io.IOException
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** Supported offline voice languages. Only the model matching the current game language is downloaded and loaded. */
enum class VoiceLanguage(
    val code: String,
    val folder: String,
    val modelName: String,
    internal val urls: List<String>,
    internal val size: Long,
    internal val sha256: String,
) {
    PT(
        code = "pt",
        folder = "0.3.45-pt-0.3",
        modelName = "vosk-model-small-pt-0.3",
        urls = listOf(
            // The publisher's own server can take over a minute, so the mirror comes first.
            "https://huggingface.co/rhasspy/vosk-models/resolve/main/pt/vosk-model-small-pt-0.3.zip",
            "https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip",
        ),
        size = 32_453_112,
        sha256 = "6e1ce909032e1afa7a88e68a3d628ecafff302bdf195befab308826c395e93b7",
    ),
    EN(
        code = "en",
        folder = "0.3.45-en-us-0.15",
        modelName = "vosk-model-small-en-us-0.15",
        urls = listOf(
            "https://huggingface.co/rhasspy/vosk-models/resolve/main/en/vosk-model-small-en-us-0.15.zip",
            "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
        ),
        size = 41_205_931,
        sha256 = "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498",
    );

    companion object {
        /** Maps Minecraft's selected language code (e.g. `en_us`, `en_gb`, `pt_br`) to a voice model. */
        @JvmStatic
        fun fromMinecraft(selected: String?): VoiceLanguage =
            if (selected != null && selected.lowercase().startsWith("pt")) PT else EN

        /**
         * Many players keep the game in English and speak Portuguese. The language of the computer tells them apart,
         * and whoever already talked to partners in Portuguese keeps it. `-Dcompanions.voice=en` or `pt` decides alone.
         */
        @JvmStatic
        fun choose(selected: String?, computer: String?, forced: String?, onlyPortugueseInstalled: Boolean): VoiceLanguage =
            entries.firstOrNull { it.code == forced?.lowercase() }
                ?: if (computer == "pt" || onlyPortugueseInstalled) PT else fromMinecraft(selected)
    }
}

/** The recognizer and the model for one language. Both are Apache-2.0, fetched once and checked against the publishers' files. */
object SpeechFiles {
    /** The second address is for when the first one is down or busy. The hash is the same for both. */
    private class Item(val urls: List<String>, val size: Long, val sha256: String)

    private val library = Item(
        listOf(
            "https://repo1.maven.org/maven2/com/alphacephei/vosk/0.3.45/vosk-0.3.45.jar",
            "https://maven-central.storage-download.googleapis.com/maven2/com/alphacephei/vosk/0.3.45/vosk-0.3.45.jar",
        ),
        25_861_916, "9e38e96e4448a41d889bb254b2f8424945554945c6e77e1cd97a3d8633fac2ba",
    )

    private fun modelItem(lang: VoiceLanguage) = Item(lang.urls, lang.size, lang.sha256)

    /** The folder with the native library inside the Vosk package, or null where Vosk has none. */
    val platform: String? = run {
        val os = System.getProperty("os.name").lowercase()
        val arch = System.getProperty("os.arch").lowercase()
        val x64 = arch in setOf("amd64", "x86_64")
        val arm64 = arch in setOf("arm64", "aarch64")
        when {
            os.startsWith("windows") && x64 -> "win32-x86-64"
            os.startsWith("linux") && x64 -> "linux-x86-64"
            // Vosk packages macOS natives under a single darwin/ folder (see alphacep/vosk-api#1422).
            os.startsWith("mac") && (x64 || arm64) -> "darwin"
            else -> null
        }
    }

    private fun home(root: Path, lang: VoiceLanguage) = root.resolve(lang.folder)

    /** Reuse already-installed Vosk natives from another language folder so switching language skips re-downloading 26 MB. */
    private fun existingNatives(root: Path): Path? =
        VoiceLanguage.entries.map { home(root, it).resolve("native") }.firstOrNull(Files::isDirectory)

    @JvmOverloads
    fun natives(root: Path, lang: VoiceLanguage = VoiceLanguage.PT): Path =
        existingNatives(root) ?: home(root, lang).resolve("native")

    @JvmOverloads
    fun model(root: Path, lang: VoiceLanguage = VoiceLanguage.PT): Path = home(root, lang).resolve("model")

    @JvmOverloads
    fun ready(root: Path, lang: VoiceLanguage = VoiceLanguage.PT): Boolean =
        Files.isDirectory(natives(root, lang)) && Files.isDirectory(model(root, lang))

    /** Downloads what is missing for [lang] only. A folder only appears once complete, so an interrupted run starts again cleanly. */
    @JvmOverloads
    fun prepare(root: Path, lang: VoiceLanguage = VoiceLanguage.PT, progress: (Float) -> Unit) {
        val platform = this.platform ?: throw IOException("No speech recognizer for this system")
        val dir = home(root, lang)
        Files.createDirectories(dir)
        // Left behind when the game closed during a download.
        dir.toFile().listFiles { file -> file.name.endsWith(".part") || file.name.startsWith("unpack") }
            ?.forEach { it.deleteRecursively() }
        val needLibrary = existingNatives(root) == null
        val model = modelItem(lang)
        val total = ((if (needLibrary) library.size else 0L) + model.size).toFloat()
        if (needLibrary) {
            install(library, dir.resolve("native"), "$platform/") { progress(it / total) }
        }
        val base = if (needLibrary) library.size else 0L
        install(model, model(root, lang), "${lang.modelName}/") { progress((base + it) / total) }
    }

    private fun install(item: Item, target: Path, prefix: String, progress: (Long) -> Unit) {
        if (Files.isDirectory(target)) return
        val archive = Files.createTempFile(target.parent, "download", ".part")
        val staging = Files.createTempDirectory(target.parent, "unpack")
        try {
            var failure: IOException? = null
            val downloaded = item.urls.any { url ->
                try {
                    download(url, item, archive, progress)
                    true
                } catch (e: IOException) {
                    failure?.let(e::addSuppressed)
                    failure = e
                    false
                }
            }
            if (!downloaded) throw failure!!
            ZipInputStream(Files.newInputStream(archive).buffered()).use { zip ->
                generateSequence { zip.nextEntry }.filter { !it.isDirectory && it.name.startsWith(prefix) }.forEach {
                    val file = staging.resolve(it.name.removePrefix(prefix)).normalize()
                    if (!file.startsWith(staging)) throw IOException("Unexpected path in package")
                    Files.createDirectories(file.parent)
                    Files.copy(zip, file)
                }
            }
            Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(archive)
            staging.toFile().deleteRecursively()
        }
    }

    private fun download(url: String, item: Item, file: Path, progress: (Long) -> Unit) {
        val connection = URI.create(url).toURL().openConnection()
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000 // A stalled download must end, or voice would wait forever.
        val digest = MessageDigest.getInstance("SHA-256")
        var done = 0L
        connection.getInputStream().use { body ->
            Files.newOutputStream(file).use { out ->
                val chunk = ByteArray(64 * 1024)
                while (true) {
                    val n = body.read(chunk)
                    if (n < 0) break
                    done += n
                    if (done > item.size) throw IOException("Download is larger than expected")
                    out.write(chunk, 0, n)
                    digest.update(chunk, 0, n)
                    progress(done)
                }
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        if (done != item.size || hash != item.sha256) throw IOException("Download does not match the expected file")
    }
}
