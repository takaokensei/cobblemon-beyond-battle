import dev.companions.Orders;
import dev.companions.VoicePhrases;
import dev.companions.speech.SpeechRecognizer;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Measures BEFORE (VoicePhrases.all only) vs AFTER (active partner sound-alikes) using the real
 * SpeechRecognizer, VoicePhrases and Orders.parseOrder on synthetic PT-BR WAVs.
 * Run with: java -cp <jar:kotlin:voice_libs> tools/voice/NamesByEarBench.java <wav_dir> <vosk_root>
 */
public class NamesByEarBench {
    private record Case(List<String> team, String spoken, String species) {}

    private static final List<Case> POSITIVE = List.of(
        new Case(List.of("Squirtle", "Charizard", "Pikachu"), "Squirtle, minere pedra", "squirtle"),
        new Case(List.of("Squirtle", "Charizard", "Pikachu"), "Charizard, usa lança chamas", "charizard"),
        new Case(List.of("Squirtle", "Charizard", "Pikachu"), "Pikachu, vem aqui", "pikachu"),
        new Case(List.of("Squirtle", "Charizard", "Pikachu"), "Charizard, para", "charizard"),
        new Case(List.of("Squirtle", "Charizard", "Pikachu"), "Squirtle, busca os itens", "squirtle"),
        new Case(List.of("Squirtle", "Charizard", "Pikachu"), "Pikachu, usa choque do trovão", "pikachu"),
        new Case(List.of("Bulbasaur", "Blastoise", "Venusaur"), "Bulbasaur, corta a árvore", "bulbasaur"),
        new Case(List.of("Bulbasaur", "Blastoise", "Venusaur"), "Blastoise, segue", "blastoise"),
        new Case(List.of("Bulbasaur", "Blastoise", "Venusaur"), "Venusaur, fica aqui", "venusaur"),
        new Case(List.of("Gengar", "Machamp", "Lucario"), "Gengar, para", "gengar"),
        new Case(List.of("Gengar", "Machamp", "Lucario"), "Machamp, minere pedra", "machamp"),
        new Case(List.of("Gengar", "Machamp", "Lucario"), "Lucario, quebra essa pedra", "lucario"),
        new Case(List.of("Eevee", "Umbreon", "Glaceon"), "Eevee, vem aqui", "eevee"),
        new Case(List.of("Eevee", "Umbreon", "Glaceon"), "Umbreon, busca os itens", "umbreon"),
        new Case(List.of("Eevee", "Umbreon", "Glaceon"), "Glaceon, vem", "glaceon"),
        new Case(List.of("Charmeleon", "Charmander", "Mewtwo"), "Charmeleon, busca os itens", "charmeleon"),
        new Case(List.of("Charmeleon", "Charmander", "Mewtwo"), "Charmander, vem aqui", "charmander"),
        new Case(List.of("Charmeleon", "Charmander", "Mewtwo"), "Mewtwo, vem aqui", "mewtwo"),
        new Case(List.of("Dragonite", "Lapras", "Snorlax"), "Dragonite, vem aqui", "dragonite"),
        new Case(List.of("Dragonite", "Lapras", "Snorlax"), "Lapras, segue", "lapras"),
        new Case(List.of("Dragonite", "Lapras", "Snorlax"), "Snorlax, fica aqui", "snorlax")
    );

    private static final List<String> NEGATIVE = List.of(
        "esse jogo é muito legal", "o charizard é muito forte mesmo", "eu adoro o pikachu demais",
        "esse squirtle é bem rápido", "bom dia tudo bem com você", "meu tio chegou cedo ontem",
        "isso está escrito no caderno", "quero um bilhão de blocos aqui", "a carne está pronta na mesa",
        "vamos tomar um chá com risada", "essa música é um baita show", "gosto muito do meu cachorro",
        "mas sempre acontece isso comigo", "você viu onde está a picareta", "meu amigo disse que vai chover",
        "essa casa ficou bonita demais", "olha aquela árvore lá atrás", "não esquece de pegar o pão",
        "ele sempre corre muito rápido", "nós vamos explorar a caverna"
    );

