package mywords.web;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import mywords.ai.AIHelper;
import mywords.app.DemoData;
import mywords.storage.FileManager;

public class BrowserChecks {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String INVITE =
            "{\"intent\":\"INVITE\",\"text\":\"Jom yumcha with Ah Ma tomorrow?\"}";
    private static final String CHECK_PLAN =
            "{\"intent\":\"CHECK_PLAN\",\"text\":\"Are we having yumcha with Ah Ma tomorrow?\"}";
    private static final String WISH =
            "{\"intent\":\"EXPRESS_WISH\",\"text\":\"I feel like yumcha with Ah Ma tomorrow.\"}";
    private static final String DUPLICATE =
            "{\"intent\":\"INVITE\",\"text\":\"How about yumcha with Ah Ma tomorrow?\"}";
    private static String origin;
    private static String cookie = "";

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("mywords-browser-checks");
        FileManager files = new FileManager(directory.toString());
        DemoData.createIfEmpty(files);
        AIHelper mock = new AIHelper(files) {
            @Override public String ask(String prompt) {
                if (prompt.contains("short check")) {
                    return reply(INVITE, CHECK_PLAN);
                }
                if (prompt.contains("duplicate check")) {
                    return reply(INVITE, DUPLICATE, WISH);
                }
                if (prompt.contains("empty check")) {
                    return reply();
                }
                return reply(INVITE, CHECK_PLAN, WISH);
            }
        };
        try (BrowserMain server = BrowserMain.start(Path.of("MyWords.html"), files, mock, 0)) {
            origin = "http://127.0.0.1:" + server.port();
            require(call("demo", "").contains("Ah Ma"), "demo includes the Java conversation partners");
            String offline = call("suggest", "partner=CP001&keywords=kopi");
            require(offline.contains("\"source\":\"SAVED\"") && !Files.exists(directory.resolve("ai_log.txt")),
                    "sharing starts off and uses saved phrases without logging AI");
            call("consent", "enabled=true");
            String online = call("suggest", "partner=CP001&keywords=Ah+Ma+yumcha+tomorrow");
            require(online.contains("Jom yumcha with Ah Ma tomorrow?")
                    && online.contains("Are we having yumcha with Ah Ma tomorrow?")
                    && online.contains("I feel like yumcha with Ah Ma tomorrow."),
                    "the browser receives three distinct labeled meanings");
            Path log = directory.resolve("ai_log.txt");
            require(Files.readAllLines(log).size() == 4, "three AI results were written to the log");
            // D11: one to three AI sentences are accepted; the same intent may repeat with new wording.
            String shortReply = call("suggest", "partner=CP001&keywords=kopi+short+check");
            require(shortReply.split("\"source\":\"AI\"", -1).length - 1 == 2, "a two-sentence AI reply is shown as two choices");
            require(Files.readAllLines(log).size() == 6, "both shown AI sentences were logged");
            String sameIntent = call("suggest", "partner=CP001&keywords=kopi+duplicate+check");
            require(sameIntent.contains("How about yumcha with Ah Ma tomorrow?"), "a second wording of the same intent is allowed");
            require(Files.readAllLines(log).size() == 9, "three more AI rows were logged");
            // D11 offline layers: an empty AI reply falls back to saved, built-in and the keywords themselves.
            String empty = call("suggest", "partner=CP001&keywords=kopi+empty+check");
            require(empty.contains("Add more keywords or try again.") && empty.contains("\"source\":\"SAVED\"")
                    && empty.contains("\"source\":\"BUILTIN\"") && empty.contains("\"source\":\"KEYWORDS\"")
                    && empty.contains("Kopi empty check.") && !empty.contains("\"source\":\"AI\""),
                    "an empty AI reply offers saved, ready-made and own-words sentences");
            require(Files.readAllLines(log).size() == 9, "an empty reply writes no AI log rows");
            // Redesign (28 Nov): a rejected suggestion stays rejected, the other two can still be chosen once.
            String fresh = call("suggest", "partner=CP001&keywords=Ah+Ma+yumcha+tomorrow");
            String req = fresh.substring(fresh.indexOf("\"request\":\"") + 11);
            req = req.substring(0, req.indexOf('"'));
            call("decision", "request=" + req + "&index=0&decision=REJECT&reason=WRONG_TONE&saveFeedback=false");
            call("decision", "request=" + req + "&index=2&decision=REJECT&reason=UNNATURAL&saveFeedback=true"); // D11 reason is accepted and saved
            expectFailure("decision", "request=" + req + "&index=0&decision=REJECT&reason=WRONG_TONE", 400);
            call("decision", "request=" + req + "&index=1&decision=APPROVE&savePhrase=false&saveFeedback=false");
            expectFailure("decision", "request=" + req + "&index=2&decision=APPROVE", 400); // already rejected / request finished
            require(Files.readAllLines(log).size() == 12, "the second request logged its three replies");
            require(BrowserMain.localHost("localhost:" + server.port(), server.port()) != null
                    && BrowserMain.localHost("127.0.0.1:" + server.port(), server.port()) != null
                    && BrowserMain.localHost("evil.example:" + server.port(), server.port()) == null
                    && "mywords.up.railway.app".equals(BrowserMain.publicHost("MyWords.up.railway.app"))
                    && BrowserMain.publicHost("evil.example/x") == null && BrowserMain.publicHost("") == null,
                    "only this computer's own host names are accepted");
            require(call("phrases", "partner=CP001").contains("\"createdAt\":"), "phrases include their saved time");
            // D12: personal dictionary, usage numbers and forgetting.
            String withWord = call("word-add", "term=Boboi&meaning=my+youngest+son");
            require(withWord.contains("\"term\":\"Boboi\"") && withWord.contains("my youngest son"), "a personal word is saved");
            String stats = call("stats", "");
            require(stats.contains("\"used\":") && stats.contains("\"WRONG_TONE\":1") && stats.contains("\"UNNATURAL\":1") && stats.contains("\"words\":1"),
                    "usage numbers count decisions and reasons without storing any words");
            require(!stats.toLowerCase().contains("yumcha") && !stats.contains("Boboi"), "the numbers contain no sentences or words");
            String forgotten = call("forget-learning", "");
            require(forgotten.contains("\"words\":[]") && call("phrases", "partner=CP001").contains("\"phrases\":[]")
                    && call("stats", "").contains("\"requests\":0"), "forget-learning deletes saved sentences, words and numbers");
            require(forgotten.contains("Ah Ma"), "people are kept when learning data is deleted");
            expectFailure("word-add", "term=&meaning=x", 400);
            call("profile", "style=Formal+English&tone=Polite&gender=Female&language=en&theme=dark&font=large");
            call("need-add", "topic=Others&label=Pasar+malam");
            call("manual", "partner=CP001&keywords=pasar+malam&text=Can+we+go+to+pasar+malam%3F&reuse=false");
            require(call("phrases", "partner=CP001").contains("Can we go to pasar malam?"), "shows Java saved phrases");
            call("logout", "");
            require(call("session", "").contains("\"user\":null"), "logout removes the active session");
            expectFailure("signup", "email=fictional%40example.test&password=fictional-test-password&name=Fictional+Speaker&gender=Female", 400); // no privacy agreement
            String signup = call("signup", "email=fictional%40example.test&password=fictional-test-password&name=Fictional+Speaker&gender=Female&agree=yes");
            require(signup.contains("Fictional Speaker") && !signup.contains("fictional-test-password"),
                    "signup returns a Java profile without exposing passwords");
            require(!Files.readString(directory.resolve("browser.txt")).contains("fictional-test-password"),
                    "password is hashed on disk");
            expectFailure("phrases", "partner=CP001", 400);
            call("partner-add", "category=Others&name=Fictional+Helper&role=Helper&tone=Warm");
            require(call("session", "").contains("Fictional Helper"), "the fourth Role D category has Java partners");
            call("logout", "");
        }
        FileManager reloaded = new FileManager(directory.toString());
        reloaded.loadAll();
        try (BrowserMain server = BrowserMain.start(Path.of("MyWords.html"), reloaded, mock, 0)) {
            origin = "http://127.0.0.1:" + server.port();
            String user = call("demo", "");
            require(user.contains("Formal English") && user.contains("Pasar malam"), "preferences and saved needs reload");
            require(call("phrases", "partner=CP001").contains("Can we go to pasar malam?"), "phrase reloads");
            call("logout", "");
            expectFailure("login", "email=fictional%40example.test&password=wrong-password", 400);
            require(call("login", "email=fictional%40example.test&password=fictional-test-password").contains("Fictional Helper"),
                    "credentials and their partners reload together");
        }
        System.out.println("MyWords browser integration checks passed.");
    }

    private static String reply(String... options) {
        String content = ("[" + String.join(",", options) + "]").replace("\\", "\\\\").replace("\"", "\\\"");
        return "{\"choices\":[{\"message\":{\"content\":\"" + content + "\"}}]}";
    }

    private static String call(String action, String body) throws Exception {
        return request(action, body, 200);
    }

    private static void expectFailure(String action, String body, int status) throws Exception {
        request(action, body, status);
    }

    private static String request(String action, String body, int status) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(origin + "/api/" + action))
                .header("Origin", origin)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (!cookie.isEmpty()) request.header("Cookie", cookie);
        HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != status) throw new AssertionError(action + " returned HTTP " + response.statusCode());
        String setCookie = response.headers().firstValue("Set-Cookie").orElse("");
        if (!setCookie.isEmpty()) cookie = setCookie.split(";", 2)[0];
        return response.body();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
