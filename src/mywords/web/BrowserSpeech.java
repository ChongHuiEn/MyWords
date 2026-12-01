package mywords.web;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import mywords.ai.TranscriptRefinement;
import mywords.exception.AIServiceException;

/** Validates a V1 recording before handing it to the server-side speech provider. */
final class BrowserSpeech {
    private static final int MAX_AUDIO_BYTES = 3 * 1024 * 1024;
    private static final int MAX_TRANSCRIPT_LENGTH = 2000;
    private final Transcriber provider;
    private final TranscriptRefinement refinement;
    private final Semaphore slot = new Semaphore(1);

    @FunctionalInterface
    interface Transcriber {
        String transcribe(byte[] audio, String mediaType) throws AIServiceException;
    }

    BrowserSpeech(Transcriber provider, TranscriptRefinement refinement) {
        this.provider = provider;
        this.refinement = refinement;
    }

    String capability() {
        return "{\"available\":" + (provider != null) + "}";
    }

    BrowserApp.Reply transcribe(String type, InputStream body) throws IOException {
        if (provider == null) return error(503, "Voice service is unavailable.");
        String mediaType = type == null ? "" : type.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        if (!mediaType.equals("audio/webm") && !mediaType.equals("audio/mp4")
                && !mediaType.equals("audio/ogg") && !mediaType.equals("audio/wav")) {
            return error(415, "Recording format is unsupported.");
        }
        if (!slot.tryAcquire()) return error(429, "Voice service is busy.");
        try {
            byte[] audio = body.readNBytes(MAX_AUDIO_BYTES + 1);
            if (audio.length > MAX_AUDIO_BYTES) return error(413, "Recording is too large.");
            if (audio.length == 0) return error(400, "Recording is empty.");
            if (!matchesFormat(audio, mediaType)) return error(400, "Recording format is invalid.");
            String transcript = provider.transcribe(audio, mediaType);
            if (transcript == null) return error(502, "Voice service returned an invalid transcript.");
            String text = transcript.strip();
            if (text.length() > MAX_TRANSCRIPT_LENGTH) return error(422, "Transcript is too long.");
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                if (Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t') {
                    return error(502, "Voice service returned an invalid transcript.");
                }
            }
            var result = refinement == null ? TranscriptRefinement.Result.raw(text) : refinement.refine(text);
            return new BrowserApp.Reply(encode(result));
        } catch (AIServiceException ex) {
            return error(503, "Voice service is unavailable. Type your words or try again.");
        } finally {
            slot.release();
        }
    }

    private static String encode(TranscriptRefinement.Result result) {
        StringBuilder json = new StringBuilder("{\"text\":").append(BrowserForm.quote(result.raw()))
                .append(",\"refinement\":{\"text\":").append(BrowserForm.quote(result.text()))
                .append(",\"changed\":").append(result.changed()).append(",\"requiresReview\":")
                .append(result.requiresReview()).append(",\"attempted\":").append(result.attempted())
                .append(",\"elapsedMs\":").append(result.elapsedMs()).append(",\"corrections\":[");
        for (int i = 0; i < result.corrections().length; i++) {
            if (i > 0) json.append(',');
            var edit = result.corrections()[i];
            json.append("{\"start\":").append(edit.start()).append(",\"end\":").append(edit.end())
                    .append(",\"original\":").append(BrowserForm.quote(edit.original()))
                    .append(",\"replacement\":").append(BrowserForm.quote(edit.replacement())).append('}');
        }
        return json.append("]}}").toString();
    }

    private static boolean matchesFormat(byte[] bytes, String type) {
        if (bytes.length < 16) return false;
        return switch (type) {
            case "audio/webm" -> bytes[0] == 0x1a && bytes[1] == 0x45 && bytes[2] == (byte) 0xdf && bytes[3] == (byte) 0xa3;
            case "audio/mp4" -> at(bytes, 4, "ftyp");
            case "audio/ogg" -> at(bytes, 0, "OggS");
            case "audio/wav" -> at(bytes, 0, "RIFF") && at(bytes, 8, "WAVE");
            default -> false;
        };
    }

    private static boolean at(byte[] bytes, int offset, String value) {
        for (int i = 0; i < value.length(); i++) {
            if (bytes[offset + i] != value.charAt(i)) return false;
        }
        return true;
    }

    private static BrowserApp.Reply error(int status, String message) {
        return new BrowserApp.Reply("{\"error\":" + BrowserForm.quote(message) + "}", null, status);
    }
}
