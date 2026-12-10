package mywords.web;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import mywords.ai.AIHelper;
import mywords.app.DemoData;
import mywords.storage.FileManager;

/** Exercises Java's consent ordering and provider gates through real HTTP requests. */
public final class V17ConsentOrderChecks {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final byte[] AUDIO = java.util.Arrays.copyOf(
            new byte[]{'R', 'I', 'F', 'F', 40, 0, 0, 0, 'W', 'A', 'V', 'E'}, 48);
    private final String origin;

    private V17ConsentOrderChecks(String origin) {
        this.origin = origin;
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1) checkScope(args[0]);
        else for (String scope : new String[]{"ai", "voice"}) checkScope(scope);
        System.out.println("Both V17 consent scopes protect provider calls after stale and concurrent requests.");
    }

    private static void checkScope(String scope) throws Exception {
        Path root = Files.createTempDirectory("mywords-consent-order-");
        FileManager files = new FileManager(root.toString());
        DemoData.createIfEmpty(files);
        AtomicInteger generation = new AtomicInteger(), speech = new AtomicInteger(), synthesis = new AtomicInteger();
        var started = new CompletableFuture<Void>();
        var release = new CompletableFuture<Void>();
        try (var server = BrowserMain.startV1(Path.of("v1/index.html"), files, new AIHelper(files), 0,
                (text, language) -> {
                    generation.incrementAndGet();
                    if (text.equals("fictional duplicate lantern")) {
                        started.complete(null);
                        release.orTimeout(5, TimeUnit.SECONDS).join();
                    }
                    return null;
                },
                (audio, type) -> { speech.incrementAndGet(); return "Fictional blue lantern"; },
                new BrowserTts((text, language, voice) -> { synthesis.incrementAndGet(); return AUDIO; }))) {
            var test = new V17ConsentOrderChecks("http://127.0.0.1:" + server.port());
            var guest = test.send("demo", "", "", 200);
            String cookie = guest.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
            String partner = guest.body().split("\"Others\":\\[\\{\"id\":\"")[1].split("\"")[0];
            String other = scope.equals("ai") ? "voice" : "ai";
            String state = test.state(cookie);
            state = test.settings(cookie, fields(other, true, revision(state, other)), 200).body();
            String before = revision(state, scope);
            String delayedGrant = fields(scope, true, before);
            test.settings(cookie, delayedGrant, 200);
            test.settings(cookie, delayedGrant, 200); // Duplicate grant before withdrawal is harmless.
            String withdrawal = fields(scope, false, before);
            test.settings(cookie, withdrawal, 200);
            test.settings(cookie, delayedGrant, 409);
            test.settings(cookie, delayedGrant, 409);
            test.settings(cookie, withdrawal, 409);
            test.settings(cookie, scope + "=true", 409);
            if ("ai".equals(scope)) test.send("consent", cookie, "enabled=true&aiRevision=" + before, 409);
            state = test.state(cookie);
            test.settings(cookie, delayedGrant + "&" + fields(other, false, revision(state, other)), 409);
            state = test.state(cookie);
            expectFlag(state, scope, false);
            expectFlag(state, other, true);
            test.probeProviders(cookie, partner, other.equals("ai"), other.equals("voice"));
            if (generation.get() != (other.equals("ai") ? 1 : 0) || speech.get() != generation.get()
                    || synthesis.get() != (other.equals("voice") ? 1 : 0)) {
                throw new AssertionError("Provider calls ignored scope separation after withdrawal: " + scope);
            }

            String current = revision(state, scope);
            test.settings(cookie, fields(scope, true, current), 200);
            test.settings(cookie, withdrawal, 409); // A replay cannot undo the explicit new grant.
            expectFlag(test.state(cookie), scope, true);
            test.probeProviders(cookie, partner, true, true);
            if (generation.get() != (other.equals("ai") ? 2 : 1) || speech.get() != generation.get()
                    || synthesis.get() != (other.equals("voice") ? 2 : 1)) {
                throw new AssertionError("Explicit grant did not restore the affected provider: " + scope);
            }
            if ("ai".equals(scope)) {
                var pending = HTTP.sendAsync(test.request("v1-suggest", cookie, "partner=" + partner
                        + "&keywords=fictional+duplicate+lantern&online=true&managed=true&turn=" + UUID.randomUUID()).build(),
                        HttpResponse.BodyHandlers.ofString());
                try {
                    started.get(5, TimeUnit.SECONDS);
                    test.settings(cookie, fields(scope, true, current), 200);
                    test.send("consent", cookie, "enabled=true&aiRevision=" + current, 200);
                } finally {
                    release.complete(null);
                }
                expectStatus(pending.get(5, TimeUnit.SECONDS), 200);
            }

            var enable = HTTP.sendAsync(test.request("v17-settings", cookie, fields(scope, true, current)).build(),
                    HttpResponse.BodyHandlers.ofString());
            var disable = HTTP.sendAsync(test.request("v17-settings", cookie, fields(scope, false, current)).build(),
                    HttpResponse.BodyHandlers.ofString());
            int enabledStatus = enable.get(5, TimeUnit.SECONDS).statusCode();
            if (enabledStatus != 200 && enabledStatus != 409) throw new AssertionError("Unexpected concurrent grant status.");
            expectStatus(disable.get(5, TimeUnit.SECONDS), 200);
            expectFlag(test.state(cookie), scope, false);
            expectFlag(test.state(cookie), other, true);
            test.settings(cookie, fields(scope, true, current), 409);
            System.out.println(scope + ": stale and duplicate requests, concurrent withdrawal, and provider scope passed.");
        }
    }

    private void probeProviders(String cookie, String partner, boolean ai, boolean voice) throws Exception {
        var suggestion = send("v1-suggest", cookie, "partner=" + partner + "&keywords=fictional+lantern+fixture"
                + "&online=true&managed=true&turn=" + UUID.randomUUID(), 200);
        if (!ai && !suggestion.body().contains("\"assistance\":\"offline\"")) {
            throw new AssertionError("AI withdrawal did not return offline suggestions.");
        }
        var upload = HttpRequest.newBuilder(URI.create(origin + "/api/v1-transcribe"))
                .header("Origin", origin).header("Cookie", cookie).header("Content-Type", "audio/wav")
                .header("X-MyWords-Audio-Consent", "gemini-fictional-v1")
                .POST(HttpRequest.BodyPublishers.ofByteArray(AUDIO));
        expectStatus(HTTP.send(upload.build(), HttpResponse.BodyHandlers.ofString()), ai ? 200 : 403);
        var playback = request("v1-speak", cookie, "text=Fictional+blue+lantern&language=en")
                .header("X-MyWords-TTS-Consent", "yes");
        expectStatus(HTTP.send(playback.build(), HttpResponse.BodyHandlers.ofString()), voice ? 200 : 403);
    }

    private String state(String cookie) throws Exception {
        return send("v17-state", cookie, "", 200).body();
    }

    private HttpResponse<String> settings(String cookie, String form, int expected) throws Exception {
        return send("v17-settings", cookie, form, expected);
    }

    private HttpResponse<String> send(String action, String cookie, String form, int expected) throws Exception {
        var response = HTTP.send(request(action, cookie, form).build(), HttpResponse.BodyHandlers.ofString());
        expectStatus(response, expected);
        return response;
    }

    private HttpRequest.Builder request(String action, String cookie, String body) {
        var builder = HttpRequest.newBuilder(URI.create(origin + "/api/" + action))
                .header("Origin", origin).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (!cookie.isEmpty()) builder.header("Cookie", cookie);
        return builder;
    }

    private static String fields(String scope, boolean enabled, String revision) {
        return scope + "=" + enabled + "&" + scope + "Revision=" + revision;
    }

    private static String revision(String json, String scope) {
        String prefix = "\"" + scope + "Revision\":\"";
        int index = json.indexOf(prefix);
        if (index < 0) return "0"; // Also exercise the original candidate without the revision protocol.
        int start = index + prefix.length();
        return json.substring(start, json.indexOf('"', start));
    }

    private static void expectFlag(String json, String scope, boolean enabled) {
        if (!json.contains("\"" + scope + "\":" + enabled)) {
            throw new AssertionError("Wrong committed " + scope + " consent: " + json);
        }
    }

    private static void expectStatus(HttpResponse<String> response, int expected) {
        if (response.statusCode() != expected) {
            throw new AssertionError(response.uri().getPath() + " expected " + expected
                    + ", received " + response.statusCode() + ": " + response.body());
        }
    }
}
