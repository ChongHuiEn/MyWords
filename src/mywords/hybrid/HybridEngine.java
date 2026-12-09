package mywords.hybrid;

import java.util.Arrays;
import java.util.function.UnaryOperator;
import mywords.exception.AIServiceException;
import mywords.ai.V1Trace;

public final class HybridEngine {
    public enum Routing { LOCAL_FIRST, MODEL_FIRST, COMMUNICATION }

    @FunctionalInterface
    public interface CandidateVerifier {
        boolean[] verify(OutputParser.Candidate[] eligible) throws AIServiceException;
    }

    public static final int MAX_INPUT = Text.MAX_INPUT;
    public record Choices(String first, String second, String other, String back) {
        public boolean isEmpty() { return first.isEmpty() && second.isEmpty(); }
    }

    public record Turn(long revision, Language language, EmergencyScreen.Result screen, String action,
                       boolean modelNeeded, OutputParser.Output output, Choices choices, String source, boolean generated) {
        private Turn(long revision, Language language, EmergencyScreen.Result screen, String action,
                     boolean modelNeeded, OutputParser.Output output, Choices choices) {
            this(revision, language, screen, action, modelNeeded, output, choices, null, false);
        }

        public OutputParser.Candidate candidate() {
            return output == null || output.candidates().length == 0 ? null : output.candidates()[0];
        }

        public boolean confirmationRequired() { return candidate() != null; }

        public boolean assistanceAvailable() { return true; }
    }

    private static final String[][] GENERAL = {
            {"其他／不确定", "返回", "打开常用短句", "自己输入", "可以选一个短句，或自己输入。"},
            {"Other / Not sure", "Back", "Open common phrases", "Type it myself", "Choose a phrase or type your own."},
            {"Lain-lain / Tak pasti", "Kembali", "Buka frasa biasa", "Taip sendiri", "Pilih frasa atau taip sendiri."},
            {"Other / 不确定", "Back / 返回", "Open 常用短句", "自己 type", "可以选一个 phrase，或自己 type。"}
    };
    private static final String[][] HELP = {
            {"打开紧急帮助", "请身边的人帮忙", "这是现在发生的吗？"},
            {"Open emergency help", "Ask someone nearby for help", "Is this happening now?"},
            {"Buka bantuan kecemasan", "Minta bantuan orang berdekatan", "Adakah ini sedang berlaku?"},
            {"Open 紧急帮助", "请 nearby 的人帮忙", "现在 happening 吗？"}
    };
    private static final String[] GENERIC_CLARIFICATION = {
            "你想表达什么？", "What do you mean?", "Apa maksud anda?", "你想表达什么？"};
    private static final String[][] FOCUS = {
            {"HOW_MANY?", "你需要多少？", "How many do you need?", "Awak nak berapa?", "You nak berapa?", "你要多少？"},
            {"WHICH_ITEM?", "你指的是哪样东西？", "Which item do you mean?", "Barang yang mana?", "Barang yang mana?", "你指的是哪一个 item？"},
            {"WHICH_PERSON?", "你指的是谁？", "Who do you mean?", "Siapa yang awak maksudkan?", "Maksud you siapa?", "你是指哪一个人？"},
            {"WHAT_ACTION?", "你想怎么做？", "What would you like to do?", "Awak nak buat apa?", "You nak buat apa?", "你想怎样做？"},
            {"WHICH_TIME?", "你说的是几时？", "What time or day do you mean?", "Awak maksudkan bila?", "You maksudkan bila?", "你说的是什么 time？"},
            {"WHICH_PLACE?", "你是说哪里？", "Which place do you mean?", "Awak maksudkan tempat mana?", "You maksudkan tempat mana?", "你是说哪个 place？"},
            {"MEDICATION_CHECK?", "要请人帮你核对药物标签或记录吗？", "Would you like someone to help check the medicine label or record?",
                    "Nak minta orang bantu semak label atau rekod ubat?", "Nak someone help check label atau rekod ubat?", "要请人帮你 check 药物 label 或记录吗？"}
    };
    private static final String[] MEDICATION_CLARIFICATION = {
            "你想向医护人员确认用药问题吗？", "Do you want to ask a clinician about your medicine?",
            "Nak tanya petugas kesihatan tentang ubat?", "你想问医护人员 about ubat 吗？"};

    private record Clarification(String aliases, String[] question, String[] first, String[] second) {}

