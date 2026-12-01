package mywords.hybrid;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import mywords.ai.AIHelper;
import mywords.exception.AIServiceException;

/** Evaluation entry point for synthetic input. Optionally consumes a recorded provider reply. */
public final class ComparisonProbe {
    public static void main(String[] args) throws Exception {
        boolean live = args[1].equals("live");
        HybridEngine engine = switch (args[0]) {
            case "first" -> new HybridEngine(HybridEngine.Routing.MODEL_FIRST);
            case "hybrid" -> new HybridEngine(HybridEngine.Routing.LOCAL_FIRST);
            default -> new HybridEngine();
        };
        OutputParser parser = new OutputParser();
        AIHelper provider = live ? AIHelper.forHybrid(null) : null;
        try (var lines = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            for (String line; (line = lines.readLine()) != null;) {
                String[] fields = line.split("\\t", -1);
                var initial = engine.begin(1, decode(fields[1]), Language.from(fields[0]), true);
                var result = initial;
                String providerStatus = "local";
                String providerAction = "";
                String reply = null;
                long millis = 0;
                if (initial.modelNeeded()) {
                    long started = System.nanoTime();
                    providerStatus = "received";
                    try {
                        if (live) reply = provider.generateHybridContent(decode(fields[1]), initial.language());
                        else if (fields.length == 3 && !fields[2].isEmpty()) reply = decode(fields[2]);
                        else providerStatus = "provider_error";
                    } catch (AIServiceException e) {
                        providerStatus = "provider_error";
                    }
                    result = engine.complete(initial, 1, true, reply);
                    if (providerStatus.equals("received")) {
                        try {
                            providerAction = parser.parse(reply).action();
                            boolean passed = providerAction.equals(result.action())
                                    && (!providerAction.equals("suggest") || args[0].equals("baseline") || result.generated());
                            providerStatus = passed ? "accepted" : "withheld";
                        } catch (OutputParser.InvalidOutput e) {
                            providerStatus = "invalid_reply";
                        }
                    }
                    millis = (System.nanoTime() - started) / 1_000_000;
                }
                System.out.println(String.join("\t", result.action(), result.screen().level().name(),
                        result.screen().subject().name(), result.screen().timing().name(), providerStatus,
                        providerAction, String.valueOf(initial.modelNeeded()), String.valueOf(millis),
                        encode(result.candidate() == null ? null : result.candidate().text()),
                        encode(result.output() == null ? null : result.output().prompt()),
                        encode(result.screen().quotedInput()), encode(reply)));
            }
        }
    }

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private static String encode(String value) {
        return value == null ? "" : Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
