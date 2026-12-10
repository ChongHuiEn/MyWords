package mywords.web;

import java.util.Arrays;
import java.util.Locale;
import mywords.model.Codes;
import mywords.model.Suggestion;

/** Java owns matching, choices and translations for the connected V17 GUI. */
final class V17Phrases {
    private static final String[][] PRESETS = {
        {"I'm thirsty.", "I need to go to the toilet.", "I'm in pain. Please help me.", "I'm tired. I want to rest.", "Thank you.", "Boboi is my youngest son.", "I want some kopi O, less sugar.", "Please speak slowly. I understand you.", "I want some kopi O, less sugar.", "My left leg hurts more today."},
        {"Saya dahaga.", "Saya perlu ke tandas.", "Saya sakit. Tolong saya.", "Saya penat. Saya nak rehat.", "Terima kasih.", "Boboi ialah anak bongsu saya.", "Saya nak kopi O, kurang manis.", "Tolong cakap perlahan. Saya faham.", "Saya nak kopi O, kurang manis.", "Kaki kiri saya lebih sakit hari ini."},
        {"我口渴。", "我要去厕所。", "我很痛，请帮我。", "我累了，想休息。", "谢谢你。", "Boboi 是我最小的儿子。", "我要一杯咖啡乌，少糖。", "请说慢一点，我听得懂。", "我要一杯咖啡乌，少糖。", "我的左脚今天比较痛。"}
    };
    private static final String[][] SHORTCUTS = {
        {"water", "toilet", "pain", "home", "doctor", "tired"},
        {"air", "tandas", "sakit", "rumah", "doktor", "penat"},
        {"水", "厕所", "痛", "回家", "医生", "累"}
    };
    private static final int COMMON_COUNT = 8;
    private static final String[] STOP = {"the", "and", "for", "you", "want", "need", "please",
            "saya", "nak", "mau", "我", "要"};

    private V17Phrases() {}

    static String[] shortcuts(String locale) {
        return SHORTCUTS[localeIndex(locale)].clone();
    }

    private static int localeIndex(String locale) {
        return switch (locale) { case "ms" -> 1; case "zh" -> 2; default -> 0; };
    }

    static String translation(String text, String locale) {
        for (String[] phrases : PRESETS) {
            for (int i = 0; i < phrases.length; i++) {
                if (phrases[i].equals(text)) return PRESETS[localeIndex(locale)][i];
            }
        }
        return "";
    }

    record Fallback(Suggestion[] choices, boolean common) {}

    static Fallback fallback(String request, String keywords, String locale, String[] saved,
                             String[] manual, V17Turn review) {
        String[] presets = PRESETS[localeIndex(locale)];
        String[] candidates = new String[saved.length + manual.length + presets.length];
        int[] scores = new int[candidates.length];
        int savedEnd = append(candidates, 0, saved);
        int count = append(candidates, savedEnd, manual);
        count = append(candidates, count, presets);

        String[] tokens = keywords.toLowerCase(Locale.ROOT).split("[\\s,.!?，。]+");
        for (int i = 0; i < count; i++) {
            scores[i] = review.dismissed(candidates[i]) ? 0 : score(candidates[i], tokens);
        }
        Suggestion[] choices = new Suggestion[3];
        int size = 0;
        while (size < choices.length) {
            int best = -1;
            for (int i = 0; i < count; i++) {
                if (scores[i] > 0 && (best < 0 || scores[i] > scores[best])) best = i;
            }
            if (best < 0) break;
            choices[size++] = candidate(request, best, candidates[best], best < savedEnd);
            scores[best] = 0;
        }
        if (size > 0) return new Fallback(Arrays.copyOf(choices, size), false);

        count = append(candidates, savedEnd, Arrays.copyOf(presets, COMMON_COUNT));
        for (int i = 0; i < count && size < choices.length; i++) {
            if (!review.dismissed(candidates[i])) choices[size++] = candidate(request, i, candidates[i], i < savedEnd);
        }
        return new Fallback(Arrays.copyOf(choices, size), size > 0);
    }

    private static int append(String[] out, int count, String[] values) {
        for (String value : values) {
            boolean found = false;
            for (int i = 0; i < count; i++) if (out[i].equals(value)) { found = true; break; }
            if (!found) out[count++] = value;
        }
        return count;
    }

    private static int score(String phrase, String[] tokens) {
        String lower = phrase.toLowerCase(Locale.ROOT);
        String[] words = lower.split("[^\\p{L}\\p{N}]+");
        int score = 0;
        for (String token : tokens) {
            boolean han = token.codePoints().anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN);
            if (!han && token.length() <= 2 || stop(token)) continue;
            if (han && lower.contains(token)) score++;
            else if (!han) {
                for (String word : words) {
                    if (word.equals(token) || token.length() >= 4 && word.startsWith(token)) {
                        score++;
                        break;
                    }
                }
            }
        }
        return score;
    }

    private static boolean stop(String token) {
        for (String word : STOP) if (word.equals(token)) return true;
        return false;
    }

    private static Suggestion candidate(String request, int index, String text, boolean saved) {
        return new Suggestion(request + "-ready-" + index, request, text, saved ? Codes.SOURCE_SAVED : Codes.SOURCE_LOCAL);
    }
}