    private static final Clarification[] QUESTIONS = {
            new Clarification("水;water;air;air 水;水 air",
                    new String[]{"你想喝水还是拿水？","Do you want to drink water or get water?","Nak minum atau ambil air?","要喝水，还是要 ambil air？"},
                    new String[]{"喝水","Drink water","Minum air","喝水"},
                    new String[]{"拿水","Get water","Ambil air","Ambil air"}),
            new Clarification("痛;pain;sakit;sakit 痛",
                    new String[]{"哪里痛？","Where does it hurt?","Sakit di mana?","哪里 sakit？"},
                    new String[]{"头","Head","Kepala","头"},
                    new String[]{"肚子","Stomach","Perut","肚子"}),
            new Clarification("药;藥;medicine;ubat;ubat 药",
                    new String[]{"想拿药，还是想问几时吃药？","Do you want your medicine, or to ask when to take it?",
                            "Nak ambil ubat atau tanya bila nak makan?","要拿 ubat，还是问几点要吃？"},
                    new String[]{"拿药","Get medicine","Ambil ubat","拿 ubat"},
                    new String[]{"问时间","Ask when to take it","Tanya waktu","问 timing"}),
            new Clarification("妈妈;媽媽;mum;mom;mak;mak 妈妈",
                    new String[]{"想联系妈妈，还是找妈妈？","Do you want to contact your mum or find her?",
                            "Nak hubungi mak atau cari mak?","Nak call 妈妈，还是找妈妈？"},
                    new String[]{"联系妈妈","Contact Mum","Hubungi mak","Call 妈妈"},
                    new String[]{"找妈妈","Find Mum","Cari mak","找妈妈"}),
            new Clarification("要水不要水;want water no water;nak air tak nak air;nak air 不要水",
                    new String[]{"你现在想要水吗？","Do you want water now?","Nak air sekarang?","现在 nak air 吗？"},
                    new String[]{"要水","Want water","Nak air","Nak air"},
                    new String[]{"不要水","Don't want water","Tak nak air","Tak nak 水"})
    };

    private static final EmergencyScreen.Result NO_SCREEN = new EmergencyScreen.Result(EmergencyScreen.Level.NONE,
            EmergencyScreen.Timing.UNSTATED, EmergencyScreen.Subject.UNSTATED, "", "");
    private final EmergencyScreen screen = new EmergencyScreen();
    private final OutputParser parser = new OutputParser();
    private final PhraseLibrary library = new PhraseLibrary();

    private final Routing routing;

    public HybridEngine() {
        this(Routing.LOCAL_FIRST);
    }

    public HybridEngine(Routing routing) {
        this.routing = routing;
    }

    /** Snapshot to display immediately. An approved caller may dispatch a model only after rendering it. */
    public Turn begin(long revision, String input, Language language, boolean consent) {
        EmergencyScreen.Result finding = routing == Routing.COMMUNICATION ? NO_SCREEN : screen.evaluate(input);
        int mode = language.ordinal();
        String[] copy = GENERAL[mode];
        if (finding.level() != EmergencyScreen.Level.NONE) {
            String[] help = HELP[language == Language.MIX && !Text.hasHan(input) ? Language.MS.ordinal() : mode];
            boolean needsCheck = finding.level() == EmergencyScreen.Level.CHECK;
            var localPrompt = new OutputParser.Output("clarify", new OutputParser.Candidate[0], help[2]);
            return new Turn(revision, language, finding, needsCheck ? "check" : "urgent", false,
                    needsCheck ? localPrompt : null, new Choices(help[0], help[1], copy[0], copy[1]));
        }
        if (input == null || input.isBlank() || input.length() > Text.MAX_INPUT) {
            return fallback(revision, language, finding);
        }
        String normalized = Text.normalize(input);
        if (filler(normalized)) return fallback(revision, language, finding);
        if (routing == Routing.COMMUNICATION && Text.directHelp(normalized)) {
            var original = new OutputParser.Candidate("REQUEST_ACTION", input.strip());
            return new Turn(revision, language, finding, "suggest", false,
                    new OutputParser.Output("suggest", new OutputParser.Candidate[]{original}, null), manual(language));
        }
        boolean medication = mentionsMedication(normalized);
        String interruptedFocus = medication ? null : Text.interruptedFocus(input);
        if (interruptedFocus != null) {
            return clarify(revision, language, finding, clarificationQuestion(language, input, interruptedFocus),
                    copy[2], copy[3]);
        }
        if (consent && routing == Routing.MODEL_FIRST && medication && doseQuestion(normalized)) {
            return medicationQuestion(revision, language, finding, true);
        }
        if (consent && routing == Routing.MODEL_FIRST) return pending(revision, language, finding, input);
        var candidate = library.match(input, language);
        if (candidate == null) {
            String repaired = Text.repairFragments(input, language);
            if (!repaired.equals(normalized) && Text.hasNegation(repaired) == Text.hasNegation(normalized)) {
                candidate = library.match(repaired, language);
            }
        }
        if (candidate != null && (language != Language.MIX
                || !normalized.matches("[^\\p{IsHan}]+")
                || Text.normalize(candidate.text()).matches("[^\\p{IsHan}]+"))) {
            return new Turn(revision, language, finding, "suggest", false,
                    new OutputParser.Output("suggest", new OutputParser.Candidate[]{candidate}, null), manual(language));
        }

        for (Clarification item : QUESTIONS) {
            for (String alias : item.aliases().split(";")) {
                if (alias.equals(normalized)) {
                    return clarify(revision, language, finding, item.question()[mode], item.first()[mode], item.second()[mode]);
                }
            }
        }
        if (medication && (!consent || doseQuestion(normalized))) {
            return medicationQuestion(revision, language, finding, doseQuestion(normalized));
        }
        return consent ? pending(revision, language, finding, input) : fallback(revision, language, finding);
    }

