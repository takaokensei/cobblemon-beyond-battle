package dev.companions

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import dev.companions.speech.SpeechFiles
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/** Shows short controls only while the trainer has a visible partner nearby. */
internal class FirstSteps(configDir: Path) {
    private data class Hint(val id: String, val translationKey: String)

    private val file = configDir.resolve("companions-first-steps.properties")
    private val shown = Properties().apply {
        if (Files.isRegularFile(file)) runCatching { Files.newInputStream(file).use { load(it) } }
    }
    private var ticksUntilNext = FIRST_DELAY_TICKS

    fun tick(client: Minecraft) {
        val player = client.player ?: return
        val level = client.level ?: return
        if (client.screen != null || client.overlay != null) return
        val hasVisiblePartner = level.entitiesForRendering().any { entity ->
            entity is PokemonEntity && entity.ownerUUID == player.uuid && entity.isAlive && !entity.isInvisible
        }
        if (!hasVisiblePartner || ticksUntilNext-- > 0) return

        val hint = HINTS.firstOrNull { shown.getProperty(it.id) != "shown" } ?: return
        if (hint.id == "voice" && SpeechFiles.platform == null) return

        player.displayClientMessage(Component.translatable(hint.translationKey), true)
        shown.setProperty(hint.id, "shown")
        persist()
        ticksUntilNext = BETWEEN_HINTS_TICKS
    }

    private fun persist() {
        runCatching {
            Files.createDirectories(file.parent)
            Files.newOutputStream(file).use { shown.store(it, "Companions first steps shown on this client") }
        }
    }

    private companion object {
        const val FIRST_DELAY_TICKS = 20
        const val BETWEEN_HINTS_TICKS = 200

        val HINTS = listOf(
            Hint("order", "hint.companions.first.order"),
            Hint("wheel", "hint.companions.first.wheel"),
            Hint("charge", "hint.companions.first.charge"),
            Hint("voice", "hint.companions.first.voice"),
        )
    }
}
