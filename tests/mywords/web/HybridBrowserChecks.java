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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import mywords.ai.AIHelper;
import mywords.app.DemoData;
import mywords.exception.AIServiceException;
import mywords.storage.FileManager;

public final class HybridBrowserChecks {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private static final String VALID = "{\"version\":1,\"action\":\"suggest\",\"candidates\":["
            + "{\"intent\":\"REQUEST_ACTION\",\"text\":\"Please turn the blue lamp off.\"}],\"prompt\":null}";
    private static final String THREE_MEANINGS = """
            {"version":1,"action":"suggest","candidates":[
              {"intent":"REQUEST_ACTION","text":"Could you put paper in the printer?"},
              {"intent":"ASK_DETAIL","text":"Is there paper in the printer?"},
              {"intent":"EXPRESS_WISH","text":"I'd like some paper for the printer."}
            ],"prompt":null}
            """;
    private static String origin;
    private static String cookie = "";
    private static int checks;

    public static void main(String[] args) throws Exception {
        Path data = Files.createTempDirectory("mywords-hybrid-browser-checks");
        FileManager files = new FileManager(data.toString());
        DemoData.createIfEmpty(files);
        AtomicInteger calls = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        BrowserApp.HybridProvider fake = (input, language) -> {
            calls.incrementAndGet();
            return switch (input) {
                case "blue lamp turn off" -> VALID;
                case "printer, paper" -> THREE_MEANINGS;
                case "printer paper alternatives" -> THREE_MEANINGS.replace(
                        "I'd like some paper for the printer.", "I don't want paper for the printer.");
                case "bad provider" -> "invalid";
                case "wait please" -> {
                    entered.countDown();
                    try {
                        if (!release.await(5, TimeUnit.SECONDS)) throw new AIServiceException("test timeout");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new AIServiceException("test interrupted");
                    }
                    yield VALID;
                }
                default -> throw new AIServiceException("Fictional timeout or network failure");
            };
        };
        try (var server = BrowserMain.start(Path.of("MyWords.html"), files, new AIHelper(files), 0, fake)) {
            origin = "http://127.0.0.1:" + server.port();
            var login = send("demo", "");
            expect(login, 200, "\"hybridPreview\":true");
            cookie = login.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
            expect(send("suggest", input("kopi tomorrow", "en-MY")), 200, "\"source\":\"SAVED\"");
            expect(send("suggest", input("I can't breathe now", "en-MY")), 200, "\"action\":\"urgent\"");
            var uncertain = send("suggest", input("maybe chest pain", "en-MY"));
            expect(uncertain, 200, "\"action\":\"check\"");
            expect(uncertain, 200, "\"message\":\"Is this happening now? Ask someone nearby for help");
            expect(send("suggest", input("Boleh help me carry this?", "")), 200, "\"language\":\"my-mix\"");
            expect(send("suggest", input("空", "invalid")), 400, "\"error\":");
            expect(send("suggest", input("a".repeat(301), "en-MY")), 400, "\"error\":");
            expect(send("suggest", input("药", "zh-MY")), 200, "\"action\":\"clarify\"");
            expect(send("suggest", input("tandas nak pergi", "ms-MY")), 200, "Saya nak pergi tandas.");
            expect(send("suggest", input("drink, water", "en-MY")), 200, "\"source\":\"LOCAL\"");
            expect(send("suggest", input("toilet", "en-MY")), 200, "\"source\":\"KEYWORDS\"");
            require(calls.get() == 0, "consent off and local routes bypass provider");

            expect(send("consent", "enabled=true"), 200, "\"aiSharing\":true");
            var shown = send("suggest", input("blue lamp turn off", "en-MY"));
            expect(shown, 200, "\"source\":\"AI\"");
            String token = shown.body().split("\"request\":\"", 2)[1].split("\"", 2)[0];
            expect(send("decision", "request=" + token + "&index=0&decision=APPROVE&savePhrase=true"), 200, "\"ok\":true");
            Path log = data.resolve("ai_log.txt");
            require(Files.readAllLines(log).size() == 2, "display log saved one row");
            var options = send("suggest", input("printer, paper", "en-MY"));
            expect(options, 200, "Could you put paper in the printer?");
            expect(options, 200, "Is there paper in the printer?");
            expect(options, 200, "I'd like some paper for the printer.");
            require(Files.readAllLines(log).size() == 5, "all three meanings logged before display");
            token = options.body().split("\"request\":\"", 2)[1].split("\"", 2)[0];
            expect(send("decision", "request=" + token + "&index=2&decision=APPROVE"), 200, "\"ok\":true");
            var partial = send("suggest", input("printer paper alternatives", "en-MY"));
            expect(partial, 200, "Could you put paper in the printer?");
            expect(partial, 200, "Is there paper in the printer?");
            require(!partial.body().contains("I don't want paper for the printer."),
                    "omit changed polarity while retaining valid meanings");
            require(Files.readAllLines(log).size() == 7, "log only the two meanings actually shown");

            expect(send("suggest", input("bad provider", "en-MY")), 200, "\"action\":\"fallback\"");
            expect(send("suggest", input("blue lamp turn off?", "en-MY")), 200, "\"action\":\"fallback\"");
            require(Files.readAllLines(log).size() == 7, "failed replies are never logged as displayed");

            var pending = HTTP.sendAsync(request("suggest", input("wait please", "en-MY")), HttpResponse.BodyHandlers.ofString());
            try {
                require(entered.await(2, TimeUnit.SECONDS), "mock provider was reached");
                expect(send("manual", "partner=CP001&text=Fictional+manual+text&keywords=example"), 200, "\"ok\":true");
                expect(send("consent", "enabled=false"), 200, "\"aiSharing\":false");
                expect(send("suggest", input("chest pain", "en-MY")), 200, "\"action\":\"urgent\"");
            } finally {
                release.countDown();
            }
            expect(pending.get(3, TimeUnit.SECONDS), 409, "\"error\":");
            require(Files.readAllLines(log).size() == 7, "withdrawn consent is checked before display logging");
        }
        FileManager restarted = new FileManager(data.toString());
        restarted.loadAll();
        boolean recovered = false;
        for (var phrase : restarted.getPhrases("P001", "CP001")) {
            recovered |= phrase.getConfirmedText().equals("Fictional manual text");
        }
        require(recovered, "manual phrase survives restart");
        System.out.println(checks + " hybrid browser HTTP checks passed");
    }

    private static String input(String text, String language) {
        return "partner=CP001&language=" + language + "&keywords=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static HttpResponse<String> send(String action, String body) throws Exception {
        return HTTP.send(request(action, body), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpRequest request(String action, String body) {
        return HttpRequest.newBuilder(URI.create(origin + "/api/" + action))
                .timeout(Duration.ofSeconds(3)).header("Origin", origin).header("Cookie", cookie)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private static void expect(HttpResponse<String> reply, int status, String expected) {
        require(reply.statusCode() == status && reply.body().contains(expected),
                "Expected " + status + " " + expected + ", received " + reply.statusCode() + " " + reply.body());
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        checks++;
    }
}