    private static short[] readPcm(Path wavPath) throws Exception {
        byte[] wav = Files.readAllBytes(wavPath);
        short[] audio = new short[(wav.length - 44) / 2];
        ByteBuffer.wrap(wav, 44, audio.length * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(audio);
        return audio;
    }

    public static void main(String[] args) throws Exception {
        Path wavDir = Path.of(args[0]), root = Path.of(args[1]);
        var out = new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8);
        var recognizer = new SpeechRecognizer(root, VoicePhrases.INSTANCE.getAll(), VoicePhrases.INSTANCE.getShort());
        String[] voices = {"faber", "cadu"};

        int posTotal = 0, beforeNamed = 0, afterNamed = 0;
        long totalMs = 0;
        out.println("=== POSITIVE (3 active partners, real VoicePhrases.all + dynamic partner phrases) ===");
        for (int i = 0; i < POSITIVE.size(); i++) {
            var c = POSITIVE.get(i);
            var extra = VoicePhrases.INSTANCE.forPartners(c.team, List.of());
            var extraShort = VoicePhrases.INSTANCE.shortForPartners(c.team);
            for (String v : voices) {
                var pcm = readPcm(wavDir.resolve("pos_" + i + "_" + v + ".wav"));
                var b = recognizer.recognize(pcm, List.of(), List.of());
                var bo = Orders.INSTANCE.parseOrder(b.getText(), c.team, true, b.getConfidence());
                if (c.species.equals(bo.getName())) beforeNamed++;

                long t0 = System.nanoTime();
                var raw = recognizer.recognize(pcm, extra, extraShort);
                var resolved = VoicePhrases.INSTANCE.resolveHeard(raw.getText(), c.team);
                long ms = (System.nanoTime() - t0) / 1_000_000;
                totalMs += ms;
                var ao = Orders.INSTANCE.parseOrder(resolved, c.team, true, raw.getConfidence());
                boolean actOk = ao.getIntent().name().equals("EXECUTE") || ao.getIntent().name().equals("STOP");
                // STOP intentionally clears name in Orders.parseOrder, so check resolved prefix for STOP orders.
                boolean nameOk = c.species.equals(ao.getName()) || (ao.getIntent().name().equals("STOP") && resolved.startsWith(c.species + " "));
                boolean ok = actOk && nameOk;
                if (ok) afterNamed++;
                posTotal++;
                out.printf("%s [%-5s] %-29s | after=\"%s\" -> \"%s\" (%.2f) %s name=%s [%d ms]%n",
                    ok ? "PASS" : "MISS", v, c.spoken, raw.getText(), resolved, raw.getConfidence(), ao.getIntent(), ao.getName(), ms);
            }
        }
        out.printf("%nPOS TOTAL=%d | BEFORE named=%d/%d | AFTER named+action=%d/%d (%.1f%%) | avg=%d ms%n",
            posTotal, beforeNamed, posTotal, afterNamed, posTotal, 100.0 * afterNamed / posTotal, totalMs / posTotal);

        var negTeam = List.of("Squirtle", "Charizard", "Pikachu");
        var negExtra = VoicePhrases.INSTANCE.forPartners(negTeam, List.of());
        var negShort = VoicePhrases.INSTANCE.shortForPartners(negTeam);
        int negTotal = 0, fpBefore = 0, fpAfter = 0;
        out.println("\n=== NEGATIVE CONVERSATION (3 active partners: Squirtle, Charizard, Pikachu) ===");
        for (int i = 0; i < NEGATIVE.size(); i++) {
            String sent = NEGATIVE.get(i);
            for (String v : voices) {
                var pcm = readPcm(wavDir.resolve("neg_" + i + "_" + v + ".wav"));
                var b = recognizer.recognize(pcm, List.of(), List.of());
                var bo = Orders.INSTANCE.parseOrder(b.getText(), negTeam, true, b.getConfidence());
                var raw = recognizer.recognize(pcm, negExtra, negShort);
                var resolved = VoicePhrases.INSTANCE.resolveHeard(raw.getText(), negTeam);
                var ao = Orders.INSTANCE.parseOrder(resolved, negTeam, true, raw.getConfidence());
                boolean actB = bo.getIntent().name().equals("EXECUTE") || bo.getIntent().name().equals("STOP");
                boolean actA = ao.getIntent().name().equals("EXECUTE") || ao.getIntent().name().equals("STOP");
                if (actB) fpBefore++;
                if (actA) fpAfter++;
                negTotal++;
                if (actB || actA) {
                    out.printf("  FP [%-5s] \"%s\" | before=\"%s\" (%s) | after=\"%s\" -> \"%s\" (%.2f, %s)%n",
                        v, sent, b.getText(), bo.getIntent(), raw.getText(), resolved, raw.getConfidence(), ao.getIntent());
                }
            }
        }
        out.printf("%nNEG TOTAL=%d | BEFORE false orders=%d/%d | AFTER false orders=%d/%d%n",
            negTotal, fpBefore, negTotal, fpAfter, negTotal);
    }
}
