package mywords.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import mywords.ai.AIHelper;
import mywords.ai.GenerationRequest;
import mywords.ai.TranscriptRefinement;
import mywords.ai.V1Trace;
import mywords.app.DemoData;
import mywords.exception.InvalidInputException;
import mywords.exception.StorageFullException;
import mywords.storage.FileManager;

/** Runs Role D's HTML and the Java backend together on the local computer. */
public final class BrowserMain implements AutoCloseable {
    private final HttpServer server;

    private final ExecutorService executor;

    private BrowserMain(HttpServer server, ExecutorService executor) {
        this.server = server;
        this.executor = executor;
    }

    public static void main(String[] args) throws IOException, InvalidInputException, StorageFullException {
        String envPort = System.getenv("PORT"); // set by hosting services such as Railway; unset on a laptop
        boolean online = envPort != null && !envPort.isBlank();
        int port = online ? Integer.parseInt(envPort.trim()) : 8080;
        boolean v1 = Boolean.getBoolean("mywords.v1"); // online too, so the deployed demo shows the newest v1 UI
        boolean openBrowser = !online;
        for (String arg : args) {
            if ("--no-open".equals(arg)) openBrowser = false; // useful for tests and servers without a screen
            else port = Integer.parseInt(arg);
        }
        FileManager files = new FileManager(v1 ? "data/v1" : "data");
        files.loadAll();
        DemoData.createIfEmpty(files);
        AIHelper hybridAi = AIHelper.forHybrid(files);
        BrowserApp.HybridProvider hybrid = null;
        BrowserApp.HybridVerifier verifier = null;
        if (v1 || (!online && Boolean.getBoolean("mywords.hybrid"))) {
            hybrid = BrowserApp.LOCAL_ONLY;
            if (Boolean.getBoolean("mywords.hybrid.online")) {
                if (v1) {
                    hybrid = new BrowserApp.HybridProvider() {
                        @Override
                        public String ask(String keywords, mywords.hybrid.Language language)
                                throws mywords.exception.AIServiceException {
                            return hybridAi.generateV1HybridContent(keywords, language);
                        }

                        @Override
                        public String ask(GenerationRequest request, mywords.hybrid.Language language)
                                throws mywords.exception.AIServiceException {
                            return hybridAi.generateV1HybridContent(request, language);
                        }
                    };
                } else {
                    hybrid = hybridAi::generateHybridContent;
                }
                if (v1) verifier = hybridAi::verifyV1HybridCandidates;
            }
        }
        AIHelper ai = new AIHelper(files);
        boolean ilmuAvailableInV1 = v1 && hybrid != BrowserApp.LOCAL_ONLY;
        BrowserSpeech.Transcriber asr = ilmuAvailableInV1 ? geminiSpeech(files) : null;
        if (v1) System.out.println("V1 Talk: " + (asr == null ? "Gemini ASR disabled" : "Gemini Configuration C armed for consented Talk"));
        boolean onlineVoice = ilmuAvailableInV1 && AIHelper.hasIlmuSpeechConfig();
        BrowserTts tts = new BrowserTts(onlineVoice ? ai::synthesizeSpeech : null);
        // Say which voice is used, so a teammate can see why sentences sound like the computer's own voice.
        if (v1) System.out.println("V1 Voice: " + (onlineVoice ? "ILMU Malaysian voice ready"
                : "ILMU voice off, using this computer's voices (check AI_ENDPOINT in config.txt and start with hybrid online)"));
        BrowserMain browser = start(Path.of(v1 ? "v1/index.html" : "MyWords.html"),
                files, ai, port, online, hybrid, verifier, v1, asr, asr == null ? null : refinement(files), tts);
        Runtime.getRuntime().addShutdownHook(new Thread(browser::close));
        String address = online ? "port " + browser.port() + " (online mode)" : "http://127.0.0.1:" + browser.port() + "/";
        System.out.println("MyWords is ready at " + address);
        if (!online) System.out.println("Keep this window open while you use MyWords. Press Ctrl+C to stop.");
        if (openBrowser) openInBrowser("http://127.0.0.1:" + browser.port() + "/");
    }

    private static BrowserSpeech.Transcriber geminiSpeech(FileManager files) {
        if (!Boolean.getBoolean("mywords.gemini.demo.approved")) return null;
        try {
            return AIHelper.forGeminiSpeech(files, Path.of("v1/malaysian-vocabulary.psv"))::ask;
        } catch (IOException e) {
            System.err.println("Gemini ASR requires GEMINI_API_KEY and the reviewed vocabulary bank.");
            return null;
        }
    }

