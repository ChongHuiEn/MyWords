package mywords.web;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import java.util.function.BooleanSupplier;
import mywords.exception.AIServiceException;
import mywords.exception.InvalidInputException;

/** Validates one selected V1 sentence and passes it to the configured speaking voice. */
final class BrowserTts {
    @FunctionalInterface
    interface Synthesizer {
        byte[] speak(String text, String language, String voice) throws AIServiceException;
    }

    record Reply(int status, byte[] audio, String message) {}

    private static final String MALE_VOICE = "voice_2";
    private static final String FEMALE_VOICE = "voice_4";
    private final Synthesizer provider;
    private final Semaphore slots = new Semaphore(2);

    BrowserTts(Synthesizer provider) {
        this.provider = provider;
    }

    boolean available() {
        return provider != null;
    }

    Reply synthesize(String type, InputStream stream) throws IOException {
        return synthesize(type, stream, "", () -> true);
    }

    Reply synthesize(String type, InputStream stream, String savedPreference, BooleanSupplier allowed) throws IOException {
        if (!available()) return error(503, "Online speech is unavailable.");
        if (type == null || !"application/x-www-form-urlencoded".equals(
                type.split(";", 2)[0].strip().toLowerCase(Locale.ROOT))) {
            return error(415, "Expected a form submission.");
        }
        byte[] body = stream.readNBytes(8193);
        if (body.length > 8192) return error(413, "The request is too large.");
        BrowserForm form;
        try {
            form = new BrowserForm(new String(body, StandardCharsets.UTF_8));
        } catch (InvalidInputException | IllegalArgumentException e) {
            return error(400, "Check the form fields.");
        }
        String text = form.get("text");
        if (text.isBlank() || text.length() > 500 || text.codePoints().anyMatch(ch ->
                Character.isISOControl(ch) && ch != '\t' && ch != '\n' && ch != '\r')) {
            return error(400, "Check the text (500 characters maximum).");
        }
        String language = form.get("language");
        if (!language.matches("en|ms|zh|auto")) return error(400, "Unsupported speech language.");
        String preference = form.get("voicePreference");
        if (!preference.isEmpty() && !preference.matches("male|female")) {
            return error(400, "Unsupported voice preference.");
        }
        String voice = "female".equals(savedPreference.isEmpty() ? preference : savedPreference)
                ? FEMALE_VOICE : MALE_VOICE;
        if (!slots.tryAcquire()) return error(429, "Online speech is busy.");
        try {
            if (!allowed.getAsBoolean()) return error(403, "Online speech permission is required.");
            byte[] audio = provider.speak(text, language, voice);
            return allowed.getAsBoolean() ? new Reply(200, audio, "") : error(403, "Online speech permission is required.");
        } catch (AIServiceException e) {
            // The message names the cause (for example a rejected key) and never contains the key itself.
            System.err.println("ILMU voice failed, using the device voice instead: " + e.getMessage());
            return error(503, "Online speech is unavailable.");
        } finally {
            slots.release();
        }
    }

    private static Reply error(int status, String message) {
        return new Reply(status, null, message);
    }
}
