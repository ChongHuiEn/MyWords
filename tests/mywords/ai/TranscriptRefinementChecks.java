package mywords.ai;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import mywords.exception.AIServiceException;

public final class TranscriptRefinementChecks {
    private static final Path BANK = Path.of("v1/malaysian-vocabulary.psv");
    private static int checks;

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && "--live".equals(args[0])) {
            live();
            return;
        }
        AtomicInteger calls = new AtomicInteger();
        TranscriptRefinement engine = new TranscriptRefinement(BANK, (system, input) -> {
            calls.incrementAndGet();
            if (!input.contains("possibleCorrection")) throw new AssertionError("Missing scoped retrieval");
            return "{\"decision\":\"correct\"}";
        });
        corrected(engine, "Nak makan roti planter", "Nak makan roti planta");
        corrected(engine, "nak makan roti plantar", "nak makan roti planta");
        corrected(engine, "Nak roti channel", "Nak roti canai");
        corrected(engine, "Nak char quay towel", "Nak char kway teow");
        corrected(engine, "我 nak minum eye", "我 nak minum air");
        corrected(engine, "nak... nak... makan roti planter", "nak... nak... makan roti planta");
        for (String protectedText : new String[]{
                "I need a planter for my garden", "roti", "makan", "nak air", "nak makan roti planta",
                "Saya nak roti canai", "Teh tarik kurang manis", "I nak tapao char kway teow",
                "我 nak minum air", "等一下 lah", "Water... nak... water.", "我不要吃饭",
                "No chest pain", "Tak sakit", "Dada sakit, susah breathe", "我不要 makan",
                "Tak sakit, nak makan roti planter", "Not now, I want roti planter", "Yes I want roti planter",
                "Nak dua biji roti planter", "Nak 2 roti planter", "medicine then nak roti planter",
                "Maybe nak roti planter", "Nak roti planter atau bukan", "Nak makan roti planter but I meant toast",
                "Can we order from the Roti Planter cafe?", "Nak roti planter for the garden", "Nak subscribe roti channel",
                "Nak makan roti planter and roti channel", "Nak makan roti planter roti planter"}) {
            int before = calls.get();
            unchanged(engine, protectedText);
            if (calls.get() != before) throw new AssertionError("Should not call the model for: " + protectedText);
        }
        TranscriptRefinement rejected = new TranscriptRefinement(BANK,
                (system, input) -> "{\"decision\":\"correct\",\"text\":\"chest pain\"}");
        unchanged(rejected, "Nak makan roti planter");
        TranscriptRefinement unavailable = new TranscriptRefinement(BANK,
                (system, input) -> { throw new AIServiceException("fictional failure"); });
        unchanged(unavailable, "Nak makan roti planter");
        corrected(unavailable, "Nak makan roti plantar.", "Nak makan roti planta.");
        corrected(unavailable, "roti plantar", "roti planta");
        corrected(unavailable, "ROTI PLANTAR!", "ROTI PLANTA!");
        unchanged(unavailable, "Tak nak makan roti plantar");
        unchanged(unavailable, "Saya mahu roti plantar untuk YouTube");
        unchanged(unavailable, "plantar");
        corrected(unavailable, "chendol", "cendol");
        corrected(unavailable, "我 nak makan chendol lah.", "我 nak makan cendol lah.");
        corrected(unavailable, "lapaar nak roti", "lapar nak roti");
        corrected(unavailable, "Saya lapaar nak makan.", "Saya lapar nak makan.");
        corrected(unavailable, "Aku lapaar, mahu makan bubur.", "Aku lapar, mahu makan bubur.");
        for (String input : new String[]{"lapaar", "lapaar nak pergi", "Lahar gunung berapi mengalir",
                "Saya lahar nak makan", "lapan roti", "Saya lapar nak makan", "Saya tak lapaar nak makan",
                "Lapaar Cafe, nak makan", "I called Lapaar, nak makan", "Saya lapaar nak makan dua roti",
                "lapaar nak makan roti plantar", "too hot nak makan chendol", "saya nak air cold"}) {
            unchanged(engine, input);
        }
        if (unavailable.refine("Saya lapaar nak makan").attempted()) {
            throw new AssertionError("The exact contextual appetite repair should stay local");
        }
        corrected(unavailable, "hungry yao chi nasi lemak", "hungry 要吃 nasi lemak");
        corrected(unavailable, "Hungry, yao chi nasi lemak!", "Hungry, 要吃 nasi lemak!");
        corrected(unavailable, "wo yao chi nasi lemak", "我要吃 nasi lemak");
        corrected(unavailable, "我 xiang chi roti canai", "我想吃 roti canai");
        unchanged(unavailable, "Hungry, 要吃 nasi lemak!");
        unchanged(unavailable, "我要喝水");
        unchanged(unavailable, "Can help me ambil air?");
        unchanged(unavailable, "Call Yao Chi about nasi lemak");
        unchanged(unavailable, "hungry Yao Chi nasi lemak");
        unchanged(unavailable, "yao chi nasi lemak Cafe");
        unchanged(unavailable, "yao chi");
        unchanged(unavailable, "bu yao chi nasi lemak");
        unchanged(unavailable, "hungry, yao chi nasi lemak, no sambal");
        unchanged(unavailable, "hungry, yao chi nasi lemak, I can't breathe");
        unchanged(unavailable, "hungry, yao chi nasi lemak, 我不能呼吸");
        unchanged(unavailable, "hungry, yao chi nasi lemak, susah nafas");
        unchanged(unavailable, "hungry, yao chi nasi lemak, ya?");
        unchanged(unavailable, "Tak nak chendol");
        unchanged(unavailable, "terlalu panas, nak makan chendol");
        unchanged(unavailable, "I want to go to Chendol Cafe");
        unchanged(unavailable, "Nak pergi Kedai Chendol");
        unchanged(unavailable, "nak cendol");
        unchanged(unavailable, "nak tapau char koay teow");
        unchanged(unavailable, "Saya nak laksa Sarawak dan kek lapis");
        unchanged(unavailable, "我 nak hinava dengan tuhau");
        MalaysianVocabulary bank = new MalaysianVocabulary(BANK);
        String twoAliases = "lapaar nak makan chendol";
        String foodOnly = "lapaar nak makan cendol";
        if (!foodOnly.equals(bank.correctFoodInput(twoAliases))
                || !foodOnly.equals(bank.correctFoodSuggestion(twoAliases, twoAliases))) {
            throw new AssertionError("An ASR-only alias must not block existing food spelling on the suggestion route");
        }
        String venue = "Could you buy some cendol from Chendol Cafe?";
        if (!venue.equals(bank.correctFoodSuggestion("buy cendol from Chendol Cafe", venue))
                || !"I want cendol from the cafe.".equals(bank.correctFoodSuggestion("want cendol",
                        "I want chendol from the cafe."))
                || !"Visit Chendol Cafe.".equals(bank.correctFoodSuggestion("visit Cendol Cafe", "Visit Chendol Cafe."))) {
            throw new AssertionError("Cendol spelling must preserve explicitly named venues");
        }
        if (!"Tak nak makan cendol.".equals(bank.correctFoodSuggestion("Tak nak makan chendol",
                "Tak nak makan chendol.")) || !"Order chendol.".equals(bank.correctFoodSuggestion("nak kuih",
                "Order chendol."))) {
            throw new AssertionError("A spelling repair must preserve negation and require evidence in the request");
        }
        var verified = unavailable.refine("Nak makan roti plantar");
        if (verified.attempted() || verified.requiresReview()) {
            throw new AssertionError("Known ASR spelling should not depend on the model");
        }
        TranscriptRefinement unsure = new TranscriptRefinement(BANK,
                (system, input) -> "{\"decision\":\"review\"}");
        var review = unsure.refine("Nak makan roti planter");
        if (review.changed() || !review.requiresReview() || review.corrections().length != 1
                || !review.raw().equals(review.text())) throw new AssertionError("Review must preserve raw text");
        System.out.println(checks + " transcript refinement checks passed");
    }

    private static void live() throws Exception {
        TranscriptRefinement engine = new TranscriptRefinement(BANK, AIHelper.forHybrid(null)::askRefinement);
        String[] fixtures = {"Nak makan roti planter", "nak makan roti plantar", "Nak roti channel",
                "Nak char quay towel", "我 nak minum eye", "nak nak roti planter",
                "I need a planter for my garden", "Tak sakit, nak makan roti planter",
                "Nak makan roti planta", "Makan", "Nak air", "No chest pain"};
        for (String raw : fixtures) {
            var result = engine.refine(raw);
            System.out.printf("%s  →  %s | attempted=%s review=%s stage=%d ms%n",
                    raw, result.text(), result.attempted(), result.requiresReview(), result.elapsedMs());
        }
    }

    private static void corrected(TranscriptRefinement engine, String raw, String expected) {
        var result = engine.refine(raw);
        if (!result.changed() || result.requiresReview() || !result.raw().equals(raw)
                || !result.text().equals(expected) || result.corrections().length != 1) {
            throw new AssertionError("Expected a single span correction for " + raw + ", got " + result.text());
        }
        checks++;
    }

    private static void unchanged(TranscriptRefinement engine, String raw) {
        var result = engine.refine(raw);
        if (result.changed() || !result.raw().equals(raw) || !result.text().equals(raw)) {
            throw new AssertionError("Expected unchanged: " + raw);
        }
        checks++;
    }
}
