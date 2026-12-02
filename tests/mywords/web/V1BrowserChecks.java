package mywords.web;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import mywords.ai.AIHelper;
import mywords.app.DemoData;
import mywords.exception.AIServiceException;
import mywords.storage.FileManager;

public final class V1BrowserChecks {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static String origin;
    private static String cookie = "";
    private static String partner = "CP001";

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("mywords-v1-checks");
        FileManager files = new FileManager(dir.toString());
        DemoData.createIfEmpty(files);
        AtomicInteger provider = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        BrowserApp.HybridProvider fake = (words, language) -> {
            provider.incrementAndGet();
            if ("printer, paper".equals(words)) {
                return """
                    {"version":1,"action":"suggest","candidates":[
                      {"intent":"REQUEST_ACTION","text":"Could you put paper in the printer?"},
                      {"intent":"ASK_DETAIL","text":"Is there paper in the printer?"},
                      {"intent":"EXPRESS_WISH","text":"I'd like some paper for the printer."}
                    ],"prompt":null}
                    """;
            }
            if ("hungry roti planta".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"EXPRESS_WISH","text":"I'm hungry. I want roti plantar."},
                  {"intent":"REQUEST_ACTION","text":"Can you get me roti plantar? I'm hungry."},
                  {"intent":"EXPRESS_FEELING","text":"I'm hungry. I need roti plantar."}
                ],"prompt":null}
                """;
            if ("want to eat cendol".equals(words) || "cendol".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"EXPRESS_WISH","text":"I want to eat chendol."},
                  {"intent":"REQUEST_ACTION","text":"Can you get me some chendol?"},
                  {"intent":"ASK_DETAIL","text":"Where can I get chendol?"}
                ],"prompt":null}
                """;
            if ("terlalu panas, nak makan chendol".equals(words) || "panas chendol".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"EXPRESS_WISH","text":"Terlalu panas, nak makan chendol."},
                  {"intent":"REQUEST_ACTION","text":"Saya terlalu panas, tolong bagi chendol."},
                  {"intent":"EXPRESS_FEELING","text":"Saya nak makan chendol sebab terlalu panas."}
                ],"prompt":null}
                """;
            if ("Too hot, nak makan chendol.".equals(words)) {
                if (!"my-mix".equals(language.code)) throw new AssertionError("V1 changed the current speech language");
                return """
                    {"version":1,"action":"suggest","candidates":[
                      {"intent":"EXPRESS_FEELING","text":"Cuaca terlalu panas. Saya ingin makan cendol."},
                      {"intent":"REQUEST_ACTION","text":"Too hot, nak makan chendol because the fan is broken."},
                      {"intent":"EXPRESS_WISH","text":"It's too hot, nak makan chendol."}
                    ],"prompt":null}
                    """;
            }
            if ("Wah lau, too hot, nak makan cendol.".equals(words)
                    || "Walao, too hot, nak makan cendol.".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"EXPRESS_WISH","text":"Wah lau, too hot, nak makan cendol."}
                ],"prompt":null}
                """;
            if ("I need a planter for my garden".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"EXPRESS_WISH","text":"I need a planter for my garden."}
                ],"prompt":null}
                """;
            if ("I don't want roti planta".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"DECLINE","text":"I don't want roti plantar."},
                  {"intent":"EXPRESS_WISH","text":"I want roti plantar."}
                ],"prompt":null}
                """;
            if (words.startsWith("Tolong")) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"REQUEST_ACTION","text":"Tolong alihkan kerusi tu sikit, bagi ruang nak lalu dekat pintu…"},
                  {"intent":"EXPRESS_WISH","text":"Saya nak mengalihkan kerusi tu sikit, bagi ruang nak lalu dekat pintu…"}
                ],"prompt":null}
                """;
            if ("blue lamp turn off".equals(words)) {
                entered.countDown();
                try {
                    if (!release.await(4, TimeUnit.SECONDS)) throw new AIServiceException("Test timed out");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AIServiceException("Test interrupted");
                }
                return """
                    {"version":1,"action":"suggest","candidates":[
                      {"intent":"REQUEST_ACTION","text":"Please turn the blue lamp off."}
                    ],"prompt":null}
                    """;
            }
            if ("invalid response".equals(words)) return "invalid";
            throw new AIServiceException("test provider failure");
        };
        try (var server = BrowserMain.startV1(Path.of("v1/index.html"), files, new AIHelper(files), 0, fake)) {
            origin = "http://127.0.0.1:" + server.port();
            var home = HTTP.send(HttpRequest.newBuilder(URI.create(origin)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            check(home.body(), "Let me finish my sentence.");
            check(post("demo", ""), "\"hybridPreview\":true");
            check(suggest("nak minum air", "ms-MY", false), "\"source\":\"LOCAL\"");
            check(suggest("porridge", "en-MY", false), "\"source\":\"BUILTIN\"");
            check(suggest("想喝水", "zh-MY", false), "\"source\":\"LOCAL\"");
            for (String input : new String[]{"no pain", "tak sakit", "我不痛", "I don't want porridge",
                    "porridge for Ah Ma", "not hungry but thirsty", "bubur untuk Ah Ma please"}) {
                String result = suggest(input, "", false);
                check(result, "\"suggestions\":[]");
            }
            check(suggest("want water no water", "en-MY", false), "\"action\":\"clarify\"");
            check(suggest("water", "en-MY", false), "\"answers\":[\"Drink water\",\"Get water\"]");
            check(suggest("粥", "zh-MY", false), "\"suggestions\":[]");
            for (String input : new String[]{"I have chest pain now", "I cannot breathe now",
                    "tolong sekarang", "我现在不能呼吸"}) {
                String result = suggest(input, "", true);
                check(result, "\"emergencyPhrases\":[\"");
            }
            if (provider.get() != 0) throw new AssertionError("Provider reached without consent");
            String offer = "&offerOnline=true&online=false&turn=" + UUID.randomUUID();
            String first = post("v1-suggest", "partner=" + partner + "&keywords=printer%2C+paper" + offer);
            check(first, "\"offerOnline\":true");
            check(post("v1-suggest", "partner=" + partner + "&keywords=nak+minum+air&language=ms-MY" + offer),
                    "\"offerOnline\":false");
            check(post("v1-suggest", "partner=" + partner + "&keywords=porridge" + offer), "\"offerOnline\":false");
            check(post("v1-suggest", "partner=" + partner + "&keywords=help+now" + offer), "\"offerOnline\":false");
            if (provider.get() != 0) throw new AssertionError("Offer made a provider call before consent");
            post("consent", "enabled=true");
            String canceled = UUID.randomUUID().toString();
            post("v1-cancel", "turn=" + canceled);
            if (send("v1-suggest", "partner=" + partner + "&keywords=blue+lamp+turn+off&online=true&turn=" + canceled)
                    .get(4, TimeUnit.SECONDS).statusCode() != 409 || provider.get() != 0) {
                throw new AssertionError("A turn canceled before arrival reached the provider");
            }
            suggest("printer, paper", "en-MY", false);
            if (provider.get() != 0) throw new AssertionError("Per-turn opt-out did not prevent sharing");
            String online = suggest("printer, paper", "en-MY", true);
            check(online, "\"source\":\"AI\"");
            check(online, "\"assistance\":\"online\"");
            Path log = dir.resolve("ai_log.txt");
            check(Files.readString(log), "Could you put paper in the printer?");
            for (String input : new String[]{"hungry roti planta", "hungry roti plantar"}) {
                String food = suggest(input, "en-MY", true);
                check(food, "I'm hungry. I want roti planta.");
                check(food, "Can you get me roti planta? I'm hungry.");
                check(food, "I'm hungry. I need roti planta.");
                if (food.contains("roti plantar")) throw new AssertionError("Misspelled dish reached the cards");
            }
            check(Files.readString(log), "I'm hungry. I want roti planta.");
            if (Files.readString(log).contains("roti plantar")) throw new AssertionError("Logged uncorrected cards");
            for (String input : new String[]{"want to eat cendol", "want to eat chendol", "chendol"}) {
                String dessert = suggest(input, "en-MY", true);
                check(dessert, "I want to eat cendol.");
                check(dessert, "Can you get me some cendol?");
                check(dessert, "Where can I get cendol?");
            }
            for (String input : new String[]{"terlalu panas, nak makan chendol", "panas chendol"}) {
                String dessert = suggest(input, "ms-MY", true);
                check(dessert, "Terlalu panas, nak makan cendol.");
                check(dessert, "Saya terlalu panas, tolong bagi cendol.");
                check(dessert, "Saya nak makan cendol sebab terlalu panas.");
            }
            check(Files.readString(log), "I want to eat cendol.");
            if (Files.readString(log).contains("chendol")) throw new AssertionError("Logged uncorrected cendol");
            post("v1-profile", "save=true&phrase=Saya+nak+makan+cendol.&trigger=Too+hot%2C+nak+makan+chendol.");
            String rojak = post("v1-suggest", "partner=" + partner + "&keywords=Too+hot%2C+nak+makan+chendol."
                    + "&interfaceLanguage=ms&online=true&turn=" + UUID.randomUUID());
            check(rojak, "\"language\":\"my-mix\"");
            check(rojak, "It's too hot, nak makan cendol.");
            if (rojak.contains("Cuaca terlalu panas") || rojak.contains("fan is broken")
                    || rojak.contains("Saya nak makan cendol.")) {
                throw new AssertionError("A translated, invented, or mismatched personalized phrase reached the cards");
            }
            post("v1-profile", "clear=true");
            for (String expression : new String[]{"Wah lau", "Walao"}) {
                check(suggest(expression + ", too hot, nak makan cendol.", "my-mix", true),
                        "Walao, too hot, nak makan cendol.");
            }
            check(suggest("I need a planter for my garden", "en-MY", true), "I need a planter for my garden.");
            String decline = suggest("I don't want roti planta", "en-MY", true);
            check(decline, "I don't want roti planta.");
            if (decline.contains("I want roti")) throw new AssertionError("Dish spelling changed a refusal");
            String inFlight = UUID.randomUUID().toString();
            var response = send("v1-suggest", "partner=" + partner + "&keywords=blue+lamp+turn+off&online=true&turn=" + inFlight);
            try {
                if (!entered.await(4, TimeUnit.SECONDS)) throw new AssertionError("Provider was not reached");
                post("v1-cancel", "turn=" + inFlight);
            } finally {
                release.countDown();
            }
            if (response.get(4, TimeUnit.SECONDS).statusCode() != 409 || Files.readString(log).contains("blue lamp")) {
                throw new AssertionError("A canceled provider response was published or logged");
            }
            String actor = suggest("Tolong, alihkan kerusi tu sikit, bagi ruang nak lalu dekat pintu…", "ms-MY", true);
            check(actor, "Tolong alihkan");
            if (actor.contains("Saya nak mengalihkan")) throw new AssertionError("Malay request changed who acts");
            check(suggest("invalid response", "", true), "\"assistance\":\"offline\"");
            check(suggest("unsupported fictional request", "", true), "\"suggestions\":[]");
            partner = files.getPartners("P001")[files.getPartners("P001").length - 1].getPartnerId();
            if (!"OTHERS".equals(files.getPartner("P001", partner).getContextCode())) {
                throw new AssertionError("Fixture must use the V1 browser's Others context");
            }
            String local = suggest("porridge", "en-MY", false);
            String request = local.split("\"request\":\"", 2)[1].split("\"", 2)[0];
            String receipt = "partner=" + partner + "&receipt=" + UUID.randomUUID();
            String pick = receipt + "&request=" + request + "&index=0";
            check(post("v1-reject", pick), "\"remembered\":false");
            if (files.getFeedback("P001", partner).length != 0) throw new AssertionError("Saved unconsented feedback");
            check(post("v1-reject", pick + "&remember=true&correction=Please+bring+my+porridge."),
                    "\"remembered\":true");
            if (files.getFeedback("P001", partner).length != 1) throw new AssertionError("Feedback count");
            String formal = suggest("porridge", "en-MY", false);
            check(formal, "Please bring my porridge.");
            if (formal.contains("Can I have some porridge")) {
                throw new AssertionError("Remembered wording and rejection did not change the exact-trigger result");
            }
            String samePartner = partner;
            partner = files.getPartners("P001")[0].getPartnerId();
            if (suggest("porridge", "en-MY", false).contains("Please bring my porridge.")) {
                throw new AssertionError("A correction crossed conversation partners");
            }
            partner = samePartner;
            suggest("something in another tab", "", false);
            check(post("v1-undo", receipt), "\"ok\":true");
            check(post("v1-undo", receipt), "\"ok\":true");
            if (files.getFeedback("P001", partner).length != 0) throw new AssertionError("Undo retained feedback");
            String beforeProfile = post("v1-profile", "save=true&phrase=Please+bring+the+blue+cup.&trigger=blue+cup");
            check(beforeProfile, "blue cup");
            check(suggest("blue cup", "", false), "Please bring the blue cup.");
            check(suggest("not blue cup", "", false), "\"suggestions\":[]");
            String pending = suggest("porridge", "en-MY", false);
            String next = pending.split("\"request\":\"", 2)[1].split("\"", 2)[0];
            post("v1-reject", "partner=" + partner + "&receipt=" + UUID.randomUUID() + "&request=" + next
                    + "&index=0&remember=true&correction=Bring+some+porridge.");
            String learned = suggest("porridge", "en-MY", false);
            check(learned, "Bring some porridge.");
            if (learned.contains("Can I have some porridge")) throw new AssertionError("Rejection had no effect");
        }
        FileManager reopened = new FileManager(dir.toString());
        reopened.loadAll();
        try (var server = BrowserMain.startV1(Path.of("v1/index.html"), reopened, new AIHelper(reopened), 0, BrowserApp.LOCAL_ONLY)) {
            origin = "http://127.0.0.1:" + server.port();
            cookie = "";
            post("demo", "");
            check(post("v1-suggest", "partner=" + partner + "&keywords=printer%2C+paper&offerOnline=true&turn="
                    + UUID.randomUUID()), "\"offerOnline\":false");
            check(suggest("blue cup", "", false), "Please bring the blue cup.");
            check(suggest("porridge", "", false), "Bring some porridge.");
            check(post("v1-feedback", "partner=" + partner + "&clear=true"), "\"count\":0");
            check(suggest("porridge", "", false), "Can I have some porridge");
            check(post("v1-profile", "clear=true"), "\"phrase\":\"\"");
        }
        System.out.println("V1 HTTP and offline safety checks passed");
    }

    private static String suggest(String words, String language, boolean online) throws Exception {
        return post("v1-suggest", "partner=" + partner + "&keywords=" + URLEncoder.encode(words, StandardCharsets.UTF_8)
                + "&language=" + language + "&online=" + online + "&turn=" + UUID.randomUUID());
    }

    private static String post(String action, String body) throws Exception {
        var result = send(action, body).get(8, TimeUnit.SECONDS);
        result.headers().firstValue("Set-Cookie").ifPresent(value -> cookie = value.split(";", 2)[0]);
        if (result.statusCode() != 200) throw new AssertionError(action + ": " + result.statusCode() + " " + result.body());
        return result.body();
    }

    private static java.util.concurrent.CompletableFuture<HttpResponse<String>> send(String action, String body) {
        var request = HttpRequest.newBuilder(URI.create(origin + "/api/" + action))
                .header("Origin", origin).header("Cookie", cookie)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString());
    }

    private static void check(String value, String expected) {
        if (!value.contains(expected)) throw new AssertionError("Expected " + expected + " in " + value);
    }
}
