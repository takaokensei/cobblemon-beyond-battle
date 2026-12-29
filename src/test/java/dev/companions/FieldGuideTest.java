package dev.companions;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FieldGuideTest {
    private static final Path ROOT = Path.of("src/main/resources");

    @Test
    void wheelHintUsesOneKeyInBothLanguages() throws IOException {
        for (String language : new String[]{"en_us", "pt_br"}) {
            var strings = read("assets/companions/lang/" + language + ".json");
            assertTrue(strings.has("key.companions.wheel"));
            String hint = strings.get("wheel.companions.first_use").getAsString();
            assertEquals(1, hint.split("%s", -1).length - 1);
            assertFalse(hint.contains("\n"));
        }
    }

    @Test
    void hintHasNoAutomaticTriggerToastOrCommandReward() throws IOException {
        var marker = read("data/companions/advancement/wheel_hint.json");
        assertEquals(Set.of("criteria"), marker.keySet());
        var criteria = marker.getAsJsonObject("criteria");
        assertEquals(Set.of("sent_out"), criteria.keySet());
        assertEquals("minecraft:impossible", criteria.getAsJsonObject("sent_out").get("trigger").getAsString());
        assertFalse(Files.exists(ROOT.resolve("data/companions/function/field_guide/show.mcfunction")));
    }

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(ROOT.resolve(path))).getAsJsonObject();
    }
}
