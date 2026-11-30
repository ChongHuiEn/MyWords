package mywords.hybrid;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class PhraseLibrary {
    private record Phrase(String intent, String[] wording, String[][] aliases, boolean onBoard) {}

    private final Phrase[] phrases;

    PhraseLibrary() {
        Phrase[] storage = new Phrase[64];
        int count = 0;
        InputStream resource = PhraseLibrary.class.getResourceAsStream("phrases.psv");
        if (resource == null) throw new IllegalStateException("Missing MyWords phrase library");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] fields = line.split("\\|", -1);
                if (fields.length != 10 || count == storage.length) throw new IOException("Invalid phrase row");
                String[] wording = new String[4];
                String[][] aliases = new String[4][];
                for (int i = 0; i < wording.length; i++) {
                    wording[i] = fields[2 + 2 * i];
                    aliases[i] = fields[3 + 2 * i].split(";");
                    for (int j = 0; j < aliases[i].length; j++) {
                        aliases[i][j] = Text.normalize(aliases[i][j]);
                    }
                }
                storage[count++] = new Phrase(fields[0], wording, aliases, fields[1].equals("board"));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read MyWords phrase library", e);
        }
        phrases = Arrays.copyOf(storage, count);
    }

    OutputParser.Candidate match(String input, Language language) {
        String normalized = Text.normalize(input);
        if (normalized.isBlank()) return null;
        int mode = language.ordinal();
        OutputParser.Candidate found = null;
        for (Phrase phrase : phrases) {
            for (String alias : phrase.aliases()[mode]) {
                if (!alias.equals(normalized)) continue;
                if (found != null) return null;
                found = new OutputParser.Candidate(phrase.intent(), phrase.wording()[mode]);
            }
        }
        return found;
    }

    String[] board(Language language) {
        String[] result = new String[phrases.length];
        int count = 0;
        for (Phrase phrase : phrases) {
            if (phrase.onBoard()) result[count++] = phrase.wording()[language.ordinal()];
        }
        return Arrays.copyOf(result, count);
    }
}
