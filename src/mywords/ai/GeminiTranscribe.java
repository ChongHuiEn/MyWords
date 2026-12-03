package mywords.ai;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import mywords.exception.AIServiceException;

final class GeminiTranscribe {
    static final String MODEL = "gemini-3.5-transcribe";
    private static final URI ENDPOINT = URI.create("https://generativelanguage.googleapis.com/v1beta/interactions");
    private static final int RESPONSE_LIMIT = 64 * 1024;
    private static final String LANGUAGES = "[\"en-GB\",\"ms-MY\",\"cmn-Hans-CN\"]";
    // Configuration C: the 16 terms checked against the bank in the ASR evaluation.
    private static final String[] REVIEWED = {"roti planta", "roti canai", "murtabak", "tosai", "nasi lemak",
            "nasi kerabu", "char kway teow", "wantan mee", "bak kut teh", "yong tau foo", "kolo mee",
            "cendol", "kuih seri muka", "teh tarik", "kopi o", "tapau"};

    private final String key;
    private final String[] vocabulary;
    private final URI endpoint;

    GeminiTranscribe(String key, String[] vocabulary, URI endpoint) {
        this.key = key;
        this.vocabulary = vocabulary;
        this.endpoint = endpoint;
    }

    static GeminiTranscribe fromEnvironment(Path bank) throws IOException {
        String key = System.getenv("GEMINI_API_KEY");
        if (key == null || key.isBlank()) throw new IOException("GEMINI_API_KEY is missing.");
        return new GeminiTranscribe(key.strip(), vocabulary(bank), ENDPOINT);
    }

    static String[] vocabulary(Path path) throws IOException {
        String[] bank = Files.readString(path).split("\\R");
        for (String approved : REVIEWED) {
            boolean found = false;
            for (String row : bank) {
                String[] fields = row.split("\\|", -1);
                if (fields.length < 7 || row.startsWith("#") || !fields[6].equals("no")) continue;
                // The bank lists "tapau" as a valid variant under "tapao".
                found = approved.equals(fields[0]) || approved.equals("tapau") && fields[0].equals("tapao")
                        && ("," + fields[3] + ",").contains(",tapau,");
                if (found) break;
            }
            if (!found) throw new IOException("A reviewed ASR vocabulary term is missing from the bank.");
        }
        return REVIEWED.clone();
    }

    private static String list(String[] terms) {
        StringBuilder json = new StringBuilder("[");
        for (String term : terms) {
            if (json.length() > 1) json.append(',');
            json.append(AIResponseParser.quote(term));
        }
        return json.append(']').toString();
    }

    static String request(byte[] audio, String[] hints) {
        String request = "{\"model\":\"models/" + MODEL + "\",\"store\":false,\"input\":["
                + "{\"type\":\"audio\",\"mime_type\":\"audio/wav\",\"data\":\""
                + Base64.getEncoder().encodeToString(audio) + "\"}]";
        return request + ",\"generation_config\":{\"transcription_config\":{"
                    + "\"mode\":{\"type\":\"verbatim\"},\"language_codes\":" + LANGUAGES
                    + ",\"custom_vocabulary\":" + list(hints) + "}}}";
    }

    String transcribe(byte[] audio, String mediaType) throws AIServiceException {
        try {
            if (!"audio/wav".equals(mediaType)) throw new IOException("Gemini requires PCM WAV audio.");
            GeminiWav.validate(audio);
            return send(request(audio, vocabulary).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new AIServiceException(ex.getMessage());
        }
    }

    private String send(byte[] payload) throws IOException {
        HttpURLConnection connection;
        try {
            connection = (HttpURLConnection) endpoint.toURL().openConnection();
        } catch (IOException ex) {
            throw new IOException("Gemini could not be reached.");
        }
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(30_000);
            connection.setRequestProperty("x-goog-api-key", key);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(payload.length);
            final int status;
            final byte[] response;
            try {
                try (var body = connection.getOutputStream()) {
                    body.write(payload);
                }
                status = connection.getResponseCode();
                if (status < 200 || status >= 300) throw httpError(status);
                try (var input = connection.getInputStream()) {
                    response = input.readNBytes(RESPONSE_LIMIT + 1);
                }
            } catch (SocketTimeoutException ex) {
                throw new IOException("Gemini timed out.");
            } catch (ProviderStatus ex) {
                throw ex;
            } catch (IOException ex) {
                throw new IOException("Gemini could not be reached or the response was interrupted.");
            }
            if (response.length > RESPONSE_LIMIT) throw new IOException("Gemini response exceeded the size limit.");
            try {
                return transcript(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(response)).toString());
            } catch (java.nio.charset.CharacterCodingException ex) {
                throw new IOException("Gemini returned invalid UTF-8.");
            }
        } finally {
            connection.disconnect();
        }
    }

    private static ProviderStatus httpError(int status) {
        String detail = switch (status) {
            case 400 -> "request or transcription configuration rejected";
            case 401, 403 -> "key or model access rejected";
            case 404 -> "model or endpoint unavailable";
            case 429 -> "project quota or rate limit reached";
            default -> status >= 500 ? "provider unavailable" : "request rejected";
        };
        return new ProviderStatus("Gemini HTTP " + status + " (" + detail + ").");
    }

    static String transcript(String response) throws IOException {
        GeminiJson reply = GeminiJson.read(response);
        if (!"completed".equals(GeminiJson.string(reply.field("status")))) {
            throw new IOException("Gemini did not complete the transcription.");
        }
        GeminiJson steps = reply.field("steps");
        StringBuilder text = new StringBuilder();
        boolean hasText = false;
        if (steps != null) {
            for (GeminiJson step : steps.items()) {
                if (!"model_output".equals(GeminiJson.string(step.field("type")))) continue;
                GeminiJson content = step.field("content");
                if (content == null) continue;
                for (GeminiJson part : content.items()) {
                    if ("text".equals(GeminiJson.string(part.field("type")))) {
                        String segment = GeminiJson.string(part.field("text"));
                        if (segment == null) throw new IOException("Gemini returned a text block without text.");
                        hasText = true;
                        text.append(segment);
                    }
                }
            }
        }
        if (!hasText) throw new IOException("Gemini did not return a transcript text block.");
        return text.toString();
    }

    private static final class ProviderStatus extends IOException {
        ProviderStatus(String message) {
            super(message);
        }
    }
}
