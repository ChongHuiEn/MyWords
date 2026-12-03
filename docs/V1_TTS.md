# V1 Malaysian text-to-speech

## Approved voices

| Setting | ILMU TTS v2.1 voice | Provider speed |
|---|---|---|
| Male (initial preference) | `voice_2` | 0.85× |
| Female | `voice_4` | 0.85× |

The communicator approved both voices at 0.85× on 2 December 2026. Java sends the approved voice and speed in the ILMU request. The browser plays the returned WAV at its recorded pace.

Run `./run-v1.sh --ilmu` with the existing local ILMU configuration. Choose **Try Demo** and read the two disclosures on Setup. The Natural Malaysian voice choice is saved in the current browser profile for this app address. A previously saved voice grant or refusal is retained. In **Settings → Personalization**, **Natural Malaysian voice** changes this permission independently of the Male/Female choice, AI sentence assistance and personalization. The setting stays available during outages. **Preview voice**, ordinary Quick Needs and sentence playback follow the saved choices from the first eligible playback. The [manual Urgent help tile](V1_MANUAL_URGENT_HELP.md) uses bundled WAVs selected by language and voice. **Stop** cancels playback or waiting, and **Speak** repeats the selected sentence.

Online speech sends the exact selected text and speech-language setting to ILMU through local Java. The Java endpoint requires the local origin, the V1 session and the separate speech-consent flag. MyWords keeps the returned WAV in memory for the current playback without creating a TTS log or cache. Turning permission off cancels any online playback or pending request in open pages sharing that browser profile. A canceled request can already have reached ILMU. When offline, after an unsuccessful request, or after a six-second wait, MyWords uses a compatible installed voice when available. The next playback tries ILMU again while online and permission is still enabled. The selected phrase remains visible when no suitable device voice is available. The attention chime remains a local alert. Clearing site data or changing browser profile or app address requires a fresh decision.

## Language and device voices

The original implementation used Web Speech Synthesis with installed voices only, matching the requested locale or its primary language, at a browser rate of 0.88. It had no single fixed voice across devices. Mixed text used one device voice, usually Mandarin if it contained Han characters and English otherwise. The earlier candidate language heuristic had limited vocabulary and sometimes used the language already resolved for suggestions. This accounts for likely differences in quality from one sentence or device to another. In the tested Mac's Chrome installation, the old matcher chose Daniel, Amira and Eddy for English, Malay and Mandarin respectively.

Speech requests use Mandarin for Han-only wording, English or Malay when the text gives a clear signal, and ILMU's automatic mode for mixed and uncertain wording. Ordinary Quick Needs and the Settings preview use the known language of the built-in phrase. The selected ILMU speaker stays fixed across languages. Device fallback uses one installed voice at a browser rate of 0.88. For automatic-language requests it uses Mandarin if the text contains Han characters and otherwise uses the app's language choice. It prefers the selected speaker type when a known device voice matches it in that language. If there is no suitable device voice, the selected text stays visible.

## Voice and pace comparison

