package dev.companions

import dev.companions.settings.Settings
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsTest {
    @Test
    fun savedValuesComeBack() {
        val values = Settings.Values(Settings.Voice.PT, 35, effects = false, glow = false)
        assertEquals(values, Settings.read(Settings.write(values)))
    }

    @Test
    fun aBadValueDoesNotLoseTheOthers() {
        val read = Settings.read("""{"voice": "klingon", "shake": 900, "effects": "maybe", "glow": false, "other": 1}""")
        assertEquals(Settings.Values(shake = 100, glow = false), read)
        assertEquals(Settings.Values(), Settings.read("{}"))
    }
}
