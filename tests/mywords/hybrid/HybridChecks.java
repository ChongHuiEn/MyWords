package mywords.hybrid;

import static mywords.hybrid.Language.EN;
import static mywords.hybrid.Language.MS;
import static mywords.hybrid.Language.MIX;
import static mywords.hybrid.Language.ZH;

public class HybridChecks {
    private static int checks;
    private static final String SINGLE = "{\"version\":1,\"action\":\"suggest\",\"candidates\":["
            + "{\"intent\":\"REQUEST_ACTION\",\"text\":\"Please help me open it.\"}],\"prompt\":null}";

    public static void main(String[] args) throws Exception {
        contract();
        screening();
        workflow();
        repairedSpeech();
        languagePreservation();
        revisedRouting();
        System.out.println(checks + " hybrid checks passed");
    }

    private static void revisedRouting() {
        HybridEngine hybrid = new HybridEngine();
        HybridEngine first = new HybridEngine(HybridEngine.Routing.MODEL_FIRST);
        var local = hybrid.begin(20, "Go to the toilet", EN, true);
        check("suggest".equals(local.action()) && !local.modelNeeded(), "hybrid keeps the exact local board match");
        var deferred = first.begin(21, "Go to the toilet", EN, true);
        check(deferred.modelNeeded() && !deferred.generated(), "model-first defers an ordinary exact match");
        var offline = first.complete(deferred, 21, true, null);
        check(offline.candidate() != null && !offline.generated(), "model failure retains the local phrase");
        check(!first.begin(22, "I can't breathe", EN, true).modelNeeded(), "model-first never sends local urgent cue");

        var unclear = hybrid.begin(23, "Could you move that thing over by my chair?", EN, true);
        var focused = hybrid.complete(unclear, 23, true,
                "{\"version\":1,\"action\":\"clarify\",\"candidates\":[],\"prompt\":\"WHICH_ITEM?\"}");
        check(focused.output().prompt().equals("Which item do you mean?") && !focused.generated(),
                "display a focused local question from a bounded provider code");
        String statement = "Can you read the date on my medicine label?";
        var medication = hybrid.begin(24, statement, EN, true);
        check(medication.modelNeeded(), "clear requests about medicine may be repeated");
        check(hybrid.complete(medication, 24, true, reply(statement)).generated(), "allow a faithful medicine quote");
        check(!hybrid.complete(medication, 24, true, reply("Take the medicine today.")).generated(),
                "withhold invented medication advice");
        var spicy = hybrid.begin(25, "Tolong bungkus yang tanpa cili untuk saya", MS, true);
        check(hybrid.complete(spicy, 25, true, reply("Tolong bungkus yang itu untuk saya.")).candidate() == null,
                "without is a meaningful exclusion");
        var correction = hybrid.begin(26, "Book it Tuesday, sorry, Thursday afternoon.", EN, true);
        check(hybrid.complete(correction, 26, true, reply("Please book it Thursday afternoon.")).generated(),
                "clearly superseded weekday may be dropped");
        check(hybrid.complete(correction, 26, true, reply("Please book it Tuesday afternoon.")).candidate() == null,
                "preserve corrected weekday");
        var actor = hybrid.begin(28, "She will bring the spare key.", EN, true);
        check(hybrid.complete(actor, 28, true, reply("I will bring the spare key.")).candidate() == null,
                "a different explicit subject is not the speaker");
        var request = hybrid.begin(29, "Could you open the back gate?", EN, true);
        check(hybrid.complete(request, 29, true, reply("I can open the back gate.")).candidate() == null,
                "do not turn an explicit request into the speaker's offer");
        var correctionWithTime = hybrid.begin(30, "Bring the plate tomorrow, sorry, the bowl.", EN, true);
        check(hybrid.complete(correctionWithTime, 30, true, reply("Please bring the bowl.")).candidate() == null,
                "an object correction does not cancel an earlier time");
        check(hybrid.complete(request, 29, true, reply("I need you to open the back gate.")).generated(),
                "retain an explicit request with addressee agency");
        var twoEvents = hybrid.begin(31, "Meet Eva today, book the hall Tuesday, sorry, Thursday afternoon.", EN, true);
        check(hybrid.complete(twoEvents, 31, true, reply("Meet Eva, book the hall Thursday afternoon.")).candidate() == null,
                "keep a separate event's time when correcting a later date");
        check(hybrid.complete(twoEvents, 31, true, reply("Meet Eva today, book the hall Thursday afternoon.")).generated(),
                "allow dropping the one superseded date");
        var mixed = hybrid.begin(27, "帮我 check 这个 dulu, saya belum habis", MIX, true);
        check(hybrid.complete(mixed, 27, true, reply("Please check 这个，我还没完成。")).candidate() == null,
                "retain Malay with English and Mandarin in the original");
    }

