package mywords.ai;

import java.nio.file.Files;
import java.nio.file.Path;

public final class TtsTransportChecks {
    public static void main(String[] args) throws Exception {
        Path fixture = Files.createTempFile("mywords-pronunciation-test", ".psv");
        try {
            Files.writeString(fixture, """
                    # Fictional transport fixtures, not production pronunciation advice.
                    MyWords|my words
                    MYWORDS|duplicate
                    Elsewhere|else wear
                    Invalid|<speak>
                    """);
            String input = "  MyWords, Invalid. 我不要吃药。\nTak sakit.  ";
            String request = AIHelper.speechRequest(input, "auto", "voice_5", fixture);
            if (!request.contains("\"input\":\"  MyWords, Invalid. 我不要吃药。\\nTak sakit.  \"")
                    || !request.contains("\"pronunciation_dictionary\":{\"MyWords\":\"my words\"}")
                    || !request.contains("\"model\":\"ilmu-tts-v2.1\"")
                    || !request.contains("\"voice\":\"voice_5\"")
                    || !request.contains("\"speed\":0.85,\"response_format\":\"wav\"")
                    || !request.contains("\"language\":\"auto\"")) {
                throw new AssertionError("Unexpected speech request: " + request);
            }
            for (String voice : new String[]{"voice_2", "voice_4"}) {
                String unmatched = AIHelper.speechRequest("MyWordsPlus", "en", voice, fixture);
                if (!unmatched.contains("\"voice\":\"" + voice + "\",\"speed\":0.85,\"response_format\":\"wav\"")) {
                    throw new AssertionError("Incorrect voice or speaking speed for " + voice);
                }
                if (unmatched.contains("pronunciation_dictionary")) throw new AssertionError("Matched a partial name");
            }
            String untouched = AIHelper.speechRequest("Nak roti canai.", "ms", "voice_2",
                    fixture.resolveSibling(fixture.getFileName() + ".missing"));
            if (untouched.contains("pronunciation_dictionary")) {
                throw new AssertionError("A missing pronunciation resource must not change speech");
            }
            byte[] wav = new byte[48];
            byte[] header = {'R', 'I', 'F', 'F', 40, 0, 0, 0, 'W', 'A', 'V', 'E'};
            System.arraycopy(header, 0, wav, 0, header.length);
            if (!AIHelper.validSpeechAudio(wav) || AIHelper.validSpeechAudio(new byte[48])
                    || AIHelper.validSpeechAudio(java.util.Arrays.copyOf(wav, 44))) {
                throw new AssertionError("Invalid WAV accepted or complete WAV rejected");
            }
        } finally {
            Files.deleteIfExists(fixture);
        }
        System.out.println("TTS transport and pronunciation checks passed");
    }
}
