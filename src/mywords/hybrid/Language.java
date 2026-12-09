package mywords.hybrid;

import java.util.regex.Pattern;

public enum Language {
    ZH("zh-MY"), EN("en-MY"), MS("ms-MY"), MIX("my-mix");

    private static final Pattern MALAY = Pattern.compile(
            "\\b(?:saya|aku|awak|kami|anda|nak|mahu|tolong|boleh|tak|tidak|jangan|belum|sudah|dah|"
            + "sekarang|nanti|esok|sekejap|kejap|jap|sakit|penat|letih|panas|kepala|susah|kacau|lapar|kenyang|lapan|gunung berapi|tandas|"
            + "minum|makan|ambil|pergi|buat|kenapa|ubat|lepas|pukul|simpan|tutup|buka|barang|bungkus|"
            // Everyday words used by the offline phrasebook (Dec 2026), so a one-word input is read as Malay.
            + "sejuk|balik|rumah|mandi|tidur|ngantuk|mengantuk|takut|doktor|panggil|duduk|rehat)\\b");
    private static final Pattern ENGLISH = Pattern.compile(
            "\\b(?:i|i'm|im|you|me|my|we|he|she|they|please|can|could|would|will|can't|cannot|don't|"
            + "help|want|need|bring|wait|open|close|check|read|hot|cold|tired|thirsty|hungry|no|chest|pain|breathe|"
            + "later|tomorrow|now|fan|light|water|toilet|phone|doctor|nurse|room|meeting)\\b");
    // Reviewed single-language tags are cues only when they are the whole fragment.
    private static final Pattern STANDALONE_MALAY = Pattern.compile("nasi|bubur|kopi|teh|terima kasih|maaf");
    private static final Pattern STANDALONE_ENGLISH = Pattern.compile("rice|porridge|coffee|tea|thanks|sorry");
    // Local food names can be borrowed into English without changing the language of the sentence.
    private static final Pattern LOCAL_MALAY = Pattern.compile(
            "\\b(?:roti(?: canai| planta| telur)?|kuih|nasi lemak|nasi kerabu|teh tarik|kopi o|murtabak|cendol)\\b");
    private static final Pattern SCRIPT_BOUNDARY = Pattern.compile("(?<=\\p{IsHan})(?=[a-z])|(?<=[a-z])(?=\\p{IsHan})");

    public final String code;
    Language(String code) { this.code = code; }

    public static Language from(String code) {
        for (Language language : values()) {
            if (language.code.equals(code)) return language;
        }
        throw new IllegalArgumentException("Unknown language mode");
    }


    public static Language infer(String input, String interfaceLanguage) {
        Language detected = detect(input);
        if (detected != null) return detected;
        // A language-neutral fragment can use the interface language for its local prompts.
        return switch (interfaceLanguage) {
            case "zh" -> ZH;
            case "ms" -> MS;
            default -> EN;
        };
    }

    private static Language detect(String input) {
        boolean han = hasScript(input, Character.UnicodeScript.HAN);
        boolean latin = hasScript(input, Character.UnicodeScript.LATIN);
        if (han) return latin ? MIX : ZH;
        String normalized = Text.normalize(input);
        boolean malay = MALAY.matcher(normalized).find();
        boolean english = ENGLISH.matcher(normalized).find();
        if (malay && english) return MIX;
        if (malay || STANDALONE_MALAY.matcher(normalized).matches()) return MS;
        if (english || STANDALONE_ENGLISH.matcher(normalized).matches()) return EN;
        if (LOCAL_MALAY.matcher(normalized).matches()) return MS;
        return null;
    }

    public static boolean preservesPersonalizedLanguage(String input, String phrase) {
        Language current = detect(input);
        return current == null || current.preservesScriptAndMix(Text.normalize(input), Text.normalize(phrase));
    }

    static boolean keepsLocalFoodNames(String source, String candidate) {
        var sourceNames = LOCAL_MALAY.matcher(SCRIPT_BOUNDARY.matcher(source).replaceAll(" "));
        String candidateWords = SCRIPT_BOUNDARY.matcher(candidate).replaceAll(" ");
        while (sourceNames.find()) {
            if (!Pattern.compile("\\b" + Pattern.quote(sourceNames.group()) + "\\b")
                    .matcher(candidateWords).find()) return false;
        }
        return true;
    }

    boolean preservesScriptAndMix(String source, String candidate) {
        boolean sourceHan = hasScript(source, Character.UnicodeScript.HAN);
        boolean candidateHan = hasScript(candidate, Character.UnicodeScript.HAN);
        boolean candidateLatin = hasScript(candidate, Character.UnicodeScript.LATIN);
        if (sourceHan != candidateHan || (sourceHan && hasScript(source, Character.UnicodeScript.LATIN) && !candidateLatin)) {
            return false;
        }
        String sourceWords = SCRIPT_BOUNDARY.matcher(source).replaceAll(" ");
        String candidateWords = SCRIPT_BOUNDARY.matcher(candidate).replaceAll(" ");
        boolean sourceMalay = MALAY.matcher(sourceWords).find();
        boolean sourceEnglish = ENGLISH.matcher(sourceWords).find();
        boolean candidateMalay = MALAY.matcher(candidateWords).find();
        boolean candidateEnglish = ENGLISH.matcher(candidateWords).find();
        if (this == MIX && sourceHan && !sourceEnglish && LOCAL_MALAY.matcher(sourceWords).find()) {
            sourceMalay = true;
            candidateMalay |= LOCAL_MALAY.matcher(candidateWords).find();
        }
        return switch (this) {
            case EN -> sourceMalay || !candidateMalay;
            case MS -> sourceEnglish || !candidateEnglish;
            case MIX -> sourceMalay == candidateMalay && sourceEnglish == candidateEnglish;
            case ZH -> !candidateLatin || hasScript(source, Character.UnicodeScript.LATIN);
        };
    }

    private static boolean hasScript(String value, Character.UnicodeScript script) {
        return value.codePoints().anyMatch(ch -> Character.UnicodeScript.of(ch) == script);
    }
}