    private static void languagePreservation() {
        HybridEngine engine = new HybridEngine();
        check(Language.infer("Boleh help me carry this?", "en") == MIX, "Latin-script Rojak");
        check(Language.infer("penat, meeting", "en") == MIX, "keep common Malay feeling words in Rojak");
        check(Language.infer("letih sangat", "en") == MS, "recognize a short Malay feeling fragment");
        check(Language.infer("Saya nak ambil beg saya.", "en") == MS, "Malay input with English UI");
        check(Language.infer("Could you pass that book?", "ms") == EN, "English input with Malay UI");
        check(Language.infer("帮我拿这个", "en") == ZH, "Mandarin input with English UI");
        check(Language.infer("帮我 close 这个", "en") == MIX, "Han and Latin mixed speech");
        for (String ui : new String[]{"en", "ms", "zh"}) {
            check(Language.infer("Too hot, nak makan cendol.", ui) == MIX, "food does not change the surrounding English and Malay");
            check(Language.infer("Tak sakit, just tired.", ui) == MIX, "English feeling words count in a Malay negation");
            check(Language.infer("Too hot.", ui) == EN, "the interface does not replace short English input");
            check(Language.infer("No chest pain.", ui) == EN, "English negation does not inherit the interface language");
            check(Language.infer("I want to tapau nasi lemak.", ui) == EN, "borrowed food and takeaway words are not Malay routing cues");
        }
        for (String ui : new String[]{"en", "ms", "zh"}) {
            check(Language.infer("saya nak air cold", ui) == MIX, "recognize cold as English in Malay rojak");
            check(Language.infer("Saya nak cold towel", ui) == MIX, "recognize the same cue in a new request");
            check(Language.infer("Cold towel, please", ui) == EN, "preserve English");
            check(Language.infer("lapar nak roti", ui) == MS, "preserve Malay around loan vocabulary");
            check(Language.infer("roti", ui) == MS, "recognize a standalone local food word");
            check(Language.infer("I want roti", ui) == EN, "a food name alone does not change the language of a sentence");
            check(Language.infer("im sad", ui) == EN, "recognize an English contraction typed without an apostrophe");
            check(Language.infer("bubur", ui) == MS, "keep the language of a reviewed standalone Malay need");
            check(Language.infer("porridge", ui) == EN, "keep the language of a reviewed standalone English need");
            check(Language.infer("lapan roti", ui) == MS, "preserve the actual Malay ASR quantity");
            check(Language.infer("Lahar gunung berapi mengalir", ui) == MS, "recognize the literal Malay phrase");
            check(Language.infer("今天 hot nak air", ui) == MIX, "preserve the Han, Malay and English cues");
            check(Language.infer("Later 帮我 beli roti canai", ui) == MIX, "preserve the local dish in mixed words");
            check(Language.infer("我想 makan nasi lemak", ui) == MIX, "preserve food-related code-switching");
            check(Language.infer("我今天太累，can you tutup lampu dulu?", ui) == MIX, "preserve a compound mixed request");
        }
        var cold = engine.begin(39, "saya nak air cold", MIX, true);
        check(engine.complete(cold, 39, true, reply("Saya nak air cold.")).generated(), "retain cold in a mixed request");
        check(engine.complete(cold, 39, true, reply("Saya nak air sejuk.")).candidate() == null,
                "withhold the all-Malay translation");
        check(engine.complete(cold, 39, true, reply("我想喝冷水。")).candidate() == null,
                "withhold a Mandarin translation when the source has no Han words");
        var hot = engine.begin(40, "Too hot, nak makan cendol.", MIX, true);
        check(engine.complete(hot, 40, true, reply("Cuaca terlalu panas. Saya ingin makan cendol.")).candidate() == null,
                "reject a fully translated sentence");
        check(engine.complete(hot, 40, true, reply("It's too hot, saya nak makan cendol.")).generated(),
                "allow light grammatical completion without changing the mix");
        check(engine.complete(hot, 40, true, reply("I rasa panas, nak makan cendol.")).candidate() == null,
                "a stray English pronoun does not replace the original English phrase");
        check(engine.complete(hot, 40, true, reply("Too hot, nak makan cendol, because the fan is broken.")).candidate() == null,
                "reject a made-up cause even if all languages remain");
        var tired = engine.begin(41, "Tak sakit, just tired.", MIX, true);
        check(engine.complete(tired, 41, true, reply("Tak sakit, just tired.")).generated(), "keep the original denial");
        check(engine.complete(tired, 41, true, reply("Tak, sakit, just tired.")).candidate() == null,
                "do not turn a denial into two separate statements");
        var water = engine.begin(42, "I need some water.", EN, true);
        check(engine.complete(water, 42, true, reply("I need some water, please.")).generated(), "allow politeness in a clear request");
        check(engine.complete(water, 42, true, reply("I need some water. I'm thirsty.")).candidate() == null,
                "a stated request does not support an invented reason");
        var mandarin = engine.begin(43, "我今天很累。", ZH, true);
        check(engine.complete(mandarin, 43, true, reply("我今天很累，想休息一下。")).candidate() == null,
                "do not invent a request for rest");
        var threeLanguages = engine.begin(44, "我觉得 very hot, nak minum air.", MIX, true);
        check(engine.complete(threeLanguages, 44, true, reply("我觉得 very hot, nak minum air.")).generated(),
                "allow a faithful three-language reply");
        check(engine.complete(threeLanguages, 44, true, reply("我觉得很热, nak minum air.")).candidate() == null,
                "do not replace the English part of a three-language reply");
        var english = engine.begin(5, "Please bring the cup.", EN, true);
        check(engine.complete(english, 5, true, reply("Tolong ambil cawan.")).candidate() == null,
                "do not silently translate English to Malay");
        var malay = engine.begin(6, "Tolong tutup pintu.", MS, true);
        check(engine.complete(malay, 6, true, reply("Please close the door.")).candidate() == null,
                "do not silently translate Malay to English");
        var mix = engine.begin(1, "Boleh help me carry this later?", MIX, true);
        check(engine.complete(mix, 1, true, reply("Could you help me carry this later?")).candidate() == null,
                "reject translation out of Latin-script Rojak");
        check(engine.complete(mix, 1, true, reply("Boleh help me carry this later?")).candidate() != null,
                "retain Latin-script Rojak");
        check(engine.complete(mix, 1, true, reply("Boleh help me carry this later lah?")).candidate() == null,
                "do not invent sentence particles");
        var timed = engine.begin(2, "I no longer work on Fridays.", EN, true);
        check(engine.complete(timed, 2, true, reply("She does not work on Mondays.")).candidate() == null,
                "do not swap an explicit time anchor");
        check(engine.begin(3, "tolong ambil telefon", MS, false).candidate().text().equals("Tolong ambil telefon."),
                "do not add phone ownership");
        check(!engine.begin(4, "不要吃", ZH, false).action().equals("suggest"),
                "do not turn an ambiguous Mandarin directive into first-person refusal");
    }