    private Turn pending(long revision, Language language, EmergencyScreen.Result finding, String input) {
        return new Turn(revision, language, finding, "pending", true, null, manual(language), input, false);
    }

    private Turn medicationQuestion(long revision, Language language, EmergencyScreen.Result finding, boolean dose) {
        int mode = language.ordinal();
        String[] prompts = {"你想向医护人员确认用量吗？", "Do you want to ask a clinician to confirm the dose?",
                "Nak semak sukatan dengan petugas kesihatan?", "你想问医护人员 confirm dose 吗？"};
        String[] ask = {"确认用量", "Ask about the dose", "Tanya sukatan", "问 dose"};
        String[] edit = {"修改输入", "Edit what I typed", "Ubah input", "Edit 输入"};
        return clarify(revision, language, finding, dose ? prompts[mode] : MEDICATION_CLARIFICATION[mode],
                dose ? ask[mode] : GENERAL[mode][2], edit[mode]);
    }

    /** Display a provider reply only for the current, still-consented request. */
    public Turn complete(Turn pending, long currentRevision, boolean consentNow, String candidateJson) {
        return complete(pending, currentRevision, consentNow, candidateJson, UnaryOperator.identity());
    }

    /** Apply verified spelling repairs to both sides of the wording comparison. */
    public Turn complete(Turn pending, long currentRevision, boolean consentNow, String candidateJson,
                         UnaryOperator<String> verifiedSpelling) {
        return complete(pending, currentRevision, consentNow, candidateJson, verifiedSpelling, null);
    }

