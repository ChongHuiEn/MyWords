package mywords.web;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import mywords.ai.AIHelper;
import mywords.ai.TranscriptRefinement;
import mywords.app.DemoData;
import mywords.exception.AIServiceException;
import mywords.storage.FileManager;

public final class V1SpeechChecks {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static String origin;
    private static String cookie;

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("mywords-asr-checks");
        FileManager files = new FileManager(directory.toString());
        DemoData.createIfEmpty(files);
        AtomicInteger calls = new AtomicInteger();
        byte[] audio = new byte[48];
        byte[] header = {'R', 'I', 'F', 'F', 40, 0, 0, 0, 'W', 'A', 'V', 'E'};
        System.arraycopy(header, 0, audio, 0, header.length);
        checkRefinementResponse(audio);
        checkConsentRechecked(audio);
        try (var server = BrowserMain.startV1(Path.of("v1/index.html"), files, new AIHelper(files), 0,
                BrowserApp.LOCAL_ONLY, (bytes, type) -> {
                    if (!"audio/wav".equals(type) || !java.util.Arrays.equals(audio, bytes)) {
                        throw new AssertionError("Adapter changed the audio or MIME type");
                    }
                    return switch (calls.incrementAndGet()) {
                        case 1 -> "Tak sakit lah, just tired. 我不要 makan.";
                        case 2 -> "";
                        default -> throw new AIServiceException("Fictional failure");
                    };
                })) {
            origin = "http://127.0.0.1:" + server.port();
            expect(200, HTTP.send(HttpRequest.newBuilder(URI.create(origin + "/api/v1-transcribe")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()), "\"available\":true");
            expect(401, upload("audio/wav", audio, origin, true), "Sign in");
            var login = HTTP.send(HttpRequest.newBuilder(URI.create(origin + "/api/demo"))
                    .header("Origin", origin).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
            cookie = login.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
            expect(403, upload("audio/wav", audio, origin, false), "permission");
            expect(403, upload("audio/wav", audio, "http://example.invalid", true), "local server");
            expect(403, upload("audio/wav", audio, origin, true), "AI sentence assistance");
            setConsent(true);
            expect(403, upload("audio/wav", audio, origin, "yes"), "permission");
            expect(415, upload("text/plain", audio, origin, true), "format");
            expect(400, upload("audio/wav", new byte[0], origin, true), "empty");
            expect(400, upload("audio/wav", new byte[48], origin, true), "format");
            expect(413, upload("audio/wav", new byte[3 * 1024 * 1024 + 1], origin, true), "large");
            if (calls.get() != 0) throw new AssertionError("Invalid request reached provider");
            expect(200, upload("audio/wav", audio, origin, true), "Tak sakit lah, just tired. 我不要 makan.");
            expect(200, upload("audio/wav", audio, origin, true), "\"text\":\"\"");
            System.setProperty("mywords.v1.trace", "true");
            try {
                expect(503, upload("audio/wav", audio, origin, true), "gemini-asr-error");
            } finally {
                System.clearProperty("mywords.v1.trace");
            }
            setConsent(false);
            expect(403, upload("audio/wav", audio, origin, true), "AI sentence assistance");
            if (calls.get() != 3) throw new AssertionError("Withdrawal did not stop new ASR requests");
            if (Files.exists(directory.resolve("ai_log.txt"))) throw new AssertionError("ASR created a display log");
        }
        System.out.println("V1 speech HTTP checks passed");
    }

    private static void checkRefinementResponse(byte[] audio) throws Exception {
        var refinement = new TranscriptRefinement(Path.of("v1/malaysian-vocabulary.psv"), (prompt, data) -> {
            throw new AssertionError("Exact or protected spelling should not call the refinement provider");
        });
        checkRefinementResponse(audio, refinement, "Saya lapaar nak makan", "Saya lapar nak makan", true);
        checkRefinementResponse(audio, refinement, "Nak makan chendol", "Nak makan cendol", true);
        checkRefinementResponse(audio, refinement, "Lahar gunung berapi mengalir", "Lahar gunung berapi mengalir", false);
        checkRefinementResponse(audio, refinement, "saya nak air cold", "saya nak air cold", false);
    }

    private static void checkRefinementResponse(byte[] audio, TranscriptRefinement refinement,
                                                String raw, String refined, boolean changed) throws Exception {
        var speech = new BrowserSpeech((bytes, type) -> raw, refinement);
        var reply = speech.transcribe("audio/wav", new ByteArrayInputStream(audio), () -> true);
        String expected = "{\"text\":" + BrowserForm.quote(raw) + ",\"refinement\":{\"text\":"
                + BrowserForm.quote(refined) + ",\"changed\":" + changed;
        if (reply.status() != 200 || !reply.json().startsWith(expected) || !reply.json().contains("\"attempted\":false")) {
            throw new AssertionError("Unexpected raw/refined response for " + raw);
        }
    }

    private static void checkConsentRechecked(byte[] audio) throws Exception {
        for (int remainingChecks : new int[]{0, 1}) {
            var allowedChecks = new AtomicInteger(remainingChecks);
            BooleanSupplier mayShare = () -> allowedChecks.getAndDecrement() > 0;
            var asrCalls = new AtomicInteger();
            var refinement = new TranscriptRefinement(Path.of("v1/malaysian-vocabulary.psv"), (prompt, data) -> {
                throw new AssertionError("Refinement attempted after consent changed");
            });
            var speech = new BrowserSpeech((bytes, type) -> {
                asrCalls.incrementAndGet();
                return "Nak makan roti plantar";
            }, refinement);
            var reply = speech.transcribe("audio/wav", new ByteArrayInputStream(audio), mayShare);
            if (reply.status() != 403 || asrCalls.get() != remainingChecks || reply.json().contains("plantar")) {
                throw new AssertionError("Consent withdrawal did not stop speech processing");
            }
        }
    }

    private static void setConsent(boolean enabled) throws Exception {
        expect(200, HTTP.send(HttpRequest.newBuilder(URI.create(origin + "/api/consent"))
                .header("Origin", origin).header("Cookie", cookie).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("enabled=" + enabled)).build(),
                HttpResponse.BodyHandlers.ofString()), "\"aiSharing\":" + enabled);
    }

    private static HttpResponse<String> upload(String type, byte[] bytes, String from, boolean permission) throws Exception {
        return upload(type, bytes, from, permission ? "gemini-fictional-v1" : null);
    }

    private static HttpResponse<String> upload(String type, byte[] bytes, String from, String permission) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(origin + "/api/v1-transcribe"))
                .header("Origin", from).header("Content-Type", type)
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes));
        if (cookie != null) builder.header("Cookie", cookie);
        if (permission != null) builder.header("X-MyWords-Audio-Consent", permission);
        return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void expect(int status, HttpResponse<String> response, String piece) {
        if (status != response.statusCode() || !response.body().contains(piece)) {
            throw new AssertionError("Expected " + status + " " + piece + ", got "
                    + response.statusCode() + " " + response.body());
        }
    }
}