    private static TranscriptRefinement refinement(FileManager files) {
        if (!Boolean.parseBoolean(System.getProperty("mywords.refinement.enabled", "true"))) return null;
        try {
            return new TranscriptRefinement(Path.of("v1/malaysian-vocabulary.psv"),
                    AIHelper.forHybrid(files)::askRefinement);
        } catch (IOException e) {
            System.err.println("Transcript refinement could not load the vocabulary bank. Using raw transcripts.");
            return null;
        }
    }

    /** Opens the page in the default browser when the computer has a desktop; otherwise the user opens the address. */
    private static void openInBrowser(String address) {
        try {
            if (!java.awt.GraphicsEnvironment.isHeadless() && java.awt.Desktop.isDesktopSupported()
                    && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(address));
            }
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            System.out.println("Open " + address + " in Chrome or Edge.");
        }
    }

    static BrowserMain start(Path html, FileManager files, AIHelper ai, int port)
            throws IOException, InvalidInputException, StorageFullException {
        return start(html, files, ai, port, null);
    }

    static BrowserMain start(Path html, FileManager files, AIHelper ai, int port, BrowserApp.HybridProvider hybrid)
            throws IOException, InvalidInputException, StorageFullException {
        return start(html, files, ai, port, false, hybrid, null, false, null, null, new BrowserTts(null));
    }

    static BrowserMain startV1(Path html, FileManager files, AIHelper ai, int port, BrowserApp.HybridProvider hybrid)
            throws IOException, InvalidInputException, StorageFullException {
        return startV1(html, files, ai, port, hybrid, null);
    }

    static BrowserMain startV1(Path html, FileManager files, AIHelper ai, int port, BrowserApp.HybridProvider hybrid,
                               BrowserSpeech.Transcriber speech)
            throws IOException, InvalidInputException, StorageFullException {
        return startV1(html, files, ai, port, hybrid, speech, new BrowserTts(null));
    }

    static BrowserMain startV1(Path html, FileManager files, AIHelper ai, int port, BrowserApp.HybridProvider hybrid,
                               BrowserSpeech.Transcriber speech, BrowserTts tts)
            throws IOException, InvalidInputException, StorageFullException {
        return start(html, files, ai, port, false, hybrid, null, true, speech, null, tts);
    }

    static BrowserMain startVerifiedV1(Path html, FileManager files, AIHelper ai, int port,
                                       BrowserApp.HybridProvider hybrid, BrowserApp.HybridVerifier verifier)
            throws IOException, InvalidInputException, StorageFullException {
        return start(html, files, ai, port, false, hybrid, verifier, true, null, null, new BrowserTts(null));
    }

    /** Hosted mode listens on all addresses and uses the public HTTPS origin. */
    private static BrowserMain start(Path html, FileManager files, AIHelper ai, int port,
                                     boolean online, BrowserApp.HybridProvider hybrid, BrowserApp.HybridVerifier verifier,
                                     boolean v1, BrowserSpeech.Transcriber transcriber,
                                     TranscriptRefinement refinement, BrowserTts tts)
            throws IOException, InvalidInputException, StorageFullException {
        Files.readAllBytes(html); // fail at start-up, not on the first visit, if the page is missing
        BrowserApp app = new BrowserApp(files, ai, hybrid, verifier, v1, v1 ? html.resolveSibling("malaysian-vocabulary.psv") : null);
        BrowserSpeech speech = new BrowserSpeech(transcriber, refinement);
        HttpServer server = HttpServer.create(new InetSocketAddress(online ? "0.0.0.0" : "127.0.0.1", port), 16);
        ExecutorService executor = hybrid == null ? null : Executors.newFixedThreadPool(4);
        if (executor != null) server.setExecutor(executor);
        int boundPort = server.getAddress().getPort();
        server.createContext("/", exchange -> serve(exchange, boundPort, online, html, app, v1, speech, tts));
        server.start();
        return new BrowserMain(server, executor);
    }

    int port() {
        return server.getAddress().getPort();
    }

    @Override public void close() {
        server.stop(0);
        if (executor != null) executor.shutdownNow();
    }

    private static void serve(HttpExchange exchange, int port, boolean online, Path html, BrowserApp app, boolean v1,
                              BrowserSpeech speech, BrowserTts tts)
            throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
            exchange.getResponseHeaders().set("Permissions-Policy", "microphone=(self), camera=(), geolocation=()");
            exchange.getResponseHeaders().set("Content-Security-Policy",
                    "default-src 'self'; script-src 'self' 'unsafe-inline'; "
                    + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                    + "font-src 'self' https://fonts.gstatic.com; connect-src 'self'; "
                    + "img-src 'self' data:; frame-ancestors 'none'; form-action 'self'");
            String hostHeader = exchange.getRequestHeaders().getFirst("Host");
            String host = online ? publicHost(hostHeader) : localHost(hostHeader, port);
            if (host == null) {
                error(exchange, 403, "Open the local MyWords address.");
                return;
            }
            String origin = (online ? "https://" : "http://") + host; // the only page allowed to call the API
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            if (v1 && "/api/v1-transcribe".equals(path) && "GET".equals(method)) {
                send(exchange, 200, "application/json; charset=UTF-8", speech.capability().getBytes(StandardCharsets.UTF_8));
            } else if (v1 && "/api/v1-transcribe".equals(path) && "POST".equals(method)) {
                transcribe(exchange, origin, app, speech);
            } else if (v1 && "/api/v1-speak".equals(path) && "GET".equals(method)) {
                send(exchange, 200, "application/json; charset=UTF-8",
                        ("{\"available\":" + tts.available() + "}").getBytes(StandardCharsets.UTF_8));
            } else if (v1 && "/api/v1-speak".equals(path) && "POST".equals(method)) {
                synthesize(exchange, origin, app, tts);
            } else if (v1 && "GET".equals(method)) {
                serveV1(exchange, html, path);
            } else if (!v1 && "GET".equals(method) && ("/".equals(path) || "/MyWords.html".equals(path))) {
                send(exchange, 200, "text/html; charset=UTF-8", Files.readAllBytes(html)); // re-read: a pull shows at once
            } else if ("GET".equals(method) && "/mywords.css".equals(path)) {
                send(exchange, 200, "text/css; charset=UTF-8", Files.readAllBytes(html.resolveSibling("mywords.css")));
            } else if ("GET".equals(method) && "/browser.js".equals(path)) {
                send(exchange, 200, "text/javascript; charset=UTF-8", Files.readAllBytes(html.resolveSibling("browser.js")));
            } else if (path.startsWith("/api/") && "POST".equals(method)) {
                String action = path.substring(5);
                if (v1 ? BrowserV1.accepts(action) : !action.startsWith("v1-")) {
                    api(exchange, origin, action, app, v1);
                } else {
                    error(exchange, 404, "Page not found.");
                }
            } else {
                error(exchange, 404, "Page not found.");
            }
        }
    }

    private static void serveV1(HttpExchange exchange, Path html, String path) throws IOException {
        if (path.matches("/urgent-help-(en|ms|zh)-(male|female)\\.wav")) {
            Path audio = html.resolveSibling(path.substring(1));
            if (Files.isRegularFile(audio)) send(exchange, 200, "audio/wav", Files.readAllBytes(audio));
            else error(exchange, 404, "Local audio unavailable.");
            return;
        }
        String type = switch (path) {
            case "/", "/index.html" -> "text/html";
            case "/styles.css", "/onboarding.css", "/signup.css" -> "text/css";
            case "/copy.js", "/services.js", "/playback.js", "/onboarding.js", "/app.js", "/recorder.js",
                    "/signup.js" -> "text/javascript";
            default -> null;
        };
        if (type == null) {
            error(exchange, 404, "Page not found.");
            return;
        }
        Path file = type.equals("text/html") ? html : html.resolveSibling(path.substring(1));
        send(exchange, 200, type + "; charset=UTF-8", Files.readAllBytes(file));
    }

    /** Only this computer's own addresses are accepted, which blocks pages from other sites (DNS rebinding). */
    static String localHost(String host, int port) {
        String[] allowed = {"127.0.0.1:" + port, "localhost:" + port};
        for (String candidate : allowed) {
            if (candidate.equalsIgnoreCase(host)) return candidate.toLowerCase(Locale.ROOT);
        }
        return null;
    }

    /** Online mode: the hosting service's HTTPS name (letters, digits, dots, hyphens only). */
    static String publicHost(String host) {
        if (host == null || host.isEmpty() || host.length() > 253) return null;
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '.' || c == '-';
            if (!ok) return null;
        }
        return host.toLowerCase(Locale.ROOT);
    }

    private static void api(HttpExchange exchange, String expectedOrigin, String action, BrowserApp app, boolean v1)
            throws IOException {
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        if (origin == null || !expectedOrigin.equalsIgnoreCase(origin)) {
            error(exchange, 403, "Open MyWords from its local server.");
            return;
        }
        if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("application/x-www-form-urlencoded")) {
            error(exchange, 415, "Expected a form submission.");
            return;
        }
        byte[] body = exchange.getRequestBody().readNBytes(8193);
        if (body.length > 8192) {
            error(exchange, 413, "The request is too large.");
            return;
        }
        try {
            BrowserForm form = new BrowserForm(new String(body, StandardCharsets.UTF_8));
            String cookieName = v1 ? v1CookieName(exchange) : "mywords";
            boolean trace = v1 && "v1-suggest".equals(action) && V1Trace.enabled();
            BrowserApp.Reply result;
            String json;
            if (trace) V1Trace.start();
            try {
                result = app.run(action, form, cookie(exchange, cookieName));
                json = trace && result.status() == 200 ? V1Trace.attach(result.json()) : result.json();
            } finally {
                if (trace) V1Trace.clear();
            }
            if (result.cookie() != null) {
                exchange.getResponseHeaders().set("Set-Cookie", cookieName + "=" + result.cookie()
                        + "; Path=/; HttpOnly; SameSite=Strict" + (expectedOrigin.startsWith("https://") ? "; Secure" : "")
                        + (result.cookie().isEmpty() ? "; Max-Age=0" : v1 ? "; Max-Age=31536000" : ""));
            }
            send(exchange, result.status(), "application/json; charset=UTF-8", json.getBytes(StandardCharsets.UTF_8));
        } catch (V17Data.ConsentChanged e) {
            error(exchange, 409, e.getMessage());
        } catch (InvalidInputException | StorageFullException e) {
            error(exchange, 400, e.getMessage());
        } catch (IllegalArgumentException e) {
            error(exchange, 400, "Check the form fields.");
        } catch (IOException | GeneralSecurityException e) {
            error(exchange, 500, "MyWords could not complete the request. Check local storage and try again.");
        }
    }

    private static void transcribe(HttpExchange exchange, String expectedOrigin, BrowserApp app, BrowserSpeech speech)
            throws IOException {
        var headers = exchange.getRequestHeaders();
        String session = cookie(exchange, v1CookieName(exchange));
        if (!expectedOrigin.equalsIgnoreCase(headers.getFirst("Origin"))) {
            error(exchange, 403, "Open MyWords from its local server.");
        } else if (!app.hasSession(session)) {
            error(exchange, 401, "Sign in to MyWords first.");
        } else if (!"gemini-fictional-v1".equals(headers.getFirst("X-MyWords-Audio-Consent"))) {
            error(exchange, 403, "Microphone sharing permission is required.");
        } else if (!app.allowsTranscription(session)) {
            error(exchange, 403, "AI sentence assistance permission is required.");
        } else {
            boolean trace = V1Trace.enabled();
            if (trace) V1Trace.start();
            try {
                var reply = speech.transcribe(headers.getFirst("Content-Type"), exchange.getRequestBody(),
                        () -> app.allowsTranscription(session));
                String json = trace ? V1Trace.attach(reply.json()) : reply.json();
                send(exchange, reply.status(), "application/json; charset=UTF-8", json.getBytes(StandardCharsets.UTF_8));
            } finally {
                if (trace) V1Trace.clear();
            }
        }
    }

    private static void synthesize(HttpExchange exchange, String expectedOrigin, BrowserApp app, BrowserTts tts)
            throws IOException {
        var headers = exchange.getRequestHeaders();
        String session = cookie(exchange, v1CookieName(exchange));
        if (!expectedOrigin.equalsIgnoreCase(headers.getFirst("Origin"))) {
            error(exchange, 403, "Open MyWords from its local server.");
        } else if (!app.hasSession(session)) {
            error(exchange, 401, "Sign in to MyWords first.");
        } else if (!"yes".equals(headers.getFirst("X-MyWords-TTS-Consent"))
                || !app.allowsVoice(session)) {
            error(exchange, 403, "Online speech permission is required.");
        } else {
            var reply = tts.synthesize(headers.getFirst("Content-Type"), exchange.getRequestBody(),
                    app.voicePreference(session), () -> app.allowsVoice(session));
            if (reply.audio() != null) send(exchange, 200, "audio/wav", reply.audio());
            else error(exchange, reply.status(), reply.message());
        }
    }

    private static String v1CookieName(HttpExchange exchange) {
        return "mywords-v1-" + exchange.getLocalAddress().getPort();
    }

    private static String cookie(HttpExchange exchange, String name) {
        String prefix = name + "=";
        String value = exchange.getRequestHeaders().getFirst("Cookie");
        if (value != null) {
            for (String part : value.split(";")) {
                String field = part.strip();
                if (field.startsWith(prefix)) return field.substring(prefix.length());
            }
        }
        return "";
    }

    private static void error(HttpExchange exchange, int status, String message) throws IOException {
        String json = "{\"error\":" + BrowserForm.quote(message) + "}";
        send(exchange, status, "application/json; charset=UTF-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int status, String type, byte[] bytes) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
