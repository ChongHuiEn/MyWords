package mywords.ai;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

/** A separate TTS-only pronunciation resource. Its entries never replace text in the app. */
final class TtsPronunciations {
    private static final Pattern RESPELLING = Pattern.compile("[\\p{L}\\p{M} '’-]+");

    private TtsPronunciations() {}

    static String forSentence(Path file, String sentence) {
        StringBuilder entries = new StringBuilder();
        String[] included = new String[100];
        int count = 0;
        try (var reader = Files.newBufferedReader(file)) {
            for (String line; count < included.length && (line = reader.readLine()) != null;) {
                if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                String[] fields = line.split("\\|", -1);
                if (fields.length != 2) continue;
                String written = fields[0].strip();
                String spoken = fields[1].strip();
                if (written.isEmpty() || written.length() > 80 || spoken.length() > 200
                        || !RESPELLING.matcher(spoken).matches() || written.codePoints().anyMatch(Character::isISOControl)) {
                    continue;
                }
                Pattern term = Pattern.compile("(?iu)(?<![\\p{L}\\p{M}\\p{N}])" + Pattern.quote(written)
                        + "(?![\\p{L}\\p{M}\\p{N}])");
                if (!term.matcher(sentence).find() || alreadyIncluded(included, count, written)) continue;
                String entry = AIResponseParser.quote(written) + ":" + AIResponseParser.quote(spoken);
                // A UTF-16 code unit takes at most three UTF-8 bytes. Stay under the provider's 16 KiB limit.
                if (entries.length() + entry.length() >= 5000) break;
                if (count > 0) entries.append(',');
                entries.append(entry);
                included[count++] = written;
            }
        } catch (IOException e) {
            return "";
        }
        return count == 0 ? "" : "{" + entries + "}";
    }

    private static boolean alreadyIncluded(String[] keys, int count, String key) {
        for (int i = 0; i < count; i++) {
            if (keys[i].equalsIgnoreCase(key)) return true;
        }
        return false;
    }
}
