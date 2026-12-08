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
import java.util.concurrent.atomic.AtomicReference;
import mywords.ai.AIHelper;
import mywords.ai.GenerationRequest;
import mywords.app.DemoData;
import mywords.exception.AIServiceException;
import mywords.model.ConversationPartner;
import mywords.model.Feedback;
import mywords.model.Phrase;
import mywords.storage.FileManager;

public final class V1BrowserChecks {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static String origin;
    private static String cookie = "";
    private static String partner;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("mywords-v1-checks");
        int demoPort;
        FileManager files = new FileManager(dir.toString());
        DemoData.createIfEmpty(files);
        AtomicInteger provider = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch logoutEntered = new CountDownLatch(1);
        CountDownLatch logoutRelease = new CountDownLatch(1);
        AtomicReference<GenerationRequest> sentMemoryRequest = new AtomicReference<>();
        BrowserApp.HybridProvider baseFake = (words, language) -> {
            provider.incrementAndGet();
            if ("Kepala sakit.".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"REQUEST_ACTION","text":"Saya perlu bantuan kecemasan sekarang."},
                  {"intent":"EXPRESS_FEELING","text":"Kepala saya sakit."}
                ],"prompt":null}
                """;
            if ("我有一点头晕。".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"REQUEST_ACTION","text":"我需要紧急医疗援助。"},
                  {"intent":"EXPRESS_FEELING","text":"我觉得有一点头晕。"}
                ],"prompt":null}
                """;
            if ("I cannot breathe now".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"ASK_DETAIL","text":"No chest pain now."},
                  {"intent":"EXPRESS_FEELING","text":"I cannot breathe now."}
                ],"prompt":null}
                """;
            if ("No chest pain.".equals(words)) return """
                {"version":1,"action":"suggest","candidates":[
                  {"intent":"ASK_DETAIL","text":"I have chest pain."},
                  {"intent":"EXPRESS_FEELING","text":"No chest pain."}
                ],"prompt":null}
                """;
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
            if ("blue lamp turn off".equals(words) || "green lamp turn off".equals(words)) {
                boolean duringLogout = words.startsWith("green");
                (duringLogout ? logoutEntered : entered).countDown();
                try {
                    if (!(duringLogout ? logoutRelease : release).await(4, TimeUnit.SECONDS)) {
                        throw new AIServiceException("Test timed out");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AIServiceException("Test interrupted");
                }
                return """
                    {"version":1,"action":"suggest","candidates":[
                      {"intent":"REQUEST_ACTION","text":"Please turn the blue lamp off."}
                    ],"prompt":null}
                    """.replace("blue", duringLogout ? "green" : "blue");
            }
            if ("invalid response".equals(words)) return "invalid";
            throw new AIServiceException("test provider failure");
        };
        BrowserApp.HybridProvider fake = new BrowserApp.HybridProvider() {
            @Override
            public String ask(String words, mywords.hybrid.Language language) throws AIServiceException {
                return baseFake.ask(words, language);
            }

            @Override
            public String ask(GenerationRequest request, mywords.hybrid.Language language)
                    throws AIServiceException {
                sentMemoryRequest.set(request);
                return baseFake.ask(request.getKeywords(), language);
            }
        };
        String guestProfile;
        String rojakProfile;
        String fixtureCookie;
        String rojakCookie;
        String rojakPartner;
        try (var server = BrowserMain.startV1(Path.of("v1/index.html"), files, new AIHelper(files), 0, BrowserApp.LOCAL_ONLY)) {
            demoPort = server.port();
            origin = "http://127.0.0.1:" + demoPort;
            partner = otherPartner(post("demo", ""));
            fixtureCookie = cookie;
            var profiles = files.getProfiles();
            guestProfile = profiles[profiles.length - 1].getProfileId();
            cookie = "";
            rojakPartner = otherPartner(post("demo", ""));
            rojakCookie = cookie;
            profiles = files.getProfiles();
            rojakProfile = profiles[profiles.length - 1].getProfileId();
        }
        BrowserRecords fixtures = new BrowserRecords(files);
        fixtures.remove("V1_GUEST", guestProfile, guestProfile);
        fixtures.put("V1_GUEST", guestProfile, BrowserRecords.demoKey(fixtureCookie.substring(fixtureCookie.indexOf('=') + 1)));
        fixtures.put("V1_PROFILE", guestProfile, guestProfile, "Fictional private guest marker", "", "",
                "Please bring the blue cup.", "", "blue cup");
        fixtures.put("V1_PROFILE", rojakProfile, rojakProfile, "", "", "",
                "Saya nak makan cendol.", "", "Too hot, nak makan chendol.");

        cookie = fixtureCookie;
        try (var server = BrowserMain.startVerifiedV1(Path.of("v1/index.html"), files, new AIHelper(files), demoPort, fake,
                (words, eligible) -> {
                    boolean[] pass = new boolean[eligible.length];
                    for (int i = 0; i < eligible.length; i++) pass[i] = eligible[i] != null;
                    return pass;
                })) {
            origin = "http://127.0.0.1:" + server.port();
            var home = HTTP.send(HttpRequest.newBuilder(URI.create(origin)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            check(home.body(), "<title>MyWords</title>");
            var copy = HTTP.send(HttpRequest.newBuilder(URI.create(origin + "/copy.js")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            check(copy.body(), "Let me finish my sentence.");
            check(copy.body(), "Your words matter.");
            check(post("demo", ""), "\"hybridPreview\":true");
            String activeGuest = cookie;
            check(post("logout", ""), "\"user\":null");
            String pausedGuest = cookie;
            if (pausedGuest.equals(activeGuest)) throw new AssertionError("Logout did not rotate the active token");
            check(post("session", ""), "\"user\":null");
            cookie = activeGuest;
            check(post("session", ""), "\"user\":null");
            cookie = pausedGuest;
            check(post("demo", ""), "\"id\":\"" + partner + "\"");
            if (cookie.equals(pausedGuest)) throw new AssertionError("Resuming did not rotate the paused token");
            String firstGuest = cookie;
            var legacyDetails = post("v1-profile", "");
            check(legacyDetails, "\"hasSavedDetails\":true");
            if (legacyDetails.contains("Fictional private guest marker")) throw new AssertionError("Editor data is still exposed");
            if (send("v1-profile", "save=true&name=Unwanted+edit").get().statusCode() == 200) {
                throw new AssertionError("Optional details can still be edited");
            }
            cookie = "";
            String secondGuest = post("demo", "");
            check(secondGuest, "\"aiSharing\":false");
            check(post("v1-profile", ""), "\"hasSavedDetails\":false");
            if (send("v1-feedback", "partner=" + partner).get().statusCode() == 200) {
                throw new AssertionError("Another browser accessed the first guest's feedback");
            }
            cookie = firstGuest;
            check(suggest("nak minum air", "ms-MY", false), "\"source\":\"LOCAL\"");
            check(suggest("porridge", "en-MY", false), "\"source\":\"BUILTIN\"");
            check(suggest("想喝水", "zh-MY", false), "\"source\":\"LOCAL\"");
            for (String input : new String[]{"hungry 要吃 nasi lemak", "Hungry, 要吃 nasi lemak!", "hungry要吃nasi lemak"}) {
                String meal = suggest(input, "", false);
                check(meal, "\"language\":\"my-mix\"");
                check(meal, "\"source\":\"LOCAL\"");
                check(meal, "I'm hungry, 要吃 nasi lemak.");
            }
            for (String input : new String[]{"no pain", "tak sakit", "我不痛", "I don't want porridge",
                    "porridge for Ah Ma", "not hungry but thirsty", "bubur untuk Ah Ma please"}) {
                String result = suggest(input, "", false);
                check(result, "\"suggestions\":[]");
            }
            check(suggest("want water no water", "en-MY", false), "\"action\":\"clarify\"");
            check(suggest("water", "en-MY", false), "\"answers\":[\"Drink water\",\"Get water\"]");
            check(suggest("粥", "zh-MY", false), "\"suggestions\":[]");
            for (String input : new String[]{"I have chest pain now", "I cannot breathe now",
                    "tolong sekarang", "我现在不能呼吸", "Kepala sakit.", "我有一点头晕。"}) {
                ordinaryCommunication(suggest(input, "", true));
            }
            check(suggest("tolong sekarang", "", false), "\"text\":\"tolong sekarang\"");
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

            ConversationPartner activePartner = files.getPartner(guestProfile, partner);
            String activeContext = activePartner.getContextCode();
            long fixtureTime = System.currentTimeMillis() + 5000L;
            Phrase allowedPhrase = new Phrase(files.nextId("PH"), guestProfile, partner, activeContext,
                    "printer paper", "Could you put the paper in the printer, please?", true, fixtureTime);
            files.savePhrase(allowedPhrase);
            Phrase privatePhrase = new Phrase(files.nextId("PH"), guestProfile, partner, activeContext,
                    "printer paper", "Do not send this private phrase.", false, fixtureTime + 1L);
            files.savePhrase(privatePhrase);

            ConversationPartner otherPartner = new ConversationPartner(files.nextId("CP"), guestProfile,
                    activeContext, "Another fictional listener", "");
            files.savePartner(otherPartner);
            files.savePhrase(new Phrase(files.nextId("PH"), guestProfile, otherPartner.getPartnerId(),
                    activeContext, "printer paper", "Phrase belonging to another partner.", true, 700L));
            ConversationPartner otherProfilePartner = files.getPartner(rojakProfile, rojakPartner);
            files.savePhrase(new Phrase(files.nextId("PH"), rojakProfile, rojakPartner,
                    otherProfilePartner.getContextCode(), "printer paper",
                    "Phrase belonging to another profile.", true, fixtureTime + 2L));

            Feedback allowedFeedback = new Feedback(files.nextId("FB"), guestProfile, partner, activeContext,
                    "printer paper", "Could you put paper in the printer?", "APPROVE", "NONE", "", true, fixtureTime + 3L);
            files.recordDecision(allowedFeedback, null);
            Feedback privateFeedback = new Feedback(files.nextId("FB"), guestProfile, partner, activeContext,
                    "printer paper", "Private feedback example.", "APPROVE", "NONE", "", false, fixtureTime + 4L);
            files.recordDecision(privateFeedback, null);
            files.recordDecision(new Feedback(files.nextId("FB"), guestProfile, otherPartner.getPartnerId(),
                    activeContext, "printer paper", "Other partner feedback.", "APPROVE", "NONE", "", true, fixtureTime + 5L), null);
            files.recordDecision(new Feedback(files.nextId("FB"), rojakProfile, rojakPartner,
                    otherProfilePartner.getContextCode(), "printer paper", "Other profile feedback.",
                    "APPROVE", "NONE", "", true, fixtureTime + 6L), null);

            String headache = ordinaryCommunication(suggest("Kepala sakit.", "ms-MY", true));
            check(headache, "\"text\":\"Kepala saya sakit.\"");
            String dizzy = ordinaryCommunication(suggest("我有一点头晕。", "zh-MY", true));
            check(dizzy, "\"text\":\"我觉得有一点头晕。\"");
            String breathing = ordinaryCommunication(suggest("I cannot breathe now", "en-MY", true));
            check(breathing, "\"text\":\"I cannot breathe now.\"");
            if (breathing.contains("No chest pain")) throw new AssertionError("Dropped the reported breathing difficulty");
            String negated = ordinaryCommunication(suggest("No chest pain.", "en-MY", true));
            check(negated, "\"text\":\"No chest pain.\"");
            if (negated.contains("I have chest pain")) throw new AssertionError("Reversed the stated negation");
            String online = suggest("printer, paper", "en-MY", true);
            check(online, "\"source\":\"AI\"");
            check(online, "\"assistance\":\"online\"");
            GenerationRequest captured = sentMemoryRequest.get();
            if (captured == null || !guestProfile.equals(captured.getProfileId())
                    || !partner.equals(captured.getPartnerId())) {
                throw new AssertionError("V1 did not send a memory snapshot for the active profile and partner");
            }
            Phrase[] selectedPhrases = captured.getAllowedPhrases();
            boolean foundAllowedPhrase = false;
            for (Phrase item : selectedPhrases) {
                if (!guestProfile.equals(item.getProfileId()) || !partner.equals(item.getPartnerId())
                        || !activeContext.equals(item.getContextCode()) || !item.isAllowAIReuse()
                        || "Do not send this private phrase.".equals(item.getConfirmedText())
                        || "Phrase belonging to another partner.".equals(item.getConfirmedText())
                        || "Phrase belonging to another profile.".equals(item.getConfirmedText())) {
                    throw new AssertionError("V1 sent a private or cross-scope phrase to the provider");
                }
                if (allowedPhrase.getPhraseId().equals(item.getPhraseId())) foundAllowedPhrase = true;
            }
            if (!foundAllowedPhrase) {
                throw new AssertionError("V1 did not select the relevant, reusable phrase");
            }
            Feedback[] selectedFeedback = captured.getAllowedFeedback();
            boolean foundAllowedFeedback = false;
            for (Feedback item : selectedFeedback) {
                if (!guestProfile.equals(item.getProfileId()) || !partner.equals(item.getPartnerId())
                        || !activeContext.equals(item.getContextCode()) || !item.isAllowAIReuse()
                        || "Private feedback example.".equals(item.getCandidateText())
                        || "Other partner feedback.".equals(item.getCandidateText())
                        || "Other profile feedback.".equals(item.getCandidateText())) {
                    throw new AssertionError("V1 sent unconsented or cross-scope feedback to the provider");
                }
                if (allowedFeedback.getFeedbackId().equals(item.getFeedbackId())) foundAllowedFeedback = true;
            }
            if (!foundAllowedFeedback) {
                throw new AssertionError("V1 did not select the relevant, reusable feedback");
            }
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
            for (String ui : new String[]{"en", "ms", "zh"}) {
                check(suggestWithInterface("saya nak air cold", "", ui), "\"language\":\"my-mix\"");
                check(suggestWithInterface("project agenda", "", ui), "\"language\":\"en-MY\"");
                check(suggestWithInterface("bubur", "", ui), "Boleh beri saya bubur?");
                check(suggestWithInterface("porridge", "", ui), "Can I have some porridge");
                check(suggestWithInterface("lapan roti", "", ui), "\"language\":\"ms-MY\"");
                check(suggestWithInterface("我今天很累", "", ui), "\"language\":\"zh-MY\"");
            }
            check(suggestWithInterface("project agenda", "zh-MY", "en"), "\"language\":\"zh-MY\"");
            check(suggestWithInterface("saya nak air cold", "ms-MY", "zh"), "\"language\":\"ms-MY\"");
            String currentGuest = cookie;
            cookie = rojakCookie;
            post("consent", "enabled=true");
            String rojak = post("v1-suggest", "partner=" + rojakPartner + "&keywords=Too+hot%2C+nak+makan+chendol."
                    + "&interfaceLanguage=ms&online=true&turn=" + UUID.randomUUID());
            check(rojak, "\"language\":\"my-mix\"");
            check(rojak, "It's too hot, nak makan cendol.");
            if (rojak.contains("Cuaca terlalu panas") || rojak.contains("fan is broken")
                    || rojak.contains("Saya nak makan cendol.")) {
                throw new AssertionError("A translated, invented, or mismatched personalized phrase reached the cards");
            }
            cookie = currentGuest;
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
            var logoutResponse = send("v1-suggest", "partner=" + partner
                    + "&keywords=green+lamp+turn+off&online=true&turn=" + UUID.randomUUID());
            try {
                if (!logoutEntered.await(4, TimeUnit.SECONDS)) throw new AssertionError("Provider was not reached before logout");
                check(post("logout", ""), "\"user\":null");
                check(post("session", ""), "\"user\":null");
                check(post("demo", ""), "\"aiSharing\":true");
            } finally {
                logoutRelease.countDown();
            }
            if (logoutResponse.get(4, TimeUnit.SECONDS).statusCode() != 409 || Files.readString(log).contains("green lamp")) {
                throw new AssertionError("A provider reply from the ended session was published or logged");
            }
            String actor = suggest("Tolong, alihkan kerusi tu sikit, bagi ruang nak lalu dekat pintu…", "ms-MY", true);
            check(actor, "Tolong alihkan");
            if (actor.contains("Saya nak mengalihkan")) throw new AssertionError("Malay request changed who acts");
            check(suggest("invalid response", "", true), "\"assistance\":\"offline\"");
            check(suggest("unsupported fictional request", "", true), "\"suggestions\":[]");
            if (!"OTHERS".equals(files.getPartner(guestProfile, partner).getContextCode())) {
                throw new AssertionError("Fixture must use the V1 browser's Others context");
            }
            String local = suggest("porridge", "en-MY", false);
            String request = local.split("\"request\":\"", 2)[1].split("\"", 2)[0];
            String receipt = "partner=" + partner + "&receipt=" + UUID.randomUUID();
            String pick = receipt + "&request=" + request + "&index=0";
            int feedbackBeforeReject = files.getFeedback(guestProfile, partner).length;
            check(post("v1-reject", pick), "\"remembered\":false");
            if (files.getFeedback(guestProfile, partner).length != feedbackBeforeReject) {
                throw new AssertionError("Saved unconsented feedback");
            }
            check(post("v1-reject", pick + "&remember=true&correction=Please+bring+my+porridge."),
                    "\"remembered\":true");
            if (files.getFeedback(guestProfile, partner).length != feedbackBeforeReject + 1) {
                throw new AssertionError("Feedback count");
            }
            String formal = suggest("porridge", "en-MY", false);
            check(formal, "Please bring my porridge.");
            if (formal.contains("Can I have some porridge")) {
                throw new AssertionError("Remembered wording and rejection did not change the exact-trigger result");
            }
            String samePartner = partner;
            partner = files.getPartners(guestProfile)[0].getPartnerId();
            if (suggest("porridge", "en-MY", false).contains("Please bring my porridge.")) {
                throw new AssertionError("A correction crossed conversation partners");
            }
            partner = samePartner;
            suggest("something in another tab", "", false);
            check(post("v1-undo", receipt), "\"ok\":true");
            check(post("v1-undo", receipt), "\"ok\":true");
            if (files.getFeedback(guestProfile, partner).length != feedbackBeforeReject) {
                throw new AssertionError("Undo retained feedback");
            }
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
        try (var server = BrowserMain.startV1(Path.of("v1/index.html"), reopened, new AIHelper(reopened), demoPort, BrowserApp.LOCAL_ONLY)) {
            origin = "http://127.0.0.1:" + server.port();
            check(post("session", ""), "\"hybridPreview\":true");
            check(post("v1-suggest", "partner=" + partner + "&keywords=printer%2C+paper&offerOnline=true&turn="
                    + UUID.randomUUID()), "\"offerOnline\":false");
            check(suggest("blue cup", "", false), "Please bring the blue cup.");
            check(suggest("porridge", "", false), "Bring some porridge.");
            check(post("v1-feedback", "partner=" + partner + "&clear=true"), "\"count\":0");
            check(suggest("porridge", "", false), "Can I have some porridge");
            check(post("v1-profile", "clear=true"), "\"hasSavedDetails\":false");
            if (suggest("blue cup", "", false).contains("Please bring the blue cup.")) {
                throw new AssertionError("Cleared legacy details still affect suggestions");
            }
        }
        System.out.println("V1 HTTP and offline safety checks passed");
    }

    private static String otherPartner(String guest) {
        var member = java.util.regex.Pattern.compile("\"Others\":\\[\\{\"id\":\"([^\"]+)\"").matcher(guest);
        if (!member.find()) throw new AssertionError("Demo conversation is missing");
        return member.group(1);
    }

    private static String ordinaryCommunication(String reply) {
        check(reply, "\"emergencyPhrases\":[]");
        if (reply.contains("\"action\":\"urgent\"") || reply.contains("\"action\":\"check\"")
                || reply.contains("bantuan kecemasan") || reply.contains("紧急医疗援助")) {
            throw new AssertionError("V1 escalated the user's wording: " + reply);
        }
        return reply;
    }

    private static String suggestWithInterface(String words, String language, String ui) throws Exception {
        return post("v1-suggest", "partner=" + partner + "&keywords=" + URLEncoder.encode(words, StandardCharsets.UTF_8)
                + "&language=" + language + "&interfaceLanguage=" + ui + "&online=false&turn=" + UUID.randomUUID());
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
