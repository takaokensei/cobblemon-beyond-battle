package dev.companions.check;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure-Java parser and validator for JSON scene suites run by {@code SceneHarness}.
 * Keeps scene definitions declarative so feature PRs do not need copy-pasted probe sub-mods.
 */
public final class SceneSpec {
    private static final Pattern REL_COORD = Pattern.compile("\\{(-?[\\d.]+) (-?[\\d.]+) (-?[\\d.]+)}");

    public record Scene(
        String name,
        String partner,
        double[] partnerOffset,
        double[] aim,
        boolean fieldWork,
        int time,
        int keyCode,
        int beforeTick,
        int actionTick,
        int shotStart,
        int shotEnd,
        int shotEvery,
        int checkTick,
        int resultTick,
        int duration,
        List<String> setup,
        String expect,
        int count
    ) {}

    public record Suite(String name, String worldName, List<Scene> scenes) {}

    private SceneSpec() {}

    public static Suite load(Path file) throws IOException {
        return parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    public static Suite parse(String raw) {
        JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
        String suiteName = reqString(root, "suite");
        String worldName = optString(root, "worldName", "Scene_World");
        String defaultPartner = optString(root, "partner", null);
        double[] defaultOffset = optVec3(root, "partnerOffset", new double[] {1.9, 0.0, 4.0});
        boolean defaultFieldWork = optBoolean(root, "fieldWork", true);
        int defaultTime = optInt(root, "time", 6000);
        int defaultKeyCode = optInt(root, "keyCode", 71); // GLFW_KEY_G

        JsonArray arr = root.getAsJsonArray("scenes");
        if (arr == null || arr.isEmpty()) throw new IllegalArgumentException("Suite 'scenes' must be a non-empty array");

        List<Scene> scenes = new ArrayList<>();
        for (int i = 0; i < arr.size(); i++) {
            JsonObject obj = arr.get(i).getAsJsonObject();
            String name = reqString(obj, "name");
            String ctx = "scene '" + name + "'";
            String partner = optString(obj, "partner", defaultPartner);
            if (partner == null || partner.isBlank()) throw new IllegalArgumentException(ctx + ": missing 'partner'");
            double[] offset = optVec3(obj, "partnerOffset", defaultOffset);
            double[] aim = reqVec3(obj, "aim", ctx);
            boolean fieldWork = optBoolean(obj, "fieldWork", defaultFieldWork);
            int time = optInt(obj, "time", defaultTime);
            int keyCode = optInt(obj, "keyCode", defaultKeyCode);
            int beforeTick = optInt(obj, "beforeTick", 70);
            int actionTick = optInt(obj, "actionTick", 80);
            int checkTick = optInt(obj, "checkTick", 270);
            int resultTick = optInt(obj, "resultTick", Math.min(checkTick + 30, optInt(obj, "duration", checkTick + 50)));
            int duration = optInt(obj, "duration", resultTick + 20);
            int shotEvery = optInt(obj, "shotEvery", 6);
            int[] shotRange = optIntPair(obj, "shotRange", new int[] {actionTick + 5, Math.max(actionTick + 5, checkTick - 36)});
            if (beforeTick < 0 || actionTick <= beforeTick || checkTick <= actionTick || resultTick < checkTick || duration < resultTick) {
                throw new IllegalArgumentException(ctx + ": invalid tick order (need 0 <= before < action < check <= result <= duration)");
            }
            if (shotEvery < 0 || shotRange[1] < shotRange[0]) {
                throw new IllegalArgumentException(ctx + ": invalid shotRange/shotEvery");
            }
            List<String> setup = optStringList(obj, "setup");
            String expect = reqString(obj, "expect");
            int count = optInt(obj, "count", 1);
            if (count < 0) throw new IllegalArgumentException(ctx + ": 'count' must be >= 0");
            scenes.add(new Scene(
                name, partner, offset, aim, fieldWork, time, keyCode,
                beforeTick, actionTick, shotRange[0], shotRange[1], shotEvery,
                checkTick, resultTick, duration, setup, expect, count
            ));
        }
        return new Suite(suiteName, worldName, List.copyOf(scenes));
    }

    /** Expands {@code {x y z}} coordinates relative to {@code (ox, oy, oz)}. */
    public static String formatRelative(String line, double ox, double oy, double oz) {
        return REL_COORD.matcher(line).replaceAll(m -> {
            double x = ox - 0.5 + Double.parseDouble(m.group(1));
            double y = oy + Double.parseDouble(m.group(2));
            double z = oz - 0.5 + Double.parseDouble(m.group(3));
            return m.group().contains(".")
                ? String.format(Locale.ROOT, "%.2f %.2f %.2f", x, y, z)
                : (int) Math.floor(x) + " " + (int) Math.floor(y) + " " + (int) Math.floor(z);
        });
    }

    private static String reqString(JsonObject obj, String key) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) throw new IllegalArgumentException("Missing string '" + key + "'");
        String value = obj.get(key).getAsString().trim();
        if (value.isEmpty()) throw new IllegalArgumentException("Blank string '" + key + "'");
        return value;
    }

    private static String optString(JsonObject obj, String key, String fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString().trim() : fallback;
    }

    private static boolean optBoolean(JsonObject obj, String key, boolean fallback) {
        return obj.has(key) ? obj.get(key).getAsBoolean() : fallback;
    }

    private static int optInt(JsonObject obj, String key, int fallback) {
        return obj.has(key) ? obj.get(key).getAsInt() : fallback;
    }

    private static double[] reqVec3(JsonObject obj, String key, String ctx) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) throw new IllegalArgumentException(ctx + ": missing array '" + key + "'");
        return parseVec3(obj.getAsJsonArray(key), ctx + "." + key);
    }

    private static double[] optVec3(JsonObject obj, String key, double[] fallback) {
        if (!obj.has(key)) return fallback;
        return parseVec3(obj.getAsJsonArray(key), key);
    }

    private static double[] parseVec3(JsonArray arr, String field) {
        if (arr.size() != 3) throw new IllegalArgumentException(field + " must have exactly 3 numbers");
        return new double[] {arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble()};
    }

    private static int[] optIntPair(JsonObject obj, String key, int[] fallback) {
        if (!obj.has(key)) return fallback;
        JsonArray arr = obj.getAsJsonArray(key);
        if (arr.size() != 2) throw new IllegalArgumentException(key + " must have exactly 2 integers");
        return new int[] {arr.get(0).getAsInt(), arr.get(1).getAsInt()};
    }

    private static List<String> optStringList(JsonObject obj, String key) {
        if (!obj.has(key)) return List.of();
        JsonArray arr = obj.getAsJsonArray(key);
        List<String> out = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) out.add(arr.get(i).getAsString());
        return List.copyOf(out);
    }
}