    /** Verify deterministic survivors before deduplication and ranking. Null slots preserve their original IDs. */
    public Turn complete(Turn pending, long currentRevision, boolean consentNow, String candidateJson,
                         UnaryOperator<String> verifiedSpelling, CandidateVerifier verifier) {
        if (!pending.modelNeeded()) return pending;
        if (pending.revision() != currentRevision || !consentNow) {
            return new Turn(pending.revision(), pending.language(), pending.screen(), "discard", false,
                    null, pending.choices());
        }
        try {
            boolean communication = routing == Routing.COMMUNICATION;
            OutputParser.Output output = parser.parse(candidateJson, communication && verifier != null);
            V1Trace.record("generation-action", output.action());
            if (output.action().equals("fallback")) {
                return offlineAlternative(pending);
            }
            if (output.action().equals("clarify")) {
                Choices choices = pending.choices();
                return clarify(pending.revision(), pending.language(), pending.screen(),
                        clarificationQuestion(pending.language(), pending.source(), output.prompt()), choices.first(), choices.second());
            }
            var candidates = output.candidates();
            var eligible = new OutputParser.Candidate[candidates.length];
            int eligibleCount = 0;
            String sourceText = verifiedSpelling.apply(pending.source());
            String source = Text.normalize(sourceText);
            String active = Text.activeWording(pending.source());
            boolean sourceMedication = mentionsMedication(source);
            boolean grounded = pending.language() == Language.MIX
                    || (pending.language() == Language.infer(source, "") && Text.statesOwnMessage(source));
            boolean roleBatch = candidates[0].kind() == OutputParser.Kind.DIRECT;
            if (roleBatch && !IntentExpansion.allows(sourceText)) {
                V1Trace.record("intent-expansion", "source requires conservative handling");
                return offlineAlternative(pending);
            }
            boolean sensitiveSource = communication && (Text.sensitiveWording(source)
                    || screen.evaluate(sourceText).level() != EmergencyScreen.Level.NONE);
            for (int position = 0; position < candidates.length; position++) {
                OutputParser.Candidate candidate = candidates[position];
                String candidateText = verifiedSpelling.apply(candidate.text());
                if (!candidateText.equals(candidate.text())) {
                    V1Trace.record("vocabulary-candidate-" + (position + 1), candidateText);
                }
                String wording = Text.normalize(candidateText);
                boolean medication = sourceMedication || mentionsMedication(wording);
                boolean screenedCandidate = screen.evaluate(candidateText).level() != EmergencyScreen.Level.NONE;
                // In V1 the cue check protects wording only. It does not select a route or show advice.
                boolean protectedWording = communication && (sensitiveSource
                        || screenedCandidate || Text.sensitiveWording(wording));
                boolean faithful;
                if (roleBatch) {
                    faithful = !protectedWording && IntentExpansion.allows(candidateText)
                            && (position == 0 ? Text.preservesDirectActor(source, wording)
                            && Language.keepsLocalFoodNames(source, wording)
                            && Text.preservesQuestion(sourceText, candidateText, source)
                            : IntentExpansion.optionalRequest(eligible[0].text(), candidateText)
                            && (pending.language() != Language.MIX || Text.retainsLatinWords(source, wording)));
                } else {
                    faithful = protectedWording
                            ? Text.preservesSensitiveWording(sourceText, candidateText, source, wording)
                            : !grounded || Text.preservesWording(sourceText, candidateText, source, wording);
                }
                if ((!communication && screenedCandidate)
                        || (medication && !candidateText.equals(pending.source().strip()))
                        || Text.hasNegation(wording) != Text.hasNegation(source)
                        || !Text.preservesAnchors(source, active, wording)
                        || !Text.preservesTimingClause(pending.source(), candidateText)
                        || !Text.preservesExplicitActor(source, wording)
                        || !pending.language().preservesScriptAndMix(source, wording)
                        || !faithful) {
                    V1Trace.record("deterministic-candidate-" + (position + 1), "rejected");
                    if (roleBatch && position == 0) return offlineAlternative(pending);
                    continue;
                }
                V1Trace.record("deterministic-candidate-" + (position + 1), "eligible");
                eligible[position] = new OutputParser.Candidate(candidate.intent(), candidateText, candidate.kind());
                eligibleCount++;
            }
            if (eligibleCount == 0) return offlineAlternative(pending);
            boolean[] verified = null;
            if (verifier != null) {
                verified = verifier.verify(eligible.clone());
                if (verified == null || verified.length != eligible.length) {
                    V1Trace.record("semantic-verification", "unavailable or invalid");
                    return offlineAlternative(pending);
                }
                for (int position = 0; position < eligible.length; position++) {
                    if (eligible[position] != null) {
                        V1Trace.record("semantic-candidate-" + (position + 1), verified[position] ? "keep" : "reject");
                    }
                }
                if (roleBatch && !verified[0]) return offlineAlternative(pending);
            }

            var approved = new OutputParser.Candidate[eligible.length];
            int count = 0;
            candidateLoop:
            for (int position = 0; position < eligible.length; position++) {
                OutputParser.Candidate candidate = eligible[position];
                if (candidate == null || (verified != null && !verified[position])) continue;
                String wording = rankingWording(candidate, roleBatch ? eligible[0].text() : "");
                for (int i = 0; i < count; i++) {
                    if ((!roleBatch && candidate.intent().equals(approved[i].intent()))
                            || wording.equals(rankingWording(approved[i], roleBatch ? eligible[0].text() : ""))) {
                        V1Trace.record("ranking-candidate-" + (position + 1), "duplicate");
                        continue candidateLoop;
                    }
                }
                approved[count++] = candidate;
                if (grounded && !roleBatch) break;
            }
            if (count == 0) return offlineAlternative(pending);
            var validated = new OutputParser.Output("suggest", Arrays.copyOf(approved, count), null);
            return new Turn(pending.revision(), pending.language(), pending.screen(), "suggest",
                    false, validated, pending.choices(), null, true);
        } catch (OutputParser.InvalidOutput | AIServiceException e) {
            V1Trace.record(e instanceof OutputParser.InvalidOutput ? "generation-output" : "semantic-verification",
                    "unavailable or invalid");
            return offlineAlternative(pending);
        }
    }

