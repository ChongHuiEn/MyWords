package mywords.ai;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

final class GeminiWav {
    static final int SAMPLE_RATE = 16_000;
    static final int MAX_SECONDS = 90;
    static final int MAX_BYTES = 32_000 * MAX_SECONDS + 4096;

    static void validate(byte[] audio) throws IOException {
        if (audio == null || audio.length < 44 || audio.length > MAX_BYTES) throw invalid();
        ByteBuffer wav = ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN);
        if (wav.getInt() != 0x46464952 || wav.getInt() != audio.length - 8 || wav.getInt() != 0x45564157) {
            throw invalid();
        }
        boolean format = false;
        int frames = 0;
        while (wav.remaining() >= 8) {
            int id = wav.getInt();
            int length = wav.getInt();
            if (length < 0 || (long) length + (length & 1) > wav.remaining()) throw invalid();
            int next = wav.position() + length + (length & 1);
            if (id == 0x20746d66) { // "fmt "
                if (format || length < 16 || wav.getShort() != 1 || wav.getShort() != 1
                        || wav.getInt() != SAMPLE_RATE || wav.getInt() != 2 * SAMPLE_RATE
                        || wav.getShort() != 2 || wav.getShort() != 16) throw invalid();
                format = true;
            } else if (id == 0x61746164) { // "data"
                if (!format || frames != 0 || length == 0 || length % 2 != 0) throw invalid();
                frames = length / 2;
            }
            wav.position(next);
        }
        if (!format || wav.hasRemaining() || frames == 0 || frames > MAX_SECONDS * SAMPLE_RATE) throw invalid();
    }

    private static IOException invalid() {
        return new IOException("Expected a complete mono 16 kHz PCM WAV of at most 90 seconds.");
    }
}
