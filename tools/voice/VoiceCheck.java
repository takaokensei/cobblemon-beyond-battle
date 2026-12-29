import dev.companions.Orders;
import dev.companions.VoicePhrases;
import dev.companions.speech.SpeechFiles;
import dev.companions.speech.SpeechRecognizer;
import dev.companions.speech.VoiceLanguage;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Downloads each recognizer model as the game does and gives it spoken orders. No game and no microphone. */
public class VoiceCheck {
    // The voices are synthetic. They prove the library, both models and the word lists, not accuracy with real players.
    private static final List<String> PT_EXPECTED = List.of(
        "vem-aqui|venha aqui", "segue|segue", "para|para", "busca-os-itens|busca os itens",
        "usa-lanca-chamas|usa lança chamas", "usa-choque-do-trovao|usa choque do trovão",
        "usa-jato-de-agua|usa jato de água", "usa-ataque-rapido|usa ataque rápido",
        "nao-usa-lanca-chamas|não usa lança chamas", "chat-esse-jogo|");

    private static final List<String> EN_EXPECTED = List.of(
        "come-here|come here", "stay-here|stay here", "follow-me|follow me", "stop|stop",
        "fetch-the-items|fetch the items", "use-flamethrower|use flame thrower",
        "use-thunderbolt|use thunderbolt", "use-water-gun|use water gun",
        "use-quick-attack|use quick attack", "chop-that-tree|chop that tree",
        "dont-use-flamethrower|don't use flame thrower",
        "chat-this-game|", "chat-weather|", "chat-dinner|");

    public static void main(String[] args) throws Exception {
        Path samples = Path.of(args[0]), root = Path.of(args[1]);
        var out = new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8);
        out.println(System.getProperty("os.name") + " " + SpeechFiles.INSTANCE.getPlatform() + " " + root.toAbsolutePath());

        boolean ok = true;
        ok &= runLanguage(out, VoiceLanguage.PT, samples, root, PT_EXPECTED);
        ok &= runLanguage(out, VoiceLanguage.EN, samples.resolve("en"), root, EN_EXPECTED);

        // Verify EN maps cleanly from Minecraft language codes and never touches PT.
        if (VoiceLanguage.fromMinecraft("en_us") != VoiceLanguage.EN
            || VoiceLanguage.fromMinecraft("en_gb") != VoiceLanguage.EN
            || VoiceLanguage.fromMinecraft("pt_br") != VoiceLanguage.PT) {
            throw new AssertionError("VoiceLanguage.fromMinecraft mapping failed");
        }
        // The game in English does not take Portuguese away from who speaks it.
        if (VoiceLanguage.choose("en_us", "pt", null, false) != VoiceLanguage.PT
            || VoiceLanguage.choose("en_us", "en", null, true) != VoiceLanguage.PT
            || VoiceLanguage.choose("en_us", "en", null, false) != VoiceLanguage.EN
            || VoiceLanguage.choose("pt_br", "en", null, false) != VoiceLanguage.PT
            || VoiceLanguage.choose("en_us", "pt", "en", true) != VoiceLanguage.EN) {
            throw new AssertionError("VoiceLanguage.choose picked the wrong language");
        }
        if (!ok) throw new AssertionError("Voice check failed");
    }

    private static boolean runLanguage(
        java.io.PrintStream out,
        VoiceLanguage lang,
        Path samples,
        Path root,
        List<String> expected
    ) throws Exception {
        out.println("--- " + lang.name() + " (" + lang.getModelName() + ") ---");
        long start = System.nanoTime();
        float[] last = {0};
        SpeechFiles.INSTANCE.prepare(root, lang, part -> { last[0] = part; return kotlin.Unit.INSTANCE; });
        if (!SpeechFiles.INSTANCE.ready(root, lang)) throw new AssertionError("Not installed: " + lang);
        out.printf("setup %d ms, progress %.2f%n", (System.nanoTime() - start) / 1_000_000, last[0]);
        start = System.nanoTime();
        boolean ok = true;
        try (var recognizer = new SpeechRecognizer(root, VoicePhrases.INSTANCE.allFor(lang.getCode()), VoicePhrases.INSTANCE.shortFor(lang.getCode()), lang)) {
            out.printf("load %d ms%n", (System.nanoTime() - start) / 1_000_000);
            for (String row : expected) {
                String[] parts = row.split("\\|", -1);
                byte[] wav = Files.readAllBytes(samples.resolve(parts[0] + ".wav"));
                short[] audio = new short[(wav.length - 44) / 2];
                ByteBuffer.wrap(wav, 44, audio.length * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(audio);
                start = System.nanoTime();
                var heard = recognizer.recognize(audio);
                var order = Orders.INSTANCE.parseOrder(heard.getText(), List.of(), true, heard.getConfidence());
                // Conversation may match loose words, but it must never become an order.
                boolean pass = parts[1].isEmpty() ? order.getIntent().name().equals("IGNORE")
                    : heard.getText().equals(parts[1]) && List.of("EXECUTE", "STOP").contains(order.getIntent().name());
                ok &= pass;
                out.printf("%s  [%s] %s -> \"%s\" %.2f %s %d ms%n", pass ? "PASS" : "FAIL", lang.getCode(),
                    parts[0], heard.getText(), heard.getConfidence(), order.getIntent(), (System.nanoTime() - start) / 1_000_000);
            }
        }
        return ok;
    }
}