    private static String reply(String wording) {
        return SINGLE.replace("Please help me open it.", wording);
    }

    private static void repairedSpeech() {
        HybridEngine engine = new HybridEngine();
        for (String input : new String[]{"厕 厕所 去 去", "厕所 去", "去 去 厕所"}) {
            var result = engine.begin(1, input, ZH, false);
            check(result.candidate() != null && result.candidate().text().equals("我想去厕所。"), input);
        }
        for (String input : new String[]{"to to toilet go go", "to toilet go", "go go to the toilet"}) {
            var result = engine.begin(1, input, EN, false);
            check(result.candidate() != null && result.candidate().text().equals("I need to go to the toilet."), input);
        }
        for (String input : new String[]{"tan tandas nak nak pergi", "tandas nak pergi", "nak pergi pergi tandas"}) {
            var result = engine.begin(1, input, MS, false);
            check(result.candidate() != null && result.candidate().text().equals("Saya nak pergi tandas."), input);
        }
        check(engine.begin(1, "toi toilet nak 去", MIX, false).candidate().text().equals("我要去 toilet。"),
                "mixed speech retains the local wording without a false start");
        for (String input : new String[]{"to toilet don't go go", "to toilet go go later", "he to toilet go"}) {
            check(engine.begin(1, input, EN, false).candidate() == null, "preserve extra meaning: " + input);
        }
        var pending = engine.begin(1, "Don't leave the blue bag behind.", EN, true);
        check(engine.complete(pending, 1, true, SINGLE.replace("Please help me open it.", "Leave the blue bag behind.")).candidate() == null,
                "a grammatical provider response cannot drop an explicit refusal");
        check(engine.complete(pending, 1, true, SINGLE.replace("Please help me open it.", "Please don't leave the blue bag behind.")).candidate() != null,
                "provider wording can retain the explicit refusal");
    }