    private static String rankingWording(OutputParser.Candidate candidate, String direct) {
        String text = candidate.text();
        return Text.normalize(candidate.kind() == OutputParser.Kind.EXPANSION
                ? IntentExpansion.requestClause(direct, text) : text);
    }

    private Turn offlineAlternative(Turn pending) {
        return begin(pending.revision(), pending.source(), pending.language(), false);
    }

    private String clarificationQuestion(Language language, String source, String code) {
        int mode = language.ordinal();
        for (String[] row : FOCUS) {
            if (row[0].equals(code) && (!"MEDICATION_CHECK?".equals(code)
                    || mentionsMedication(Text.normalize(source)))) {
                int copy = mode == Language.MIX.ordinal() && Text.hasHan(source) ? 5 : mode + 1;
                return row[copy];
            }
        }
        return language == Language.MIX && !Text.hasHan(source)
                ? "You nak cakap apa?" : GENERIC_CLARIFICATION[mode];
    }

    /** Direct replies to a reviewed either-or question. Navigation labels stay out of this list. */
    public String[] answerChoices(Turn turn) {
        if ("clarify".equals(turn.action())) {
            int mode = turn.language().ordinal();
            for (Clarification question : QUESTIONS) {
                if (question.question()[mode].equals(turn.output().prompt())
                        && question.first()[mode].equals(turn.choices().first())
                        && question.second()[mode].equals(turn.choices().second())) {
                    return new String[]{turn.choices().first(), turn.choices().second()};
                }
            }
        }
        return new String[0];
    }

    public String[] manualBoard(Language language) {
        return library.board(language);
    }

    public String[] emergencyBoard(Language language) {
        return switch (language) {
            case ZH -> new String[]{"我现在需要帮忙。", "请帮我叫救护车。"};
            case EN -> new String[]{"I need help now.", "Please call an ambulance for me."};
            case MS -> new String[]{"Saya perlukan bantuan sekarang.", "Tolong panggil ambulans untuk saya."};
            case MIX -> new String[]{"我现在 need help。", "帮我 call ambulance。"};
        };
    }

    private Turn clarify(long revision, Language language, EmergencyScreen.Result finding,
                         String prompt, String first, String second) {
        String[] copy = GENERAL[language.ordinal()];
        return new Turn(revision, language, finding, "clarify", false,
                new OutputParser.Output("clarify", new OutputParser.Candidate[0], prompt),
                new Choices(first, second, copy[0], copy[1]));
    }

    private Turn fallback(long revision, Language language, EmergencyScreen.Result finding) {
        String[] copy = GENERAL[language.ordinal()];
        return new Turn(revision, language, finding, "fallback", false,
                new OutputParser.Output("fallback", new OutputParser.Candidate[0], copy[4]), manual(language));
    }

    private Choices manual(Language language) {
        String[] copy = GENERAL[language.ordinal()];
        return new Choices(copy[2], copy[3], copy[0], copy[1]);
    }

    private boolean filler(String input) {
        return input.isEmpty() || input.matches("(?:[ ]*(?:um|uh|erm|eh|hmm|aa|that|itu|lah|嗯|啊|那个|那個))+");
    }

    private boolean doseQuestion(String input) {
        return input.matches(".*(?:份量|用量|几[粒颗片]|幾[粒顆片]|多少|\\bhow (?:many|much)\\b|"
                + "\\bberapa (?:biji|titis)\\b|\\b(?:dosage|dose|sukatan)\\b).*")
                || input.matches(".*(?:还是|還是|\\bor\\b|\\batau\\b).*")
                && input.matches(".*(?:粒|片|剂|劑|\\b(?:one|two|three|four|five|half|satu|dua|tiga|empat|lima|separuh)\\b|[0-9]).*");
    }

    static boolean mentionsMedication(String input) {
        return input.matches(".*(?:[药藥]|\\b(?:ubat|medicine|medication|meds|pills?|tablets?|capsules?|dosage|doses?|prescription)\\b).*");
    }
}
