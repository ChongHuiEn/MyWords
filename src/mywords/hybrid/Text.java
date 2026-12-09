package mywords.hybrid;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

final class Text {
    public static final int MAX_INPUT = 300;
    private static final Pattern NEGATION = Pattern.compile(
            "\\b(?:no|not|never|without|cannot|[a-z]+n't|tak|tidak|bukan|jangan|belum|tiada|tanpa)\\b|[不没沒别別勿]");

    private static final String TOMORROW_MORNING = "明早";
    private static final String EXPANDED_TOMORROW_MORNING = "明天早上";
    private static final Pattern TIME = Pattern.compile(
            "\\b(?:now|today|tomorrow|yesterday|later|tonight|earlier|already|"
            + "this morning|this afternoon|this evening|monday|tuesday|wednesday|thursday|friday|saturday|sunday)s?\\b|"
            + "\\b(?:sekarang|hari ini|esok|semalam|nanti|malam ini|tadi|dah|sudah|isnin|selasa|"
            + "pagi ini|petang ini|rabu|khamis|jumaat|sabtu|ahad)\\b|"
            + EXPANDED_TOMORROW_MORNING + "|" + TOMORROW_MORNING + "|"
            + "上午|下午|早上|晚上|现在|現在|今天|明天|昨天|等一下|待会|待會|今晚|刚才|剛才|已经|已經|(?:星期|礼拜|禮拜)[一二三四五六日天]");
    private static final Pattern LATIN_WORD = Pattern.compile("\\p{IsLatin}+(?:'\\p{IsLatin}+)?");
    private static final Pattern PARTICLE = Pattern.compile("\\b(?:lah|lor|leh|mah|meh|hor)\\b");

    private static final Pattern CORRECTION = Pattern.compile(
            "(?iu)(?:[,，…;；]\\s*(?:sorry|i mean|no wait|silap|maksud saya)\\s*[,，]?\\s*"
            + "|(?:啊|唉)?(?:讲错|講錯|说错|說錯)了?\\s*[,，]\\s*)");
    private static final Pattern EXCLUSION = Pattern.compile(
            "\\b(?:without|tanpa) (?:any |the |a |an )?([\\p{L}]+)\\b");

    private static final Pattern FIRST_PERSON = Pattern.compile("^(?:i|i'm|im|i'll|i've|i'd|saya|aku)\\b|^我(?!们|們)");
    private static final Pattern SECOND_PERSON = Pattern.compile("^(?:you|awak|kamu|anda)\\b|^[你您]");
    private static final Pattern THIRD_PERSON = Pattern.compile("^(?:he|she|dia|beliau|they|mereka)\\b|^[他她](?!们|們)");
    private static final Pattern DIRECT_REQUEST = Pattern.compile("^(?:can|could|would|will) you\\b|^boleh (?:awak|kamu|you)\\b");

    private static final Pattern SPEAKER_OFFER = Pattern.compile(
            "^(?:i (?:can|could|will|would|am going to)|i'll|(?:saya|aku) (?:boleh|akan))\\b");

    private static final Pattern STATED_MESSAGE = Pattern.compile(
            "^(?:i (?:want|need|would like|feel|am)|i'm|no|(?:too|very) hot|(?:just )?tired|(?:tak|tidak) sakit|"
            + "(?:can|could|would) (?:you )?help me|(?:saya|aku) (?:nak|mahu|ingin|perlu|rasa|tak|tidak))\\b"
            + "|^我(?:要|想|不|很|今天|觉得|覺得)");
    private static final Pattern NEGATION_BREAK = Pattern.compile(
            "(?iu)(?:\\b(?:no|not|never|without|cannot|[a-z]+n['’]t|tak|tidak|bukan|jangan|belum|tiada|tanpa)\\b"
            + "|[不没沒别別勿])\\s*[,.;:!?…，。；：！？]");

    private static final Pattern DIRECT_HELP = Pattern.compile(
            "help now|i need help now|please help me now|help me now|tolong sekarang|"
            + "tolong saya sekarang|tolong bantu saya sekarang|saya perlukan bantuan sekarang|"
            + "马上帮我|馬上幫我|請馬上幫我|请马上帮我|快来帮我|请现在帮帮我");
    private static final Pattern SENSITIVE_WORDING = Pattern.compile(
            "\\b(?:pain|aches?|headache|hurts?|dizz\\w*|symptoms?|sick|breath\\w*|bleed\\w*|faint\\w*|"
            + "emergenc\\w*|urgen\\w*|immediate\\w*|ambulance|stroke|heart attack|diagnos\\w*|hospital|"
            + "sakit|pening|sesak|nafas|bernafas|kecemasan|segera|ambulans|strok|pengsan)\\b"
            + "|[痛晕暈昏]|呼吸|頭疼|头疼|緊急|紧急|急救|救護車|救护车|中風|中风|危險|危险");

    static boolean directHelp(String normalized) {
        return DIRECT_HELP.matcher(normalized).matches();
    }

    static boolean sensitiveWording(String normalized) {
        return SENSITIVE_WORDING.matcher(normalized).find();
    }