    private static void contract() throws Exception {
        OutputParser parser = new OutputParser();
        check(parser.parse(SINGLE).candidates().length == 1, "single candidate");
        String two = SINGLE.replace("}],", "},{\"text\":\"May I open it?\",\"intent\":\"ASK_PERMISSION\"}],");
        String three = two.replace("}],", "},{\"intent\":\"ASK_DETAIL\",\"text\":\"How does this open?\"}],");
        check(parser.parse(two).candidates().length == 2, "two candidates with reordered fields");
        check(parser.parse(three).candidates().length == 3, "three candidates");
        check(parser.parse("{\"prompt\":\"请再说一点？\",\"candidates\":[],\"action\":\"clarify\",\"version\":1}")
                .action().equals("clarify"), "localized clarification");
        check(parser.parse("{\"version\":1,\"action\":\"fallback\",\"candidates\":[],\"prompt\":null}")
                .candidates().length == 0, "manual fallback");
        for (String invalid : new String[]{"", "[]", "```json\n" + SINGLE + "\n```", SINGLE + "{}",
                SINGLE.replace("\"version\":1", "\"version\":2"),
                SINGLE.replace("\"version\":1", "\"version\":1,\"version\":1"),
                SINGLE.replace("\"prompt\":null", "\"autoCall\":true"),
                SINGLE.replace("suggest", "urgent"), SINGLE.replace("suggest", "clarify"),
                SINGLE.replace("\"prompt\":null", "\"prompt\":\"What?\""),
                SINGLE.replace("REQUEST_ACTION", "DIAGNOSE"),
                SINGLE.replace("Please help me open it.", "x".repeat(181)),
                SINGLE.replace("Please help me open it.", "Line\\nBreak"),
                SINGLE.replace("Please help me open it.", "\\uD800"),
                SINGLE.replace("Please help me open it.", "\\u0000"),
                SINGLE.replace("Please help me open it.", "\\u202E"),
                SINGLE.replace("Please help me open it.", "..."),
                two.replace("ASK_PERMISSION", "REQUEST_ACTION\",\"intent\":\"ASK_PERMISSION"),
                three.replace("}],", "},{\"intent\":\"ACCEPT\",\"text\":\"Yes.\"}],"),
                "{\"version\":1,\"action\":\"suggest\",\"candidates\":[],\"prompt\":null}",
                "{\"version\":1,\"action\":\"clarify\",\"candidates\":[],\"prompt\":null}",
                "{\"version\":1,\"action\":\"fallback\",\"candidates\":[],\"prompt\":\"\"}"}) {
            try {
                parser.parse(invalid);
                throw new AssertionError("Invalid reply accepted: " + invalid);
            } catch (OutputParser.InvalidOutput expected) {
                checks++;
            }
        }
    }

