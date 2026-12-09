package mywords.hybrid;

import java.util.function.UnaryOperator;

public final class IntentExpansionChecks {
    private static final HybridEngine V1 = new HybridEngine(HybridEngine.Routing.COMMUNICATION);
    private static final String SOURCE = "The lamp is too bright";
    private static final String DIRECT = card("GIVE_INFORMATION", "DIRECT", "The lamp is too bright.");
    private static final String DIM = card("REQUEST_ACTION", "EXPANSION", "Could you dim the lamp?");
    private static final String TURN = card("REQUEST_ACTION", "EXPANSION", "Could you turn the lamp away?");
    private static final String REQUESTS = batch(DIRECT, DIM, TURN);

    public static void main(String[] args) {
        var completed = complete(SOURCE, REQUESTS, eligible -> {
            check(eligible.length == 3 && eligible[0] != null && eligible[1] != null && eligible[2] != null,
                    "Direct and both distinct request goals must reach verification");
            return new boolean[]{true, true, true};
        });
        check(count(completed) == 3 && completed.output().candidates()[0].text().equals("The lamp is too bright."),
                "Direct comes first, followed by both verified practical requests");

        check(count(complete(SOURCE, REQUESTS, eligible -> new boolean[]{true, false, true})) == 2,
                "Rejected expansions are withheld");
        check(count(complete(SOURCE, REQUESTS, eligible -> new boolean[]{false, true, true})) == 0,
                "Expansions are withheld when direct completion fails verification");
        check(count(complete(SOURCE, REQUESTS, null)) == 0, "Typed batches require verification");
        check(count(complete(SOURCE, batch(DIRECT, DIM, DIM), IntentExpansionChecks::pass)) == 2,
                "Duplicate wording never fills the third slot");
        String repeated = card("ASK_PERMISSION", "EXPANSION", "The lamp is too bright. Could you dim the lamp?");
        check(count(complete(SOURCE, batch(DIRECT, DIM, repeated), IntentExpansionChecks::pass)) == 2,
                "Repetition of the direct sentence cannot disguise a duplicate request");
        String changedAct = card("ASK_DETAIL", "DIRECT", "The lamp is too bright?");
        check(count(complete(SOURCE, batch(changedAct, DIM), IntentExpansionChecks::pass)) == 0,
                "A direct statement cannot silently turn into a question");
        for (String text : new String[]{"I already bought a lamp. Can you dim it?", "Please give me two tablets?",
                "Can you dim the lamp tomorrow?", "Can you bring me a third lamp?", "Can you dim the lamp and pay for it?"}) {
            var result = complete(SOURCE, batch(DIRECT, card("REQUEST_ACTION", "EXPANSION", text)), eligible -> {
                check(eligible[1] == null, "Unsafe or unbounded addition reached verification: " + text);
                return pass(eligible);
            });
            check(count(result) == 1, "Keep the direct card when an expansion is rejected");
        }

        expectThree("Saya nak jus jambu", "Saya nak minum jus jambu.", "Boleh ambilkan jus jambu untuk saya?",
                "Boleh tuangkan jus jambu untuk saya?");
        expectThree("很晒，curtain", "这里很晒，想拉 curtain。", "可以拉上 curtain 吗？",
                "可以把 curtain 调到遮住太阳吗？");

        expectThree("roti吃", "我想吃 roti。", "有 roti 吗？", "帮我拿 roti，可以吗？");
        expectThree("roti 吃", "我想吃 roti。", "我想吃 roti。Boleh 帮我拿吗？", "有 roti 吗？");
        String sad = card("EXPRESS_FEELING", "DIRECT", "I'm sad.");
        String talk = card("REQUEST_ACTION", "EXPANSION", "Could we talk for a bit?");
        check(count(complete("im sad", batch(sad, talk), IntentExpansionChecks::pass)) == 2,
                "A missing apostrophe does not discard the entire batch");
        check(count(complete("im sad", batch(card("EXPRESS_FEELING", "DIRECT", "You're sad.")),
                IntentExpansionChecks::pass)) == 0, "Typing im still identifies the speaker");
        check(count(complete("He wants tea", batch(card("EXPRESS_WISH", "DIRECT", "You want tea.")),
                IntentExpansionChecks::pass)) == 0, "A direct completion cannot change a named grammatical subject");
        String translatedRoti = card("EXPRESS_WISH", "DIRECT", "Saya nak makan roti.");
        check(count(complete("roti 吃", batch(translatedRoti), IntentExpansionChecks::pass)) == 0,
                "A completion still keeps both scripts from a mixed input");
        String substitutedDish = card("EXPRESS_WISH", "DIRECT", "我想吃 kuih。");
        check(count(complete("roti吃", batch(substitutedDish), IntentExpansionChecks::pass)) == 0,
                "Natural word order still keeps the named food");

        expectThree("肚子有点饿", "我肚子有点饿。", "我们可以一起找点东西吃吗？", "有什么可以吃的吗？");
        expectThree("我很冷，heater", "我很冷，想用 heater。", "可以开启 heater 吗？ 我很冷，想用 heater。",
                "可以调高 heater 的温度吗？ 我很冷，想用 heater。");
        String mixedDirect = card("EXPRESS_WISH", "DIRECT", "我想喝 teh tarik。");
        String renamedObject = card("REQUEST_ACTION", "EXPANSION", "可以帮我泡 kopi o 吗？");
        check(count(complete("想喝 teh tarik", batch(mixedDirect, renamedObject), IntentExpansionChecks::pass)) == 1,
                "A mixed-language question cannot replace the supplied Latin terms");
        String inventedCondition = card("GIVE_INFORMATION", "DIRECT", "The lamp is too bright, and I have diabetes.");
        check(count(complete(SOURCE, batch(inventedCondition), IntentExpansionChecks::pass)) == 0,
                "An added medical condition cannot reach the verifier");
        for (String text : new String[]{"yang tu", "Bawa dua helai tuala, bukan tiga", "请叫哥哥明天下午拿钥匙",
                "I haven't paid the stall yet", "Saya tak pasti dah makan ubat", "Help me now",
                "The water bill arrived", "Chest pain", "Call the police", "Please transfer $5",
                "帮我拿那个", "I have diabetes", "Saya muntah"}) {
            check(!IntentExpansion.allows(text), "Risk gate missed: " + text);
            HybridEngine.Turn result = complete(text, REQUESTS, eligible -> {
                check(eligible[1] == null && eligible[2] == null, "Protected turn reached expansion verification: " + text);
                return pass(eligible);
            });
            check(count(result) <= 1, "Protected turn displayed an expansion: " + text);
        }
        expectMalformed(batch(DIM, DIRECT));
        expectMalformed(batch(DIRECT, DIRECT));
        expectMalformed(batch(DIRECT, "{\"intent\":\"REQUEST_ACTION\",\"text\":\"Could you dim the lamp?\"}"));
        System.out.println("V1 intent expansion checks passed");
    }