    static boolean preservesSensitiveWording(String source, String candidate, String normalizedSource,
                                              String normalizedCandidate) {
        if (preservesWording(source, candidate, normalizedSource, normalizedCandidate)) return true;
        // These helpers add a speaker's possessive or feeling without changing the reported symptom.
        String wording = normalizedCandidate.replaceFirst(
                "^(kepala|dada|perut|tekak|belakang|kaki|tangan) saya (?=sakit\\b)", "$1 ")
                .replaceFirst("^我(?:觉得|覺得)(?=有)", "我");
        return !wording.equals(normalizedCandidate) && preservesWording(source, candidate, normalizedSource, wording);
    }

    static boolean statesOwnMessage(String normalized) {
        return STATED_MESSAGE.matcher(normalized).find();
    }

    static boolean preservesWording(String source, String candidate, String normalizedSource, String normalizedCandidate) {
        if (!NEGATION_BREAK.matcher(source).find() && NEGATION_BREAK.matcher(candidate).find()) return false;
        if (!preservesQuestion(source, candidate, normalizedSource)) return false;

        String[] original = wordingTokens(normalizedSource);
        String[] proposed = wordingTokens(normalizedCandidate);
        int matched = 0;
        int additions = 0;
        for (int i = 0; i < proposed.length; i++) {
            String word = proposed[i];
            String next = matched < original.length ? original[matched] : "";
            if (word.equals(next)) {
                matched++;
                continue;
            }
            if (++additions > 3) return false;
            boolean hot = (next.equals("too") || next.equals("very")) && matched + 1 < original.length
                    && original[matched + 1].equals("hot");
            if (hot && (word.equals("it's") || word.equals("it") && i + 1 < proposed.length
                    && proposed[i + 1].equals("is"))) {
                if (word.equals("it")) i++;
                continue;
            }
            boolean polite = word.equals("please") && (matched == 0 || matched == original.length);
            boolean speaker = (word.equals("i") || word.equals("saya")) && (next.equals("nak") || next.equals("mahu"))
                    && (matched == 0 || original[matched - 1].equals("hot"));
            boolean addressee = word.equals("you") && matched == 1 && original[0].matches("can|could|would");
            if (!(polite || speaker || addressee)) {
                return false;
            }
        }
        return matched == original.length;
    }

    static boolean preservesQuestion(String source, String candidate, String normalizedSource) {
        return hasQuestion(source) == hasQuestion(candidate)
                || normalizedSource.matches("^(?:can|could|would|boleh)\\b.*|.*[吗嗎]$");
    }

    private static boolean hasQuestion(String wording) {
        return wording.indexOf('?') >= 0 || wording.indexOf('？') >= 0;
    }

    private static String[] wordingTokens(String normalized) {
        return normalized.replaceAll("(?<=\\p{IsHan})|(?=\\p{IsHan})", " ").strip().split("\\s+");
    }

    static boolean preservesExplicitActor(String input, String output) {
        boolean sourceFirst = FIRST_PERSON.matcher(input).find();
        boolean sourceThird = THIRD_PERSON.matcher(input).find();
        boolean outputFirst = FIRST_PERSON.matcher(output).find();
        boolean outputThird = THIRD_PERSON.matcher(output).find();
        return !(sourceFirst && outputThird || sourceThird && outputFirst
                || (DIRECT_REQUEST.matcher(input).find() && SPEAKER_OFFER.matcher(output).find()));
    }

    static boolean preservesDirectActor(String input, String output) {
        var source = THIRD_PERSON.matcher(input);
        if (source.find()) {
            var candidate = THIRD_PERSON.matcher(output);
            return candidate.find() && source.group().equals(candidate.group());
        }
        return !(FIRST_PERSON.matcher(input).find() && SECOND_PERSON.matcher(output).find()
                || SECOND_PERSON.matcher(input).find() && FIRST_PERSON.matcher(output).find());
    }


    private static final String PAUSE = "\\s*(?:…+|\\.{3,})\\s*";
    private static final String WAIT_WORD = "(?:wait|hold on|kejap|sekejap|tunggu)[,，;；:.。]?\\s*";
    private static final Pattern INTERRUPTED_QUANTITY = Pattern.compile(
            "(?iu)\\b(?:another|an additional|lagi)" + PAUSE + WAIT_WORD
            + "(?:(?:let me |i (?:need to|have to) )?(?:count|(?:check|work out) how many)"
            + "|(?:saya|aku|i) (?:nak |kena |perlu )?kira)\\b");
    private static final Pattern INTERRUPTED_SELECTION = Pattern.compile(
            "(?iu)\\b(?:yang|the one)" + PAUSE + WAIT_WORD
            + "(?:(?:saya|aku|i) (?:nak |mahu |kena |perlu |need to )?)?"
            + "(?:ingat|pilih|semak|check|remember|work out)\\b[^.!?。！？]{0,36}\\b(?:yang mana|mana satu|which one)\\b");
    private static final String BEFORE_MALAY_GATE = "(?iu)\\b(?:dah|sudah)\\b[^,.;:!?，。；：！？]{1,52}";
    private static final Pattern MALAY_TIMING_GATE = Pattern.compile(BEFORE_MALAY_GATE + "\\bnanti\\s+baru\\b");
    private static final Pattern SPLIT_MALAY_GATE = Pattern.compile(BEFORE_MALAY_GATE + "[,.;:!?，。；：！？]+\\s*nanti\\s+baru\\b");

