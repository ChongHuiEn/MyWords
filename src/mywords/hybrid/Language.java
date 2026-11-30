package mywords.hybrid;

import java.util.regex.Pattern;

public enum Language {
    ZH("zh-MY"), EN("en-MY"), MS("ms-MY"), MIX("my-mix");

    private static final Pattern MALAY = Pattern.compile(
            "\\b(?:saya|aku|awak|kami|anda|nak|mahu|tolong|boleh|tak|tidak|jangan|belum|sudah|dah|"
            + "sekarang|nanti|esok|sekejap|kejap|sakit|penat|letih|lapar|kenyang|tandas|minum|makan|ambil|pergi|buat|kenapa|ubat|"
            + "lepas|pukul|simpan|tutup|buka|barang|tapau|bungkus)\\b");
    private static final Pattern ENGLISH = Pattern.compile(
            "\\b(?:i|i'm|you|me|my|we|he|she|they|please|could|would|will|can't|cannot|don't|"
            + "help|want|need|bring|later|tomorrow|now|fan|light|water|toilet|phone|doctor|nurse|room|meeting)\\b");

    public final String code;
    Language(String code) { this.code = code; }

    public static Language from(String code) {
        for (Language language : values()) {
            if (language.code.equals(code)) return language;
        }
        throw new IllegalArgumentException("Unknown language mode");
    }


    public static Language infer(String input, String interfaceLanguage) {
        boolean han = hasScript(input, Character.UnicodeScript.HAN);
        boolean latin = hasScript(input, Character.UnicodeScript.LATIN);
        if (han) return latin ? MIX : ZH;
        String normalized = Text.normalize(input);
        boolean malay = MALAY.matcher(normalized).find();
        boolean english = ENGLISH.matcher(normalized).find();
        if (malay && english) return MIX;
        if (malay) return MS;
        if (english) return EN;
        return switch (interfaceLanguage) {
            case "zh" -> ZH;
            case "ms" -> MS;
            default -> EN;
        };
    }

    boolean preservesScriptAndMix(String source, String candidate) {
        boolean sourceHan = hasScript(source, Character.UnicodeScript.HAN);
        boolean candidateHan = hasScript(candidate, Character.UnicodeScript.HAN);
        boolean candidateLatin = hasScript(candidate, Character.UnicodeScript.LATIN);
        if (sourceHan != candidateHan || (sourceHan && hasScript(source, Character.UnicodeScript.LATIN) && !candidateLatin)) {
            return false;
        }
        boolean sourceMalay = MALAY.matcher(source).find();
        boolean sourceEnglish = ENGLISH.matcher(source).find();
        boolean candidateMalay = MALAY.matcher(candidate).find();
        boolean candidateEnglish = ENGLISH.matcher(candidate).find();
        return switch (this) {
            case EN -> sourceMalay || !candidateMalay || candidateEnglish;
            case MS -> sourceEnglish || !candidateEnglish || candidateMalay;
            case MIX -> (!sourceMalay || candidateMalay) && (!sourceEnglish || candidateEnglish);
            case ZH -> true;
        };
    }

    private static boolean hasScript(String value, Character.UnicodeScript script) {
        return value.codePoints().anyMatch(ch -> Character.UnicodeScript.of(ch) == script);
    }
}
