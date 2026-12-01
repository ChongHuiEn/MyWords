package mywords.hybrid;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class HybridProbe {
    public static void main(String[] args) throws Exception {
        var engine = new HybridEngine();
        try (var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            long revision = 0;
            while ((line = input.readLine()) != null) {
                String[] fields = line.split("\\t", -1);
                Language language = Language.from(fields[0]);
                String text = new String(Base64.getDecoder().decode(fields[1]), StandardCharsets.UTF_8);
                long current = ++revision;
                var turn = engine.begin(current, text, language, false);
                var consented = engine.begin(current, text, language, true);
                // Measure the resolver only, in a warm JVM with the phrase resource already loaded.
                long start = System.nanoTime();
                for (int i = 0; i < 100; i++) turn = engine.begin(current, text, language, false);
                long average = (System.nanoTime() - start) / 100;
                if (fields.length == 3 && consented.modelNeeded()) {
                    String reply = new String(Base64.getDecoder().decode(fields[2]), StandardCharsets.UTF_8);
                    turn = engine.complete(consented, current, true, reply);
                }
                String phrase = turn.candidate() == null ? "" : turn.candidate().text();
                String prompt = turn.output() == null ? null : turn.output().prompt();
                String quote = turn.screen().quotedInput();
                System.out.println(String.join("\t", turn.action(), turn.screen().level().name(),
                        turn.screen().subject().name(), turn.screen().timing().name(), String.valueOf(average),
                        String.valueOf(consented.modelNeeded()), String.valueOf(turn.assistanceAvailable()),
                        encode(phrase), encode(prompt), encode(quote)));
            }
        }
    }

    private static String encode(String text) {
        return Base64.getEncoder().encodeToString((text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
    }
}