    static String interruptedFocus(String input) {
        if (INTERRUPTED_QUANTITY.matcher(input).find()) return "HOW_MANY?";
        if (INTERRUPTED_SELECTION.matcher(input).find()) return "WHICH_ITEM?";
        return null;
    }

    static boolean preservesTimingClause(String source, String output) {
        // An inserted break can turn an incomplete Malay condition into an assertion.
        return !MALAY_TIMING_GATE.matcher(source).find()
                || SPLIT_MALAY_GATE.matcher(source).find()
                || !SPLIT_MALAY_GATE.matcher(output).find();
    }

    static String activeWording(String source) {
        var markers = CORRECTION.matcher(source);
        if (!markers.find()) return normalize(source);
        String corrected = normalize(source.substring(markers.end()));
        String before = normalize(source.substring(0, markers.start()));
        if (TIME.matcher(corrected).find()) {
            var prior = TIME.matcher(before);
            while (prior.find()) {
                if (prior.end() == before.length()) return before.substring(0, prior.start()) + " " + corrected;
            }
        }
        return normalize(source);
    }

    static boolean hasHan(String value) {
        return value.codePoints().anyMatch(ch -> Character.UnicodeScript.of(ch) == Character.UnicodeScript.HAN);
    }

    static boolean hasTiming(String normalized) {
        return TIME.matcher(normalized).find();
    }

    static boolean retainsLatinWords(String source, String candidate) {
        var original = LATIN_WORD.matcher(source);
        var proposed = LATIN_WORD.matcher(candidate);
        while (original.find()) {
            String word = original.group();
            boolean found = false;
            while (proposed.find()) {
                if (word.equals(proposed.group())) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    static boolean preservesAnchors(String source, String active, String output) {
        return anchors(active, TIME).equals(anchors(output, TIME))
                && anchors(source, PARTICLE).equals(anchors(output, PARTICLE))
                && excludedObjects(source).equals(excludedObjects(output));
    }

    private static String anchors(String wording, Pattern pattern) {
        StringBuilder anchors = new StringBuilder();
        var matches = pattern.matcher(wording);
        while (matches.find()) {
            String anchor = matches.group();
            if (pattern == TIME && anchor.equals(EXPANDED_TOMORROW_MORNING)) {
                anchor = TOMORROW_MORNING;
            }
            anchors.append(anchor).append('|');
        }
        return anchors.toString();
    }

    private static String excludedObjects(String wording) {
        StringBuilder anchors = new StringBuilder();
        var matches = EXCLUSION.matcher(wording);
        while (matches.find()) anchors.append(matches.group(1)).append('|');
        return anchors.toString();
    }

    private Text() {}

    static String normalize(String value) {
        return normalizeWords(value).replaceAll("(?<=\\p{IsHan}) (?=\\p{IsHan})", "");
    }

    private static String normalizeWords(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replace('’', '\'')
                .replaceAll("[^\\p{L}\\p{M}\\p{N}']", " ")
                .replaceAll("\\s+", " ").strip();
    }

    static boolean hasNegation(String value) {
        return NEGATION.matcher(normalize(value)).find();
    }

    /** Repair a repeated word or the start of a stutter before exact phrase lookup. */
    static String repairFragments(String input, Language language) {
        String[] words = (language == Language.ZH ? normalizeWords(input) : normalize(input)).split(" ");
        StringBuilder repaired = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            boolean possiblePrefix = word.length() >= 3
                    || (language == Language.ZH && word.matches("[\\p{IsHan}&&[^我你他她它您咱]]+"));
            if (i + 1 < words.length && (word.equals(words[i + 1])
                    || (possiblePrefix && words[i + 1].startsWith(word) && !hasNegation(word)))) continue;
            if (repaired.length() > 0) repaired.append(' ');
            repaired.append(word);
        }
        String phrase = repaired.toString();
        // Restore verb-first order in short destination fragments. It must still match the library exactly.
        if (language == Language.ZH && phrase.endsWith(" 去")) {
            return normalize("去 " + phrase.substring(0, phrase.length() - 2));
        }
        if (language == Language.EN && phrase.startsWith("to ") && phrase.endsWith(" go")) {
            return "go " + phrase.substring(0, phrase.length() - 3);
        }
        if (language == Language.MS && phrase.endsWith(" nak pergi")) {
            return "nak pergi " + phrase.substring(0, phrase.length() - " nak pergi".length());
        }
        if (language == Language.MIX && phrase.endsWith(" nak 去")) {
            return "nak pergi " + phrase.substring(0, phrase.length() - " nak 去".length());
        }
        return normalize(phrase);
    }
}