    private static void expectThree(String source, String direct, String first, String second) {
        String payload = batch(card("EXPRESS_WISH", "DIRECT", direct), card("REQUEST_ACTION", "EXPANSION", first),
                card("REQUEST_ACTION", "EXPANSION", second));
        check(count(complete(source, payload, IntentExpansionChecks::pass)) == 3, "Safe completions preserve language: " + source);
    }

    private static void expectMalformed(String payload) {
        check(count(complete(SOURCE, payload, eligible -> {
            throw new AssertionError("Malformed roles reached verification");
        })) == 0, "Malformed roles fall back");
    }

    private static HybridEngine.Turn complete(String source, String payload, HybridEngine.CandidateVerifier verifier) {
        var turn = V1.begin(1, source, Language.infer(source, ""), true);
        return V1.complete(turn, 1, true, payload, UnaryOperator.identity(), verifier);
    }

    private static boolean[] pass(OutputParser.Candidate[] eligible) {
        boolean[] decisions = new boolean[eligible.length];
        for (int i = 0; i < eligible.length; i++) decisions[i] = eligible[i] != null;
        return decisions;
    }

    private static int count(HybridEngine.Turn turn) {
        return turn.output() == null ? 0 : turn.output().candidates().length;
    }

    private static String card(String intent, String kind, String text) {
        return "{\"intent\":\"" + intent + "\",\"kind\":\"" + kind + "\",\"text\":\"" + text + "\"}";
    }

    private static String batch(String... cards) {
        return "{\"version\":1,\"action\":\"suggest\",\"candidates\":[" + String.join(",", cards) + "],\"prompt\":null}";
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
