import dev.companions.*;
import dev.companions.action.OfficialMoveCatalog;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

// Development-only coverage of intent classification. No natural audio, player telemetry, or chat.
public class IntentBench {
    record Case(String group, String phrase, Intent expected, boolean fromVoice, float conf) {
        Case(String group, String phrase, Intent expected) { this(group, phrase, expected, false, 1.0f); }
    }
    static final List<String> NAMES = List.of("Chama", "Charmeleon");
    // Check the destination too. A fetch instead of mining is still EXECUTE.
    static void english(List<Case> cases, Object target, String... phrases) {
        for (String phrase : phrases) {
            for (String who : List.of("", "Squirtle, ")) {
                var raw = who + phrase;
                var order = Orders.INSTANCE.parseOrder(raw, List.of("Squirtle"), false, 1f);
                Object actual = order.getGather() != null ? order.getGather()
                    : order.getPartnerCommand() != null ? order.getPartnerCommand()
                    : order.getFieldCommand() != null ? order.getFieldCommand() : order.getMoveId();
                if (!target.equals(actual) || !Objects.equals(order.getName(), who.isEmpty() ? null : "squirtle")
                        || order.isGatherRequest() != target.equals("cut"))
                    throw new AssertionError(raw + " expected " + target + ", got " + order);
                cases.add(new Case("en_orders", raw, Intent.EXECUTE));
                // Like “não me defende”, a negative guard order explicitly switches defense off.
                if (target == FieldCommand.GUARD_ON) {
                    var off = Orders.INSTANCE.parseOrder(who + "don't " + phrase, List.of("Squirtle"), false, 1f);
                    if (off.getIntent() != Intent.EXECUTE || off.getFieldCommand() != FieldCommand.GUARD_OFF)
                        throw new AssertionError("Defense remained on for " + raw);
                } else {
                    cases.add(new Case("en_stop", who + "don't " + phrase, Intent.STOP));
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        var cases = new ArrayList<Case>();
        for (String who : List.of("", "Charmeleon, ", "Chama, ", "CHAMA "))
            for (String verb : List.of("", "usa ", "use ", "solta ", "dispare "))
                for (String move : List.of("Flamethrower", "lança-chamas aqui", "flame thrower neste bloco", "lanca chamas ali!"))
                    cases.add(new Case("direct", who + verb + move, Intent.EXECUTE));
        for (String who : List.of("", "Chama, ", "Charmeleon, ", "CHAMA, "))
            for (String variant : List.of(
                "lance lança-chamas aqui", "manda lança-chamas nesse bloco", "dispara flamethrower no bloco",
                "atira um lança-chamas aqui", "solta flame thrower naquele ali", "faz um lança-chamas aqui",
                "lança flamethrower", "use o lança-chamas no bloco", "mande lança-chamas ali",
                "quero que use flamethrower aqui"))
                cases.add(new Case("paraphrase", who + variant, Intent.EXECUTE));
        for (String who : List.of("", "Chama, ", "Charmeleon, ", "CHAMA, ")) {
            for (String request : List.of("ataca o da esquerda", "ataca um deles", "usa golpe de fogo", "use fogo", "usa fogo ali",
                "solta um golpe de fogo", "atira nela", "ataque o outro", "qual dos dois?"))
                cases.add(new Case("ambiguous", who + request, Intent.ASK));
            for (String stop : List.of("para!", "não usa fogo, espera", "não use Flamethrower", "pare", "stop",
                "cancele", "espera", "não ataca o zumbi", "não solta lança-chamas", "interrompa"))
                cases.add(new Case("negative", who + stop, Intent.STOP));
            for (String noise : List.of("ele disse ‘ataca o zumbi’", "o que é flamethrower?", "bom dia", "ela usa lança-chamas",
               "você sabe voar?", "se eu disser para, pare", "pode me ouvir?", "como vai o treino?", "é fogo ou gelo?", "olha aquele bloco"))
                cases.add(new Case("conversation", who + noise, Intent.IGNORE));
        }
        // Gather safety and low-confidence voice checks.
        for (String g : List.of("corta essa árvore", "usar cut aqui", "coleta madeira"))
            cases.add(new Case("gather", g, Intent.EXECUTE));
        for (String badWood : List.of("queima a árvore para coletar", "usa lança-chamas na madeira", "incendia o tronco"))
            cases.add(new Case("fire_wood", badWood, Intent.ASK));
        cases.add(new Case("voice_low", "usa lança-chamas aqui", Intent.ASK, true, 0.45f));
        cases.add(new Case("voice_high", "usa lança-chamas aqui", Intent.EXECUTE, true, 0.90f));
        cases.add(new Case("confirm", "sim", Intent.CONFIRM));
        cases.add(new Case("deny", "não", Intent.DENY));
        for (String phrase : List.of("não dispare lança-chamas", "Chama, não solte fogo",
                "nao colete madeira", "Charmeleon não pegue esse tronco", "não derrube aquela árvore")) {
            cases.add(new Case("negated_text", phrase, Intent.STOP));
            cases.add(new Case("negated_voice", phrase, Intent.STOP, true, 0.30f));
        }
        cases.add(new Case("conversation", "ele disse não colete madeira", Intent.IGNORE));
        cases.add(new Case("conversation", "não coletei madeira", Intent.IGNORE));

        for (String who : List.of("", "Chama, ")) {
            for (String order : List.of("usa choque do trovão", "usa Thunderbolt", "use thunderbolt ali", "solta bola sombria no alvo", "usa esfera de aura", "use aura sphere ali",
                "usa jato d'água", "manda um jato de água", "ataca com investida", "usa mordida aqui", "faz um ataque rápido",
                "solta tempestade de folhas ali na frente", "usa rajada de fogo", "usa fogo fátuo", "ataque de areia"))
                cases.add(new Case("official", who + order, Intent.EXECUTE, true, 0.90f));
            for (String order : List.of("usa choque do trovão", "ataca com investida"))
                cases.add(new Case("official_uncertain", who + order, Intent.ASK, true, 0.40f));
            for (String order : List.of("não usa choque do trovão", "não ataca com investida", "não solta bola sombria"))
                cases.add(new Case("official_stop", who + order, Intent.STOP, true, 0.90f));
            // Plain words that are also move names, questions and gossip must not fire anything.
            for (String order : List.of("mordida", "canção", "presente", "retorno", "névoa", "confusão", "explosão",
                "ele usa choque do trovão", "o que é bola sombria?", "ela disse usa thunderbolt", "usa a mesa", "faz um café"))
                cases.add(new Case("official_noise", who + order, Intent.IGNORE, true, 0.90f));
        }

        for (String phrase : List.of("busca", "pega os itens", "vem", "fica", "segue")) {
            cases.add(new Case("partner", phrase, Intent.EXECUTE));
            cases.add(new Case("partner_voice", "Chama, " + phrase, Intent.EXECUTE, true, 0.90f));
            cases.add(new Case("partner_uncertain", phrase, Intent.ASK, true, 0.30f));
            cases.add(new Case("partner_stop", "não " + phrase, Intent.STOP));
            cases.add(new Case("partner_noise", "ele disse " + phrase, Intent.IGNORE));
        }

        english(cases, PartnerCommand.FETCH, "fetch", "pick up those items", "pick it up", "bring me the drops");
        english(cases, PartnerCommand.COME, "come here", "please come back", "return to me");
        english(cases, PartnerCommand.STAY, "stay", "stay put", "hold position");
        english(cases, PartnerCommand.FOLLOW, "follow me", "come with me");
        english(cases, FieldCommand.ATTACK, "attack", "hit that zombie", "fight the monster");
        english(cases, FieldCommand.WORK, "work here", "cook the meat", "water the crops", "harvest");
        english(cases, FieldCommand.HELP, "help here", "help me out here", "keep helping");
        english(cases, FieldCommand.ON, "enable field work", "turn on work");
        english(cases, FieldCommand.OFF, "turn off field work", "disable work");
        english(cases, FieldCommand.GUARD_ON, "protect me", "guard me");
        english(cases, FieldCommand.GUARD_OFF, "guard off", "stop defending me");
        english(cases, "cut", "get some wood", "go get me some wood", "chop down that tree", "gather logs for me", "use Cut");
        english(cases, FieldCommand.GATHER, "mine", "mine here");
        english(cases, Gather.STONE, "mine stone", "collect some rocks");
        english(cases, Gather.ORE, "mine ore", "get some ores");
        for (var kind : List.of(Gather.COAL, Gather.IRON, Gather.COPPER, Gather.GOLD, Gather.REDSTONE,
                Gather.LAPIS, Gather.DIAMOND, Gather.EMERALD)) {
            String material = kind.name().toLowerCase(Locale.ROOT);
            english(cases, kind, "get some " + material, "mine " + material + " ore");
        }
        english(cases, "flamethrower", "use Flamethrower there", "cast Flame Thrower");
        english(cases, "thunderbolt", "use Thunderbolt there", "attack with Thunderbolt");
        for (var entry : OfficialMoveCatalog.INSTANCE.getNames().entrySet())
            english(cases, entry.getKey(), "use " + entry.getValue().get(1) + " there");
        for (String phrase : List.of("stop", "cancel that", "don't attack", "Squirtle do not mine stone",
                "please don’t use Thunderbolt", "never attack", "dont get wood", "wait", "stop following me"))
            cases.add(new Case("en_stop", phrase, Intent.STOP));
        for (String phrase : List.of("yes", "confirm", "go ahead"))
            cases.add(new Case("en_confirm", phrase, Intent.CONFIRM));
        for (String phrase : List.of("no", "decline", "no thanks"))
            cases.add(new Case("en_deny", phrase, Intent.DENY));
        for (String phrase : List.of("he said attack", "do you want wood?", "if I say yes", "I need help",
                "what is Thunderbolt?", "cook the bulb", "attack or stay", "use Thunderbolt but don't attack", "Unknown, mine stone"))
            cases.add(new Case("en_noise", phrase, Intent.IGNORE));
        for (String phrase : List.of("come here", "get some wood", "attack", "help here", "use Thunderbolt there"))
            cases.add(new Case("en_voice", phrase, Intent.EXECUTE, true, 1f));
        for (String phrase : List.of("this game is really fun", "what should we have for dinner", "maybe tomorrow"))
            cases.add(new Case("en_voice_noise", phrase, Intent.IGNORE, true, 1f));

        var englishNames = List.of("Squirtle");
        for (int rep = 0; rep < 3; rep++)
            for (var c : cases) Orders.INSTANCE.parseOrder(c.phrase, c.group.startsWith("en_") ? englishNames : NAMES, c.fromVoice, c.conf);
        var lines = new ArrayList<String>();
        lines.add("grupo\tfrase\tesperado\tobtido\tns");
        int bad = 0;
        int missedStops = 0;
        var summary = new LinkedHashMap<String, int[]>();
        for (var c : cases) {
            long before = System.nanoTime();
            var names = c.group.startsWith("en_") ? englishNames : NAMES;
            var actual = Orders.INSTANCE.parseOrder(c.phrase, names, c.fromVoice, c.conf).getIntent();
            if (c.group.startsWith("en_") && actual != c.expected)
                throw new AssertionError(c.phrase + " expected " + c.expected + ", got " + actual);
            long ns = System.nanoTime() - before;
            int[] n = summary.computeIfAbsent(c.group, k -> new int[2]);
            n[1]++;
            if (actual == c.expected) n[0]++;
            if (actual == Intent.EXECUTE && c.expected != Intent.EXECUTE) bad++;
            if (c.expected == Intent.STOP && actual != Intent.STOP) missedStops++;
            lines.add(c.group + "\t" + c.phrase + "\t" + c.expected + "\t" + actual + "\t" + ns);
        }
        Files.write(Path.of(args[0]), lines, StandardCharsets.UTF_8);
        summary.forEach((k, n) -> System.out.println(k + " " + n[0] + "/" + n[1]));
        System.out.println("undue actions " + bad);
        System.out.println("missed stops " + missedStops);
        if (bad != 0) throw new AssertionError("Undue actions: " + bad);
        if (missedStops != 0) throw new AssertionError("Missed stops: " + missedStops);
    }
}
