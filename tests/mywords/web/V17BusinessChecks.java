package mywords.web;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import mywords.app.DemoData;
import mywords.exception.InvalidInputException;
import mywords.model.Suggestion;
import mywords.storage.FileManager;

/** Exercise managed dispatch and the same choice-state rules used after an online result. */
public final class V17BusinessChecks {
    public static void main(String[] args) throws Exception {
        FileManager files = new FileManager(Files.createTempDirectory("mywords-v17-rules-").toString());
        DemoData.createIfEmpty(files);
        BrowserApp app = new BrowserApp(files, null, BrowserApp.LOCAL_ONLY, null, true, null);
        BrowserApp.Reply guest = app.run("demo", new BrowserForm(""), "");
        String cookie = guest.cookie();
        String partner = guest.json().split("\"Others\":\\[\\{\"id\":\"")[1].split("\"")[0];
        app.run("v17-save", new BrowserForm("text=Please+pass+the+fictional+umbrella."), cookie);
        var turn = app.run("v1-suggest", new BrowserForm("managed=true&online=false&keywords=%09umbrella%0A"
                + "&partner=" + partner + "&turn=11111111-1111-1111-1111-111111111111"), cookie);
        expect(turn.json().contains("Please pass the fictional umbrella."), "Java did not rank saved fallback.");
        expect(turn.json().contains("\"words\":\"umbrella\""), "GUI received unnormalized Java input.");
        expect(turn.json().contains("\"canRetry\":false"), "Offline retry must return to Type.");
        String request = turn.json().split("\"request\":\"")[1].split("\"")[0];
        String dismiss = app.run("v17-dismiss",
                new BrowserForm("request=" + request + "&text=Please+pass+the+fictional+umbrella."), cookie).json();
        expect(!dismiss.contains("fictional umbrella"), "Dismissed wording returned.");
        String translated = app.run("v17-language",
                new BrowserForm("language=ms&text=Thank+you."), cookie).json();
        expect(translated.contains("Terima kasih."), "Preset translation missing.");

        V17Turn review = new V17Turn();
        Suggestion[] choices = {new Suggestion("s", "previous", "Option A!", "AI")};
        review.begin(partner, "x", false, true, "", "", choices);
        review.publish(true, false);
        review.begin(partner, "x", true, true, "previous", "previous", choices);
        expect(review.dismissed("option a。"), "Retry did not suppress its previous choices.");
        review.publish(true, false);
        review.begin(partner, "x", true, true, "previous", "previous", choices);
        review.publish(true, false);
        expect(!review.canRetry(), "Retry limit missing.");
        try {
            review.begin(partner, "x", true, true, "previous", "previous", choices);
            throw new AssertionError("Third retry was accepted.");
        } catch (InvalidInputException expected) {
            // The same exception goes to the HTTP validation handler.
        }
        review.begin(partner, "different", false, true, "", "", choices);
        expect(!review.dismissed("Option A!"), "Different input inherited a prior dismissal.");
        BrowserTts voice = new BrowserTts((text, language, model) -> {
            expect(model.equals("voice_4"), "Server did not use saved voice selection.");
            return new byte[]{1};
        });
        byte[] speechForm = "text=Fictional+test&language=en&voicePreference=male".getBytes(StandardCharsets.UTF_8);
        expect(voice.synthesize("application/x-www-form-urlencoded", new ByteArrayInputStream(speechForm),
                "female", () -> true).status() == 200, "Stub voice did not work.");
        expect(voice.synthesize("application/x-www-form-urlencoded", new ByteArrayInputStream(speechForm),
                "female", () -> false).status() == 403, "Voice provider would receive withdrawn data.");
        System.out.println("V17 rules passed.");
    }

    private static void expect(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