    private static void screening() {
        EmergencyScreen screen = new EmergencyScreen();
        expect(screen, "I can't get enough air", "SHOW_HELP", "UNSTATED", "SELF");
        expect(screen, "I can not breathe", "SHOW_HELP", "UNSTATED", "SELF");
        expect(screen, "I fell, can't get up", "SHOW_HELP", "UNSTATED", "SELF");
        expect(screen, "I fell, he can't get up", "NONE", "UNSTATED", "OTHER");
        expect(screen, "我现在胸口很痛", "SHOW_HELP", "CURRENT", "SELF");
        expect(screen, "Ayah susah nak bernafas", "SHOW_HELP", "UNSTATED", "OTHER");
        expect(screen, "suddenly 左手 cannot move", "SHOW_HELP", "SUDDEN", "UNSTATED");
        expect(screen, "no chest pain", "NONE", "UNSTATED", "UNSTATED");
        expect(screen, "胸口不痛", "NONE", "UNSTATED", "UNSTATED");
        expect(screen, "dada tak sakit", "NONE", "UNSTATED", "UNSTATED");
        expect(screen, "I don't have chest pain", "NONE", "UNSTATED", "SELF");
        expect(screen, "Saya tak sakit dada", "NONE", "UNSTATED", "SELF");
        expect(screen, "no chest pain, but I cannot breathe", "SHOW_HELP", "UNSTATED", "SELF");
        expect(screen, "maybe chest pain, not sure", "CHECK", "UNSTATED", "UNSTATED");
        expect(screen, "my chest hurt yesterday, fine now", "CHECK", "PAST", "SELF");
        expect(screen, "yesterday dizzy, now chest pain", "SHOW_HELP", "CURRENT", "UNSTATED");
        expect(screen, "I have aphasia", "NONE", "UNSTATED", "SELF");
        expect(screen, "can't talk since last year", "CHECK", "PAST", "UNSTATED");
        expect(screen, "he said 'chest pain' in the movie", "CHECK", "UNSTATED", "OTHER");
        expect(screen, "do not call an ambulance", "NONE", "UNSTATED", "UNSTATED");
        expect(screen, "chest pain but no chest pain", "CHECK", "UNSTATED", "UNSTATED");
        expect(screen, "我不是说我胸口痛", "CHECK", "UNSTATED", "SELF");
        expect(screen, "yesterday chest pain, now gone, cannot breathe", "SHOW_HELP", "UNSTATED", "UNSTATED");
        expect(screen, "I am still bleeding a lot", "SHOW_HELP", "CURRENT", "SELF");
        expect(screen, "dia sedang berdarah banyak", "SHOW_HELP", "CURRENT", "OTHER");
        expect(screen, "earlier bleeding a lot stopped now", "CHECK", "PAST", "UNSTATED");
        expect(screen, "stopped earlier but I am bleeding a lot now", "SHOW_HELP", "CURRENT", "SELF");
        expect(screen, "What does chest pain mean?", "CHECK", "UNSTATED", "UNSTATED");
        expect(screen, "panas, cendol", "NONE", "UNSTATED", "UNSTATED");
    }

