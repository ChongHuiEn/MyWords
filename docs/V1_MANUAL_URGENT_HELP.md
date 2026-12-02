# MyWords V1 manual Urgent help

**Status on 2 December 2026.** Local implementation awaiting preview approval. MyWords helps people communicate and request nearby assistance. It plays sounds on the device and does not contact emergency services, caregivers or other recipients. It must never replace emergency assistance.

## V1 routing

The V1 Java suggestion route no longer switches to an automatic emergency result or offers generated emergency presets. Talk and Type use the ordinary local-first Hybrid flow. Exact requests such as “Please help me now!” can appear as an ordinary reviewed phrase. An urgent or health-related input can also be displayed and spoken through **Use my words**.

The validator still compares reported health details, urgency, speaker, negation, time, and language with the original wording. It permits small grammatical additions such as “Kepala saya sakit” and “我觉得有一点头晕” when the source has the same symptom and degree. Unsupported changes are withheld. The shared Hybrid demo keeps its compatibility path.

## The three local actions

| Control | What happens |
| --- | --- |
| Call for attention | Plays the original gentle chime with the ringing bell. |
| Help | Speaks the existing ordinary help phrase through the configured speech path. |
| Urgent help | One tap plays a local three-tone sequence followed by a fixed spoken request. The sequence repeats once and finishes. Tap the same tile again to stop. It stops competing speech and the attention chime and keeps the exact help words visible if audio fails. |

The app selects one of six bundled WAVs using the existing interface language and voice preference. The English phrase is “Please help me now!”, Malay is “Tolong bantu saya sekarang!”, and Mandarin is “请现在帮帮我！”. Fixed phrases were pre-rendered with the approved ILMU `voice_2` and `voice_4` presets at 0.85×. A gentle ramp shapes the 587/784/988 Hz tones. The total duration varies from 6.06 to 6.84 seconds with the voice and language. Digital peaks remain below 58% of full scale. Device volume and actual audibility are controlled by the device. The WAVs load from the local Java server and need no cloud provider during use.

## Verification and limitations

- Targeted tests cover ordinary health wording, explicit urgency, no forced mode, preserved negation and speaker, and rejection of unsupported escalation. Nine Java suites and all 17 JavaScript tests passed. They also cover legacy Hybrid, ASR, transcript protection, offline matching and TTS. The browser checks use synthetic input and stubbed ordinary device speech.
- Seven live V1 text cases stayed in ordinary suggestions or fallback. “Kepala saya sakit” came from the local library, the Mandarin dizziness and breathing inputs kept their words, and “No chest pain” retained the original wording through the fallback.
- Offline Chrome decoded and played the bundled alert, stopped competing audio, ignored competing taps during the sequence, stopped on the same tile, and restored idle after completion. It kept the words visible during a simulated audio failure. Automated ILMU readback recovered the fixed wording for all six pre-rendered speech clips.
- Listen to the finished clips on physical devices at normal volume before sign-off. Physical phone audibility, silent mode and listener verification remain pending. This tile has a fixed local recording. It does not resolve the separate [free-form mixed speech safety finding](V1_SPEECH_SAFETY.md), and feature freeze remains open.

For a local review, run `./run-v1.sh --offline` from the final worktree and tap **Urgent help** beside **Help**. Rollback is a source revert of the manual urgent-help patch and its WAVs. The feature writes no new records or preferences.

## Changed files

- Routing and validation: `HybridEngine.java`, `Text.java`, `AIHelper.java`, `BrowserApp.java`, `BrowserV1.java`, `BrowserHybridResponse.java`, `BrowserMain.java`.
- Tile and local playback: `v1/app.js`, `v1/copy.js`, `v1/styles.css`, `v1/services.js`, `v1/playback.js` and the six `v1/urgent-help-*.wav` assets.
- Regression coverage: `V1BrowserChecks.java`, `v1-playback.test.mjs`, `v1-ux-browser.mjs`.
- Handoff: this note and the V1 integration, release, TTS and mobile UAT notes.
