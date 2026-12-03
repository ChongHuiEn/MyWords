# MyWords V1 Gemini speech recognition

V1 Talk uses Configuration C from evaluation commit `3e357dd` on the application
baseline `a7075ee`. The Java request selects `gemini-3.5-transcribe`, verbatim mode,
the `en-GB`, `ms-MY` and `cmn-Hans-CN` language hints and the same 16 reviewed
Malaysian terms. The browser records mono 16 kHz PCM WAV for up to 90 seconds,
the existing V1 Talk limit. The app sends one recording per Stop and does not
retry or switch to ILMU ASR. The earlier ILMU ASR is recoverable at `a7075ee`.

## Launch locally

Use JDK 17 or newer, Chrome or Edge with microphone access, and the existing
ignored ILMU `config.txt` for online refinement, suggestions, verification and
speech. Use the same port when checking browser preference persistence.

```sh
./run-v1.sh --ilmu --trace 18125
# For local-only testing
./run-v1.sh --offline --trace 18125
```

Open [MyWords V1](http://127.0.0.1:18125/). Both commands leave Gemini disabled.
Enable it only after the organiser confirms external runtime AI is permitted
and the operator confirms the project has paid billing disabled and the demo
complies with Google's terms. Keep the credential in your local terminal and
run the approved demo command from that terminal.

```sh
# GEMINI_API_KEY should already be exported in this shell.
./run-v1.sh --ilmu --approved-gemini-demo --trace 18125
```

Stop the existing process before relaunching on the same port. Without the
Gemini key or reviewed vocabulary bank, Talk stays unavailable. Use only
non-sensitive fictional demo audio. Google may use or review free API input
and output. MyWords sends `store: false`, keeps audio in memory and sends no AI
request at startup. See the [Google Gemini terms](https://aistudio.google.com/docs/terms)
and [hackathon page](https://hackathon.ilmu.ai/competitions/3).

On Welcome or Settings, review the updated AI assistance notice. V1 asks for a
fresh choice because the audio recipient changed. The existing online voice
choice stays separate. Use **Talk**, allow browser microphone access, then
choose **Stop talking**. Review the heard words, edit as needed, and choose a
sentence to play. Type, Use my words and Quick Needs are available when Talk
fails. Consent, ILMU text refinement, sentence generation, semantic verification,
personalization, offline phrases and TTS use the existing V1 flow.

## Inspect a problem turn

With `--trace` and fictional test data, open the browser's **Developer Tools →
Network** panel before the turn. The server adds diagnostics only to the
corresponding local response. Keep Network recording and exports off for
private data.

- `v1-transcribe` shows raw `text`, the `refinement` result, any local vocabulary
  edit or ILMU refinement decision, and Gemini failures such as quota or timeout.
- `v1-suggest` shows the vocabulary-processed input, language route, raw ILMU
  generation content, eligible or rejected candidate positions, semantic
  verdicts for eligible positions, and final `suggestions`.
- `v1-speak` shows the exact selected text, language and voice preference in
  the request payload. Check the response status for provider errors and the
  playback status in MyWords for device fallback.

The app does not write these extra traces to disk. The existing AI display log
still records displayed AI suggestions. No recording bytes or credentials are
included in the trace responses. Leave off `--trace` for ordinary use.

Run the [V1 regression suites](V1_FINAL_RELEASE.md#regression-results) and
`mywords.ai.GeminiTranscribeChecks` on the same Java test classpath for exact
request, WAV validation, malformed response, quota and provider failure checks.