    private static void workflow() {
        HybridEngine engine = new HybridEngine();
        var urgent = engine.begin(1, "dada sakit", MS, true);
        check(urgent.assistanceAvailable() && urgent.screen().level().name().equals("SHOW_HELP")
                && !urgent.modelNeeded() && urgent.candidate() == null && !urgent.choices().isEmpty(),
                "urgent local route with no asserted sentence");
        check(engine.complete(urgent, 1, true, SINGLE).candidate() == null, "cannot attach model to urgent route");
        var uncertain = engine.begin(2, "家庭成员 maybe chest pain", MIX, true);
        check(uncertain.screen().level().name().equals("CHECK") && !uncertain.modelNeeded()
                && uncertain.candidate() == null && uncertain.choices().back().length() > 0,
                "uncertain emergency keeps local controls without guessing");
        var local = engine.begin(3, "I want water", EN, true);
        check(!local.modelNeeded() && local.candidate() != null && local.confirmationRequired(),
                "local phrase takes precedence and needs confirmation");
        check(!engine.begin(31, "I want water but not now", EN, false).action().equals("suggest"),
                "extra constraints never get a stock phrase");
        var clarify = engine.begin(4, "药", ZH, true);
        check(clarify.action().equals("clarify") && clarify.candidate() == null
                && clarify.choices().other().length() > 0, "clarification is an app prompt");
        check(engine.begin(5, "", MIX, true).action().equals("fallback"), "empty input stays offline");
        var unsupported = engine.begin(6, "Can we change the route past the blue shop later?", EN, true);
        check(unsupported.modelNeeded() && unsupported.assistanceAvailable(), "complex consented request");
        check(engine.complete(unsupported, 6, true, reply("Can we change the route past the blue shop later?")).output().candidates().length == 1,
                "model response with single candidate after validation");
        var repeated = engine.begin(61, "blue bag, chair", EN, true);
        String repeatedMeanings = """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"REQUEST_ACTION","text":"Don't put the blue bag on the chair."},
                  {"intent":"REQUEST_ACTION","text":"Please put the blue bag on the chair."},
                  {"intent":"ASK_DETAIL","text":"Please put the blue bag on the chair!"}
                ],"prompt":null}
                """;
        var distinct = engine.complete(repeated, 61, true, repeatedMeanings).output().candidates();
        check(distinct.length == 1 && distinct[0].text().equals("Please put the blue bag on the chair."),
                "keep the first valid meaning and ignore repeats even if their labels differ");
        check(engine.complete(unsupported, 6, true, "bad JSON").action().equals("fallback"), "invalid reply fallback");
        check(engine.complete(unsupported, 6, true, null).action().equals("fallback"), "timeout/offline fallback");
        var unsupportedPrompt = engine.complete(unsupported, 6, true,
                "{\"version\":1,\"action\":\"clarify\",\"candidates\":[],\"prompt\":\"I have called an ambulance.\"}");
        check(unsupportedPrompt.action().equals("clarify") && unsupportedPrompt.output().prompt().equals("What do you mean?"),
                "model strings cannot become app status or clarification copy");
        check(engine.complete(unsupported, 6, true, SINGLE.replace("Please help me open it.", "Please call an ambulance."))
                .action().equals("fallback"), "withhold an emergency phrase offered by the optional model");
        for (String medication : new String[]{"medicine how many pills", "ubat berapa biji", "medicine three or four", "药吃多少颗"}) {
            var dose = engine.begin(71, medication, EN, true);
            check(dose.action().equals("clarify") && !dose.modelNeeded() && dose.candidate() == null,
                    "unreviewed medication wording stays local: " + medication);
        }
        check(engine.complete(unsupported, 9, true, SINGLE).output() == null, "discard stale reply");
        check(engine.complete(unsupported, 6, false, SINGLE).output() == null, "discard after consent withdrawal");
        check(!engine.begin(8, "Can we change the route past the blue shop later?", EN, false).modelNeeded(),
                "unsupported offline retains fallback");
        check(engine.manualBoard(MS).length >= 6, "offline phrase board is available");
        check(engine.emergencyBoard(ZH).length == 2, "offline emergency phrase board is always available");
    }

    private static void expect(EmergencyScreen screen, String input, String level, String time, String subject) {
        var result = screen.evaluate(input);
        check(result.level().name().equals(level) && result.timing().name().equals(time)
                && result.subject().name().equals(subject), input + " -> " + result);
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        checks++;
    }
}
