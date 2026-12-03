package mywords.web;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import mywords.ai.AIHelper;
import mywords.app.DemoData;
import mywords.exception.AIServiceException;
import mywords.storage.FileManager;

public final class V1SemanticVerificationChecks {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final String WORDS = "Tell the rider I have not paid yet";
    private static final String FIRST = "Tell the rider I have not paid yet.";
    private static final String SECOND = "Please tell the rider I have not paid yet.";
    private static final String CHOICE_SOURCE = "The desk lamp is too bright";
    private static final String CHOICE_DIRECT = "The desk lamp is too bright.";
    private static final String CHOICE_DIM = "Could you dim the desk lamp?";
    private static final String CHOICE_TURN = "Could you turn the desk lamp away?";
    private static final String INVALID = "Tell the rider I have paid.";
    private static final String[] PENDING = {"window latch", "garden fence", "kitchen bracket", "wooden toolbox"};
    private static final CountDownLatch[] ENTERED = new CountDownLatch[PENDING.length];
    private static final CountDownLatch[] RELEASE = new CountDownLatch[PENDING.length];
    private static String origin;
    private static String cookie = "";
    private static String partner;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("mywords-v1-verify-checks-");
        var files = new FileManager(dir.toString());
        DemoData.createIfEmpty(files);
        var generationCalls = new AtomicInteger();
        var verifierCalls = new AtomicInteger();
        var generationEntered = new CountDownLatch(1);
        var generationRelease = new CountDownLatch(1);
        for (int i = 0; i < PENDING.length; i++) {
            ENTERED[i] = new CountDownLatch(1);
            RELEASE[i] = new CountDownLatch(1);
        }
        BrowserApp.HybridProvider provider = (source, language) -> {
            generationCalls.incrementAndGet();
            return switch (source) {
                case WORDS -> result(FIRST, INVALID, SECOND);
                case CHOICE_SOURCE -> intentBatch();
                case "future delivery fixture" -> {
                    generationEntered.countDown();
                    awaitRelease(generationRelease);
                    yield result("Future delivery fixture.");
                }
                case "schema fixture" -> "{\"not\":\"a Hybrid reply\"}";
                case "missing item fixture" -> "{\"version\":1,\"action\":\"clarify\",\"candidates\":[],\"prompt\":\"WHICH_ITEM?\"}";
                case "I do not want any tea today" -> result("I want tea tomorrow.");
                default -> result(source + ".");
            };
        };
        BrowserApp.HybridVerifier verifier = (source, candidates) -> {
            verifierCalls.incrementAndGet();
            if (WORDS.equals(source)) {
                check(candidates.length == 3 && candidates[1] == null && candidates[0].text().equals(FIRST)
                        && candidates[2].text().equals(SECOND), "Negation reversal reached verification");
                return new boolean[]{false, true, true}; // a PASS for the invalid position must never revive it
            }
            if (CHOICE_SOURCE.equals(source)) {
                check(candidates.length == 3
                        && candidates[0].kind() == mywords.hybrid.OutputParser.Kind.DIRECT
                        && candidates[1].kind() == mywords.hybrid.OutputParser.Kind.EXPANSION
                        && candidates[2].kind() == mywords.hybrid.OutputParser.Kind.EXPANSION,
                        "Verified optional requests retain their candidate roles");
                return new boolean[]{true, true, true};
            }
            for (int i = 0; i < PENDING.length; i++) {
                if (!PENDING[i].equals(source)) continue;
                ENTERED[i].countDown();
                awaitRelease(RELEASE[i]);
            }
            return switch (source) {
                case "verifier outage", "verifier timeout" -> throw new AIServiceException("Synthetic provider failure");
                case "invalid verifier batch" -> new boolean[]{true, true};
                case "missing verifier batch" -> null;
                case "reject all fixture" -> new boolean[]{false};
                default -> new boolean[]{true};
            };
        };
        try (var server = BrowserMain.startVerifiedV1(Path.of("v1/index.html"), files, new AIHelper(files), 0,
                provider, verifier)) {
            origin = "http://127.0.0.1:" + server.port();
            signIn();
            expect(200, post("v1-suggest", form(WORDS, true, UUID.randomUUID())), "\"assistance\":\"offline\"");
            check(generationCalls.get() == 0 && verifierCalls.get() == 0, "Consent-off request reached a provider");
            post("consent", "enabled=true");
            expect(200, post("v1-suggest", form(WORDS, false, UUID.randomUUID())), "\"assistance\":\"offline\"");
            expect(200, post("v1-suggest", form("Help me now", true, UUID.randomUUID())), "\"source\":\"LOCAL\"");
            check(generationCalls.get() == 0 && verifierCalls.get() == 0, "Local or per-turn offline request reached a provider");

            var accepted = post("v1-suggest", form(WORDS, true, UUID.randomUUID()));
            expect(200, accepted, SECOND);
            check(accepted.body().contains("\"source\":\"AI\"") && !accepted.body().contains("\"text\":\"" + FIRST)
                    && !accepted.body().contains(INVALID), "Only the verified surviving candidate should display");
            System.setProperty("mywords.v1.trace", "true");
            try {
                var traced = post("v1-suggest", form(WORDS, true, UUID.randomUUID()));
                expect(200, traced, "\"stage\":\"ilmu-generation-output\"");
                expect(200, traced, "\"stage\":\"deterministic-candidate-2\",\"detail\":\"rejected\"");
                expect(200, traced, "\"stage\":\"semantic-candidate-1\",\"detail\":\"reject\"");
                expect(200, traced, "\"stage\":\"semantic-candidate-3\",\"detail\":\"keep\"");
                expect(200, traced, "\"stage\":\"final-route\",\"detail\":\"suggest\"");
                check(!accepted.body().contains("\"trace\":"), "Tracing should be off by default");
            } finally {
                System.clearProperty("mywords.v1.trace");
            }
            int beforeGeneration = generationCalls.get();
            int beforeVerification = verifierCalls.get();
            var choices = post("v1-suggest", form(CHOICE_SOURCE, true, UUID.randomUUID()));
            expect(200, choices, CHOICE_TURN);
            check(choices.body().indexOf(CHOICE_DIRECT) >= 0
                    && choices.body().indexOf(CHOICE_DIRECT) < choices.body().indexOf(CHOICE_DIM)
                    && choices.body().indexOf(CHOICE_DIM) < choices.body().indexOf(CHOICE_TURN)
                    && generationCalls.get() == beforeGeneration + 1
                    && verifierCalls.get() == beforeVerification + 1,
                    "Three ordered choices use one generation and one verification call");
            Path log = dir.resolve("ai_log.txt");
            String kept = Files.readString(log);
            check(kept.contains(SECOND) && !kept.contains(INVALID) && !kept.contains("|" + FIRST), "Unverified text was logged");

            int called = verifierCalls.get();
            for (String input : new String[]{"schema fixture", "missing item fixture", "I do not want any tea today"}) {
                safe(post("v1-suggest", form(input, true, UUID.randomUUID())));
            }
            check(verifierCalls.get() == called, "Invalid, clarify or entirely withheld batch reached verification");

            for (String input : new String[]{"verifier outage", "verifier timeout", "invalid verifier batch",
                    "missing verifier batch", "reject all fixture"}) {
                safe(post("v1-suggest", form(input, true, UUID.randomUUID())));
            }
            check(Files.readString(log).equals(kept), "An unsuccessful verification was logged");

            for (int i = 0; i < PENDING.length; i++) {
                UUID id = UUID.randomUUID();
                var pending = CLIENT.sendAsync(request("v1-suggest", form(PENDING[i], true, id)),
                        HttpResponse.BodyHandlers.ofString());
                try {
                    check(ENTERED[i].await(4, TimeUnit.SECONDS), "Pending verifier did not start");
                    switch (i) {
                        case 0 -> safe(post("v1-suggest", form("newer thought", true, UUID.randomUUID())));
                        case 1 -> expect(200, post("v1-cancel", "turn=" + id), "\"ok\":true");
                        case 2 -> {
                            post("consent", "enabled=false");
                            post("consent", "enabled=true");
                        }
                        case 3 -> {
                            expect(200, post("logout", ""), "\"user\":null");
                            signIn();
                        }
                        default -> throw new AssertionError("Not a test case");
                    }
                } finally {
                    RELEASE[i].countDown();
                }
                expect(409, pending.get(4, TimeUnit.SECONDS), "conversation or AI sharing changed");
            }
            int verifiedBeforeWithdrawal = verifierCalls.get();
            var generating = CLIENT.sendAsync(request("v1-suggest",
                    form("future delivery fixture", true, UUID.randomUUID())), HttpResponse.BodyHandlers.ofString());
            try {
                check(generationEntered.await(4, TimeUnit.SECONDS), "Pending generation did not start");
                post("consent", "enabled=false");
            } finally {
                generationRelease.countDown();
            }
            expect(409, generating.get(4, TimeUnit.SECONDS), "conversation or AI sharing changed");
            check(verifierCalls.get() == verifiedBeforeWithdrawal, "Withdrawn generation reached the verifier");
            check(Files.readString(log).equals(kept), "A stale verification was logged");
        }
        System.out.println("V1 verification HTTP checks passed for consent, candidate IDs, skip, fallback and stale turns");
    }

    private static void awaitRelease(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) throw new AssertionError("Test did not release provider");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static String intentBatch() {
        return "{\"version\":1,\"action\":\"suggest\",\"prompt\":null,\"candidates\":["
                + "{\"intent\":\"GIVE_INFORMATION\",\"kind\":\"DIRECT\",\"text\":" + BrowserForm.quote(CHOICE_DIRECT) + "},"
                + "{\"intent\":\"REQUEST_ACTION\",\"kind\":\"EXPANSION\",\"text\":" + BrowserForm.quote(CHOICE_DIM) + "},"
                + "{\"intent\":\"REQUEST_ACTION\",\"kind\":\"EXPANSION\",\"text\":" + BrowserForm.quote(CHOICE_TURN) + "}]}";
    }

    private static String result(String... candidates) {
        String[] intents = {"REQUEST_ACTION", "ASK_DETAIL", "GIVE_INFORMATION"};
        StringBuilder json = new StringBuilder("{\"version\":1,\"action\":\"suggest\",\"candidates\":[");
        for (int i = 0; i < candidates.length; i++) {
            if (i > 0) json.append(',');
            json.append("{\"intent\":").append(BrowserForm.quote(intents[i])).append(",\"text\":")
                    .append(BrowserForm.quote(candidates[i])).append('}');
        }
        return json.append("],\"prompt\":null}").toString();
    }

    private static String form(String keywords, boolean online, UUID id) {
        return "partner=" + partner + "&keywords=" + URLEncoder.encode(keywords, StandardCharsets.UTF_8)
                + "&interfaceLanguage=en-MY&online=" + online + "&turn=" + id;
    }

    private static void signIn() throws Exception {
        var response = post("demo", "");
        var found = java.util.regex.Pattern.compile("\"Others\":\\[\\{\"id\":\"([^\"]+)\"").matcher(response.body());
        check(response.statusCode() == 200 && found.find(), "Fictional guest has no default partner");
        partner = found.group(1);
    }

    private static HttpResponse<String> post(String action, String form) throws Exception {
        var reply = CLIENT.send(request(action, form), HttpResponse.BodyHandlers.ofString());
        reply.headers().firstValue("Set-Cookie").ifPresent(value -> cookie = value.split(";", 2)[0]);
        return reply;
    }

    private static HttpRequest request(String action, String form) {
        return HttpRequest.newBuilder(URI.create(origin + "/api/" + action)).timeout(Duration.ofSeconds(7))
                .header("Origin", origin).header("Cookie", cookie)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
    }

    private static void safe(HttpResponse<String> response) {
        expect(200, response, "\"assistance\":\"offline\"");
        check(!response.body().contains("\"source\":\"AI\"") && response.body().contains("\"manualPhrases\":["),
                "Unverified text displayed or manual options missing");
    }

    private static void expect(int status, HttpResponse<String> response, String text) {
        check(response.statusCode() == status && response.body().contains(text), status + " / " + text + ": " + response);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
