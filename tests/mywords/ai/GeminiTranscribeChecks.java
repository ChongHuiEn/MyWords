package mywords.ai;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import mywords.exception.AIServiceException;

public final class GeminiTranscribeChecks {
    public static void main(String[] args) throws Exception {
        var bank = Path.of("v1/malaysian-vocabulary.psv");
        var wav = wav(16_000);
        var terms = GeminiTranscribe.vocabulary(bank);
        var payload = GeminiTranscribe.request(wav, terms);
        var expectedTerms = "[\"roti planta\",\"roti canai\",\"murtabak\",\"tosai\",\"nasi lemak\","
                + "\"nasi kerabu\",\"char kway teow\",\"wantan mee\",\"bak kut teh\",\"yong tau foo\","
                + "\"kolo mee\",\"cendol\",\"kuih seri muka\",\"teh tarik\",\"kopi o\",\"tapau\"]";
        check(payload.equals("{\"model\":\"models/gemini-3.5-transcribe\",\"store\":false,\"input\":["
                + "{\"type\":\"audio\",\"mime_type\":\"audio/wav\",\"data\":\""
                + Base64.getEncoder().encodeToString(wav) + "\"}],\"generation_config\":{\"transcription_config\":{"
                + "\"mode\":{\"type\":\"verbatim\"},\"language_codes\":[\"en-GB\",\"ms-MY\",\"cmn-Hans-CN\"],"
                + "\"custom_vocabulary\":" + expectedTerms + "}}}"), "exact Configuration C wire request");

        String reply = """
                {"status":"completed","steps":[{"type":"user_input","content":[{"type":"text","text":"ignore"}]},
                {"type":"model_output","content":[{"type":"text","text":"  我不要 makan, "},
                {"type":"text","text":"tapau tapau lah!"}]}]}
                """;
        check(GeminiTranscribe.transcript(reply).equals("  我不要 makan, tapau tapau lah!"), "verbatim response");
        check(GeminiTranscribe.transcript("""
                {"status":"completed","steps":[{"type":"model_output","content":[{"type":"text","text":""}]}]}
                """).isEmpty(), "no speech");
        for (String malformed : new String[]{reply + "{}", reply.replace("completed", "failed"), "{\"status\":\"completed\",\"steps\":[]}",
                reply.replace("\"status\":", "\"status\":\"completed\",\"status\":" )}) {
            try {
                GeminiTranscribe.transcript(malformed);
                throw new AssertionError("Invalid provider response accepted");
            } catch (java.io.IOException expected) { }
        }

        var request = new AtomicReference<String>();
        var calls = new AtomicInteger();
        var status = new AtomicInteger(200);
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1beta/interactions", exchange -> {
            try (exchange) {
                calls.incrementAndGet();
                request.set(exchange.getRequestHeaders().getFirst("x-goog-api-key") + "\n"
                        + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] body = (status.get() == 200 ? reply : "private body").getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status.get(), body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var client = new GeminiTranscribe("fixture-key", terms,
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1beta/interactions"));
            check(client.transcribe(wav, "audio/wav").contains("tapau tapau"), "mocked Gemini transcription");
            check(request.get().equals("fixture-key\n" + payload), "key header and unchanged audio");
            rejects(() -> client.transcribe(wav, "audio/webm"), "WAV");
            rejects(() -> client.transcribe(new byte[44], "audio/wav"), "WAV");
            rejects(() -> client.transcribe(wav(90 * 16_000 + 1), "audio/wav"), "WAV");
            check(calls.get() == 1, "invalid audio never dispatches");
            status.set(429);
            rejects(() -> client.transcribe(wav, "audio/wav"), "quota or rate limit");
            check(calls.get() == 2, "one request per recording even at quota limit");
            status.set(500);
            rejects(() -> client.transcribe(wav, "audio/wav"), "provider unavailable");
        } finally {
            server.stop(0);
        }
        System.out.println("Gemini Configuration C wire, format and failure checks passed");
    }

    private static byte[] wav(int frames) {
        var wav = ByteBuffer.allocate(44 + frames * 2).order(ByteOrder.LITTLE_ENDIAN);
        wav.putInt(0x46464952).putInt(wav.capacity() - 8).putInt(0x45564157);
        wav.putInt(0x20746d66).putInt(16).putShort((short) 1).putShort((short) 1);
        wav.putInt(16_000).putInt(32_000).putShort((short) 2).putShort((short) 16);
        wav.putInt(0x61746164).putInt(frames * 2);
        return wav.array();
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static void rejects(Attempt attempt, String expected) throws Exception {
        try {
            attempt.run();
        } catch (AIServiceException error) {
            check(error.getMessage().contains(expected), "sanitized failure: " + expected);
            check(!error.getMessage().contains("fixture-key") && !error.getMessage().contains("private body"),
                    "credentials and response bodies stay private");
            return;
        }
        throw new AssertionError("Expected Gemini failure: " + expected);
    }

    private interface Attempt {
        void run() throws AIServiceException;
    }
}
