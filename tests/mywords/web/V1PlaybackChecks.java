package mywords.web;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import mywords.ai.AIHelper;
import mywords.app.DemoData;
import mywords.exception.AIServiceException;
import mywords.storage.FileManager;

public final class V1PlaybackChecks {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String EXACT = "  我不要吃药。\nTak sakit lah, just tired.  ";
    private static String origin;
    private static String cookie;

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("mywords-tts-checks");
        FileManager files = new FileManager(directory.toString());
        DemoData.createIfEmpty(files);
        AIHelper ai = new AIHelper(files);
        AtomicInteger calls = new AtomicInteger();
        byte[] audio = new byte[48];
        byte[] header = {'R', 'I', 'F', 'F', 40, 0, 0, 0, 'W', 'A', 'V', 'E'};
        System.arraycopy(header, 0, audio, 0, header.length);
        BrowserTts playback = new BrowserTts((text, language, voice) -> {
            int call = calls.incrementAndGet();
            String expectedVoice = call == 1 ? "voice_4" : "voice_2";
            if (!EXACT.equals(text) || !"auto".equals(language) || !expectedVoice.equals(voice)) {
                throw new AssertionError("Changed the text, language or configured voice");
            }
            if (call > 3) throw new AIServiceException("Fictional failure");
            return audio;
        });
        try (var server = BrowserMain.startV1(Path.of("v1/index.html"), files, ai, 0,
                BrowserApp.LOCAL_ONLY, null, playback)) {
            origin = "http://127.0.0.1:" + server.port();
            expect(200, get(), "\"available\":true");
            expect(401, speak(EXACT, "auto", origin, true), "Sign in");
            signIn();
            expect(403, speak(EXACT, "auto", origin, false), "permission");
            expect(403, speak(EXACT, "auto", "http://example.invalid", true), "local server");
            expect(400, speak(EXACT, "yue", origin, true), "language");
            expect(400, speak("a".repeat(501), "ms", origin, true), "text");
            expect(400, speak(" ", "ms", origin, true), "text");
            expect(400, speak(EXACT, "auto", origin, true, "voice_3"), "voice");
            if (calls.get() != 0) throw new AssertionError("Invalid request reached ILMU");
            for (String preference : new String[]{"female", "male", ""}) {
                var reply = speak(EXACT, "auto", origin, true, preference);
                if (reply.statusCode() != 200 || !Arrays.equals(audio, reply.body())
                        || !reply.headers().firstValue("Content-Type").orElse("").equals("audio/wav")
                        || !reply.headers().firstValue("Cache-Control").orElse("").equals("no-store")) {
                    throw new AssertionError("Expected exact audio with no client caching");
                }
            }
            expect(503, speak(EXACT, "auto", origin, true), "unavailable");
            if (Files.exists(directory.resolve("ai_log.txt"))) throw new AssertionError("TTS wrote an AI log");
        }
        try (var server = BrowserMain.startV1(Path.of("v1/index.html"), files, ai, 0, BrowserApp.LOCAL_ONLY)) {
            origin = "http://127.0.0.1:" + server.port();
            expect(200, get(), "\"available\":false");
            signIn();
            expect(503, speak(EXACT, "auto", origin, true), "unavailable");
        }
        System.out.println("V1 playback HTTP checks passed");
    }

    private static HttpResponse<byte[]> get() throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(origin + "/api/v1-speak")).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private static void signIn() throws Exception {
        var login = HTTP.send(HttpRequest.newBuilder(URI.create(origin + "/api/demo"))
                .header("Origin", origin).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        cookie = login.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
    }

    private static HttpResponse<byte[]> speak(String text, String language, String from, boolean permission) throws Exception {
        return speak(text, language, from, permission, "");
    }

    private static HttpResponse<byte[]> speak(String text, String language, String from, boolean permission,
                                              String preference) throws Exception {
        String body = "text=" + URLEncoder.encode(text, StandardCharsets.UTF_8) + "&language=" + language
                + (preference.isEmpty() ? "" : "&voicePreference=" + preference);
        var builder = HttpRequest.newBuilder(URI.create(origin + "/api/v1-speak"))
                .header("Origin", from).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (cookie != null) builder.header("Cookie", cookie);
        if (permission) builder.header("X-MyWords-TTS-Consent", "yes");
        return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private static void expect(int status, HttpResponse<byte[]> response, String detail) {
        if (status != response.statusCode() || !new String(response.body(), StandardCharsets.UTF_8).contains(detail)) {
            throw new AssertionError("Expected HTTP " + status + " with " + detail + ", got " + response.statusCode());
        }
    }
}
