package mywords.ai;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads editorial vocabulary separately from the offline safe-phrase library. */
public final class MalaysianVocabulary {
    private static final int MAX_ENTRIES = 160;
    private static final String FOOD = "food";
    private static final String APPETITE = "appetite";
    private static final String LETTER_OR_NUMBER = "[\\p{L}\\p{M}\\p{N}]";
    private static final Pattern HAN = Pattern.compile("\\p{IsHan}");
    private static final Pattern NUMBER = Pattern.compile("\\p{N}");
    private static final String VENUE_LABEL = "(?:kedai|gerai|restoran|restaurant|cafe|café|shop|stall|brand)";
    private static final Pattern VENUE_BEFORE = Pattern.compile("(?iu)\\b" + VENUE_LABEL + "\\h+\\z");
    private static final Pattern VENUE_AFTER = Pattern.compile("(?iu)\\h+" + VENUE_LABEL + "\\b");

    private record Entry(String canonical, String category, Pattern protectedTerms, Pattern aliases, Pattern context,
                         Pattern verifiedAlias, Pattern foodName) {}
    record Match(int start, int end, String original, String replacement, String category, boolean verified) {}

    private final Entry[] entries = new Entry[MAX_ENTRIES];
    private int count;

    public MalaysianVocabulary(Path path) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] fields = line.split("\\|", -1);
                if ((fields.length != 7 && fields.length != 8) || count == entries.length || fields[0].isBlank()
                        || (!fields[6].equals("yes") && !fields[6].equals("no"))
                        || (fields[6].equals("yes") && !fields[4].isEmpty())
                        || (!fields[4].isEmpty() && fields[5].isEmpty())) {
                    throw new IOException("Invalid Malaysian vocabulary entry.");
                }
                Pattern aliases = terms(fields[4]);
                String verified = fields.length == 8 ? fields[7].strip() : "";
                if (!verified.isEmpty() && ((!FOOD.equals(fields[1]) && !APPETITE.equals(fields[1])) || aliases == null
                        || !aliases.matcher(verified).matches() || !verified.matches("\\p{L}+(?: \\p{L}+)*"))) {
                    throw new IOException("A verified alias must be one exact food or appetite spelling from the ASR alias column.");
                }
                String protectedWords = fields[6].equals("yes") ? fields[0] + "," + fields[3] : "";
                entries[count++] = new Entry(fields[0], fields[1], terms(protectedWords), aliases, terms(fields[5]),
                        terms(verified), FOOD.equals(fields[1]) ? terms(fields[0]) : null);
            }
        }
    }

    /** Use a locally verified spelling for a clear food request before generation. */
    public String correctFoodInput(String text) {
        if (isProtected(text)) return text;
        Match match = findOne(text, false);
        if (match == null || !match.verified()) return text;
        return text.substring(0, match.start()) + match.replacement() + text.substring(match.end());
    }

    /** Correct a generated alias only when the request identifies the same dish. */
    public String correctFoodSuggestion(String input, String suggestion) {
        // Protected words can block editing the input while the food match still identifies the dish.
        Match inputMatch = findOne(input, false);
        String verifiedInput = inputMatch != null && inputMatch.verified() ? inputMatch.replacement() : "";
        for (int i = 0; i < count; i++) {
            Entry entry = entries[i];
            Pattern dish = entry.foodName();
            if (dish == null || entry.verifiedAlias() == null
                    || (!dish.matcher(verifiedInput).matches() && !mentionsDish(input, dish))) continue;
            String candidate = suggestion;
            suggestion = entry.verifiedAlias().matcher(candidate).replaceAll(match -> Matcher.quoteReplacement(
                    hasVenueLabel(candidate, match) ? match.group() : preserveCase(match.group(), entry.canonical())));
        }
        return suggestion;
    }

    boolean startsWithFood(String text) {
        for (int i = 0; i < count; i++) {
            Pattern name = entries[i].foodName();
            if (name == null) continue;
            var match = name.matcher(text);
            if (match.lookingAt() && !hasVenueLabel(text, match)) return true;
        }
        return false;
    }

    private static boolean mentionsDish(String text, Pattern dish) {
        var matches = dish.matcher(text);
        while (matches.find()) {
            if (!hasVenueLabel(text, matches)) return true;
        }
        return false;
    }

    private static boolean hasVenueLabel(String text, MatchResult match) {
        return VENUE_BEFORE.matcher(text).region(0, match.start()).find()
                || VENUE_AFTER.matcher(text).region(match.end(), text.length()).lookingAt();
    }

    boolean isProtected(String text) {
        if (NUMBER.matcher(text).find()) return true;
        String normalizedPunctuation = text.replace("’", "'");
        for (int i = 0; i < count; i++) {
            var pattern = entries[i].protectedTerms();
            if (pattern != null && pattern.matcher(normalizedPunctuation).find()) return true;
        }
        return false;
    }

    Match findOne(String text) {
        return findOne(text, true);
    }

    private Match findOne(String text, boolean includeAppetite) {
        Match result = null;
        for (int i = 0; i < count; i++) {
            Entry entry = entries[i];
            if (entry.aliases() == null || (!includeAppetite && APPETITE.equals(entry.category()))) continue;
            var matches = entry.aliases().matcher(text);
            while (matches.find()) {
                String original = matches.group();
                boolean verified = entry.verifiedAlias() != null && entry.verifiedAlias().matcher(original).matches();
                if (!hasCorrectionContext(entry, text, matches, verified)) continue;
                if (HAN.matcher(original).find() || HAN.matcher(entry.canonical()).find()) continue;
                if (looksLikeName(original) || hasVenueLabel(text, matches)) continue;
                if (result != null) return null;
                result = new Match(matches.start(), matches.end(), original, preserveCase(original, entry.canonical()),
                        entry.category(), verified);
            }
        }
        return result;
    }

    private static boolean hasCorrectionContext(Entry entry, String text, MatchResult alias, boolean verified) {
        if (APPETITE.equals(entry.category())) {
            // An appetite repair needs a direct first-person fragment with a following food request.
            String speaker = text.substring(0, alias.start()).strip();
            String following = text.substring(alias.end()).replaceFirst("\\A[\\h,，]+", "");
            return (speaker.isEmpty() || speaker.equalsIgnoreCase("saya") || speaker.equalsIgnoreCase("aku"))
                    && entry.context().matcher(following).lookingAt();
        }
        if (verified && text.substring(0, alias.start()).isBlank()
                && text.substring(alias.end()).matches("[\\s.!?。！？]*")) return true;
        String near = text.substring(Math.max(0, alias.start() - 60), alias.start())
                + " " + text.substring(alias.end(), Math.min(text.length(), alias.end() + 60));
        return entry.context().matcher(near).find();
    }

    private static Pattern terms(String values) {
        if (values.isBlank()) return null;
        StringBuilder pattern = new StringBuilder();
        for (String term : values.split(",")) {
            if (term.isBlank()) continue;
            if (pattern.length() > 0) pattern.append('|');
            boolean han = HAN.matcher(term).find();
            if (!han) pattern.append("(?<!").append(LETTER_OR_NUMBER).append(')');
            String[] words = term.strip().split("\\s+");
            for (int i = 0; i < words.length; i++) {
                if (i > 0) pattern.append("[ \\t]+");
                pattern.append(Pattern.quote(words[i]));
            }
            if (!han) pattern.append("(?!").append(LETTER_OR_NUMBER).append(')');
        }
        return Pattern.compile(pattern.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private static boolean looksLikeName(String text) {
        if (text.equals(text.toUpperCase(Locale.ROOT))) return false;
        for (int i = 1; i < text.length(); i++) {
            if (Character.isWhitespace(text.charAt(i - 1)) && Character.isUpperCase(text.charAt(i))) return true;
        }
        return false;
    }

    private static String preserveCase(String original, String canonical) {
        if (original.equals(original.toUpperCase(Locale.ROOT))) return canonical.toUpperCase(Locale.ROOT);
        if (Character.isUpperCase(original.charAt(0))) {
            return Character.toUpperCase(canonical.charAt(0)) + canonical.substring(1);
        }
        return canonical;
    }
}