The approval page at `out/tts-approval/index.html` reuses 36 original WAVs for the shortlisted pair, six fictional sentences and three ILMU speeds. The broader local review at `out/voice-review/index.html` compares 20 fictional sentences, including the three localized Quick Needs water phrases. Its recordings and the approval page are generated local artifacts. [ILMU speech API](https://docs.ilmu.ai/docs/api/text-to-speech)

The broader review reused 105 matching clips and generated 155, estimated at RM 0.232 before tax. At 0.85×, 0.90× and 0.95×, median durations were 16.5%, 10.1% and 4.4% longer than the corresponding 1.00× audio. [ILMU pricing](https://docs.ilmu.ai/docs/models/pricing)

Earlier automated acoustic readback at 0.90× recovered all expected cues for 10 of 15 `voice_2` clips, 8 of 15 `voice_4` clips and 9 of 15 `voice_5` clips. Readback changed or dropped words in some Mandarin–Malay and three-language phrases. Readback alone cannot distinguish a synthesis difference from a recognition difference.

## Earlier listening set

The local listening page generated for this evaluation is `out/tts-listening/index.html`. It contains 25 fictional sentences, with the same text and seed for all five ILMU voices at both 1.0× and 0.9×. It also contains 25 macOS comparisons using the old browser voice selection and an approximate equivalent speaking rate. These comparisons use the installed speech engine directly for audio export.

All 250 requests returned playable WAV fixtures. Median time for the complete response was 549 ms at 1.0× and 633 ms at 0.9×. The slow version was longer in 123 of 125 matched pairs. The median ratio was 1.10. Estimated generation cost for the 250 evaluation clips was RM 0.4568 at the published RM 0.08 per 1,000 input characters, before tax and excluding connection and playback checks. [ILMU speech API](https://docs.ilmu.ai/docs/api/text-to-speech) · [ILMU pricing](https://docs.ilmu.ai/docs/models/pricing)

A separate automated ASR readback found the expected safety wording in 17 of the 20 normal-speed safety samples. It returned “No chess” for “No chest pain” with voice 5, and missed “breathe” in “Dada sakit, susah breathe” with voices 2 and 4. The readback cost an estimated RM 0.0047 for 23.399 seconds. These three clips need listening review because the test cannot distinguish a synthesis error from an ASR error.

`v1/tts-pronunciations.psv` is the separate TTS lexicon. It supplies optional request-scoped respellings in ordinary letters. The displayed sentence and the provider's `input` field retain the original spelling. The lexicon currently has zero active entries. Review the original and candidate pronunciation on the chosen voice before adding an entry. No audio naturalness, accent preference, or reliable code-switching claim is established by HTTP timings or playback callbacks.

## Checks

On 2 December 2026, Chrome on macOS played all six approval sentences through the local Java app and live ILMU for both voices. The checks covered both Settings changes, a refresh after each change, the earlier per-visit consent, Quick Needs, typed speech and replay. Of the rapid pair of candidate clicks, only the last selection played. Stop canceled both active audio and a pending request. The candidates for the rapid-click check were supplied by a fictional suggestion fixture. The speech requests and returned audio were live.

With Chrome offline, installed voices completed English, Malay, Mandarin and Mandarin–Malay playback without sending speech requests. Device voice and code-switching quality vary by platform. Rapid taps can still leave earlier synthesis requests running at ILMU. If the two online slots are occupied, the app can use device speech for the latest selection. Playback events verified audio completion on this Mac. The communicator assessed the sound using the listening preview.

Run `mywords.ai.TtsTransportChecks` and `mywords.web.V1PlaybackChecks` on the [V1 test classpath](V1_TEST_REPORT.md), plus `node --test tests/v1-services.test.mjs tests/v1-playback.test.mjs`. The Java request test checks the approved IDs and provider speed, and the Java HTTP test uses a stub synthesizer to check routing and consent. The JavaScript checks use simulated provider and browser audio to cover failure, timeout, cancellation, and language selection. The [Chrome suite](V1_UX_REFINEMENT.md) checks the setup disclosure, remembered grant and decline, first Quick Needs playback, fallback, recovery, and withdrawal from another open page.

## Final integration

Apply the TTS commit to `feature/v1-final-integration`. When resolving the V1 UX overlap, keep its candidate buttons, dedicated Stop and retry behavior, and attention chime. Route its existing speech and stop actions through `MyWordsPlayback`, retaining the voice preference and separate consent. Keep the `playback.js` script before `app.js`, the `session` service export, and both test sets. Recheck the combined UI for settings, candidate playback, Stop, replay and Quick Needs.

## Changed files

| Area | Files |
|---|---|
| V1-only speech route and ILMU transport | `BrowserMain.java`, `BrowserTts.java`, `AIHelper.java` |
| Pronunciation resource | `TtsPronunciations.java`, `v1/tts-pronunciations.psv` |
| Voice settings, consent and playback | `v1/app.js`, `v1/copy.js`, `v1/index.html`, `v1/playback.js`, `v1/services.js` |
| Regression checks | `TtsTransportChecks.java`, `V1PlaybackChecks.java`, `tests/v1-playback.test.mjs`, `tests/v1-services.test.mjs` |
| Integration and listening notes | `V1_INTEGRATION.md`, `V1_TTS.md` |
