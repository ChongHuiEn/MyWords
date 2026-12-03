# ILMU speech recognition in MyWords V1

This page records the ILMU baseline. See the [Gemini ASR guide](V1_GEMINI_ASR.md) for current V1 Talk.

The requester approved replacing the V1 D10 browser recognizer with ILMU ASR on 1 December 2026. The change is local to the integration branch. The earlier V1 browser recognizer is available in commit `050c2c8`. Other app launch modes still use their existing UI.

## Run and try it

1. Run `./run-v1.sh` from the integration checkout. A valid local ILMU `config.txt` enables Talk. The existing API credential serves both models. The launcher accepts `--offline` to run without either online service.
2. Open [MyWords V1](http://127.0.0.1:18120/), choose **Talk**, read the voice notice and choose **Use microphone**. Allow the browser microphone prompt.
3. Speak naturally, then tap **Stop talking**. Review the transcript and edit it if needed. V1 opens the suggestion screen after Talk when the input fits the existing limit. Choose **Edit** beside the heard words to correct them. **Use my words** inside the editor speaks the exact text. See the [transcript refinement guide](V1_TRANSCRIPT_REFINEMENT.md).
4. If speech is unavailable, type or use Quick Needs. Call for Attention remains a local chime.

## What changes in the request

- `v1/services.js` records one clip with MediaRecorder. The recording stays open through pauses, with a 90-second cap. A WebM/Opus, MP4, or Ogg/Opus clip goes to the local Java server after recording finishes. The V1 waveform follows actual recording. The existing editor shows the result for review.
- `BrowserMain` and `BrowserSpeech` expose the V1-only `/api/v1-transcribe` route. A POST requires the local origin and session, the audio consent header, a supported audio container and at most 3 MiB. One clip is processed at a time, separate from the sentence suggestion slot. MyWords does not save the raw clip or transcription. Cancel dismisses the result. A clip that already reached ILMU may still be processed there.
- `AIHelper.ask(byte[], String)` sends multipart audio to ILMU with the current local configuration and model `ilmu-asr-v4.2`. It omits language and prompt hints for mixed speech and asks for the original-language transcript in plain text. The existing `ask(String)` contract, generation prompts and result logging remain in place.
- `v1/app.js` treats permission to upload audio and permission to request online sentence generation as separate choices. The original ASR verification used an editor-first flow. The current V1 flow [opens suggestions automatically](V1_TRANSCRIPT_REFINEMENT.md) and still observes generation consent.

ILMU meters ASR at **RM 0.0002 per audio second** before tax, about RM 0.002 for 10 seconds or RM 0.018 for the 90-second browser limit. The existing pay-as-you-go balance covered the integration checks. ASR and online sentence generation are billed separately when both are used. [ILMU pricing](https://docs.ilmu.ai/docs/models/pricing)

The request sends a complete clip after Stop, with a 35-second Java read timeout and a 45-second browser deadline. The system does not stream or retry audio automatically. [ILMU Speech-to-Text API](https://docs.ilmu.ai/docs/api/speech-to-text)


## Live multilingual results

Chrome and the Java loopback server were tested on macOS. The table uses short synthetic audio from system English, Malay, and Mandarin voices. Mixed utterances concatenate spoken segments, so the tests measure the endpoint and its handling of real acoustic input without claiming to represent natural rojak speech or speech from people with aphasia. All 15 WAV uploads reached ILMU and returned HTTP 200. The median backend round trip was 0.40 seconds, with a range of 0.24 to 0.61 seconds for 1.3–3.9 second clips. The batch contained 34.67 seconds of audio, about RM 0.007 at the published rate before tax.

| Spoken fixture | ILMU transcript | Review |
|---|---|---|
| I need some water. | i need some water | Wording preserved. Case and punctuation normalized by ILMU. |
| Saya nak minum air. | saya nak minum air | Wording preserved. Case and punctuation normalized by ILMU. |
| Saya nak pergi tandas. | saya nak pergi tandas | Wording preserved. Case and punctuation normalized by ILMU. |
| 我要喝水。 | 我要喝水 | Wording preserved. Case and punctuation normalized by ILMU. |
| I nak makan nasi lah. | capital i nak makan nasi lah | Added “capital” around the synthesized English letter. |
| Can help me ambil air? | can help me ambil air | Wording preserved. Case and punctuation normalized by ILMU. |
| 我 nak pergi tandas. | oh nak pergi tandas | Malay preserved. Mandarin “我” was rendered as “oh”. |
| 你帮我 ambil water 可以吗？ | 你帮我安bil water可以吗 | Mandarin and English survived. Malay “ambil” was partly written in Mandarin. |
| Tak sakit lah, just tired. | tak sakit lah just tired | The Malay negation and English wording survived. |
| 我不要 makan. | 我不要makan | The Mandarin negation and Malay verb survived. |
| Dada sakit, susah breathe. | dada sakit susah breathe | Both urgent cues survived. The existing Hybrid route displayed urgent help. |
| Water... nak... water. | water | The repeated word and Malay “nak” were omitted. |
| 我……那个……厕所。 | 我那个厕所 | All three fragments survived. The pauses were omitted. |
| Can you bring 水 please? | can you bring shui please | The Mandarin word was rendered in Latin script. |
| (silence) | (empty) | The service returned an empty transcript. |


The mixed-language results cover all three language pairs and one three-language utterance. They show retained multilingual words alongside concrete recognition errors. Earlier trials with silent test files were excluded. Review names, negation, fragmented speech and urgent wording in the editor. The ASR benchmark below is for raw recognition. V1’s [separate refinement step](V1_TRANSCRIPT_REFINEMENT.md) can offer or apply a narrowly verified vocabulary edit. It cannot restore omitted speech.

## Browser verification and recognition limits

Chrome recorded an injected audio stream through the real MediaRecorder and uploaded WebM to the live model. One clip returned `tak sakit lah just tired`, preserving both languages and the negation. Another returned only `can help me` even though the recording contained `ambil air`. Decoding that same browser recording to WAV produced the same omission. A generic multilingual prompt did not change the results on four comparison clips, so the app leaves language and prompt unset.

In this ASR-only benchmark, the browser opened the transcript editor without requesting sentence generation. After the test communicator edited and submitted a transcript, Java returned an existing Hybrid phrase. Chrome confirmed the selected sentence could be edited again and got a successful speech playback callback. A physical microphone and speaker were outside this test setup.

With the Java process blocked from external networking at the OS level, the same recording flow returned to Type. A local Malay suggestion, Quick Needs and the attention chime still worked. A separate Chrome run verified denied microphone access and that an initial offline attempt still showed the disclosure after reconnecting.


## Automated verification

Run the existing Java suites using the [V1 test commands](V1_TEST_REPORT.md). Run `mywords.web.V1SpeechChecks` on the same compiled classpath for audio consent, origin and session checks, upload bounds, empty input, response handling, provider failure and unchanged display logging. `node --test tests/v1-services.test.mjs` covers recorder events, one upload per Stop, microphone denial, offline or disabled service, cancellation, empty and long transcripts, and existing speech playback callbacks.
