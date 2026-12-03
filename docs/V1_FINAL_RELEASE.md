# MyWords V1 final integration handoff

**2 December 2026 · Asia/Kuala_Lumpur · Internal fictional-data UAT candidate**

**Release decision:** Ready to begin internal UAT. Feature freeze and submission sign-off remain open. Mixed-language recognition lost or changed words in the live trials, the urgent mixed-language audio needs a listener review, physical phones still need testing, and the team needs to review the release candidate before integration into shared `main`.

The [speech safety follow-up](V1_SPEECH_SAFETY.md) traces the reproduced urgent readback issue and defines the remaining listening gate. MyWords must never replace emergency assistance. The [manual Urgent help follow-up](V1_MANUAL_URGENT_HELP.md) records the latest V1 routing and local alert preview.


See the [C2 integration handoff](V1_C2_INTEGRATION.md) for the current local candidate and manual retest. The verification evidence below describes the prior integration checkpoint.

## Build and provenance

- Local branch `feature/v1-final-integration` in the sibling worktree `MyWords V1 Final`.
- Runtime integration commit `874977bcd1176880fc0cc22fbf7520df24bb85ca`. Run `git rev-parse HEAD` for the exact checkout revision, including the release handoff and test updates.
- UX foundation `90ff301` and `8954c13`. Tag `mywords-v1-ux-milestone` still points to `90ff301`.
- Latest verified remote `main` `094bb0cd4374caa44be31c9d9807acf041b9768a`, merged into this branch at `99f65c99e73f7f10754776eb9e5cf84879e97db5`. Its Java fallback ranks by distinct keyword matches and then recency. V1 supplies only exact matching saved phrases to that service, so its offline meaning threshold stays in place.
- TTS source `c9268d8c156f1996514b02fb76bbf4d724d55ada`, cherry-picked with provenance. Inherited Hybrid `2e52aa5`, V1 wiring `57111bb`, ASR `db27d89`, refinement `369d50e` and `91ea7c1`, food vocabulary `4d441e3`, `eeaf122` and `bd6f936`, and code-switching `0ca916a` and `05eea1f`.
- The branch is local. There is no final-integration PR. Affected roles still need to review the handoff.

### Integration choices

The conflict in `v1/app.js` joined the accepted candidate buttons, Stop focus and retry state with the new `MyWordsPlayback` engine and its voice status. Sentence taps, replay, edited words, preview and Quick Needs share that engine. Speech stops the attention chime, and starting the chime stops speech. Leaving Settings stops preview and restores the Talk landing behavior. Page exit cancels speech, the chime, recording and pending suggestions. The final worktree retains the accepted CSS and layout. The test conflict retained both unusable-transcript and Mandarin device-voice checks. The documentation now reflects the combined flow.

## Architecture and verified components

The HTML and JavaScript browser UI uses MediaRecorder for Talk and sends audio to the Java 17 loopback server after consent. ILMU ASR produces the editable transcript. Java applies the conservative local vocabulary checks and, when eligible, a bounded refinement request. Type and Talk join the Java Hybrid suggestion route. The route uses reviewable local phrases, safety checks and consented ILMU generation. The communicator chooses a result or their own words. `MyWordsPlayback` sends the selected text to Java for consented ILMU TTS or speaks through an installed device voice. Call for attention plays a local Web Audio chime. Java uses its existing text-file storage for fictional demo data, permitted feedback and displayed AI suggestions.

| Component | Evidence on the combined build |
| --- | --- |
| ILMU Speech-to-Text | Real ILMU transcribed MediaRecorder uploads from synthetic WAVs in Chrome. Human microphone accuracy is pending. |
| Conservative refinement and expanded Malaysian vocabulary | A live `roti planter` transcript became `roti planta` and went straight into generation. Java checks cover positive, protected and out-of-scope changes, including cendol and negation. |
| Malaysian code-switching | The reviewed transcript passes intact into suggestions unless a bounded correction applies. The Java suites verify preservation rules. Live ASR kept some mixtures and changed others. |
| Hybrid + ILMU generation | Live English, Malay/food and mixed examples reached the ILMU route. Local-first and urgent paths took the expected local route. |
| Adaptive personalization and Check the Rejection | Java HTTP checked consent, exact correction and dismissal effects, partner scope, receipt-based Undo, restart persistence and clear. See the limits below. |
| Offline Intelligence and recovery | Local porridge, own words, unavailable audio, no-match recovery, and stale or failed requests were exercised in Java/Chrome. Exhaustion exposes Edit and Talk again. |
| ILMU TTS, voices and pace | Java transport checks assert male `voice_2` and female `voice_4` at 0.85×. Chrome verified exact text handed to both voice paths and real non-silent WAV playback. The browser fallback test asserts 0.88× and appropriate installed locales. |
| Accepted V1 UX and Quick Needs | Desktop Chrome at mobile emulated widths exercised Talk, Stop talking, Type, Edit, Use my words, one-tap playback, Stop, replay, Try again, Talk again, Not right, Undo and Quick Needs. |
| Call for attention | Chrome observed the native Web Audio chime start, stop and finish. Physical audibility and silent mode are pending. |
| Accessibility and settings | Chrome verified keyboard activation and focus, reduced motion, 44 px result controls, 320/430/768 px widths, dark mode, largest Malay text and voice persistence. Java checked profile save, persistence, isolation by partner and clear. |

## Live synthetic speech and meaning review

The following were checked in desktop Chrome 158 against real ILMU services. Each case used synthetic audio injected as a browser media stream. Every finished case verified the exact text in the TTS request and a non-silent WAV at Chrome's audio output. This instrumented check measures digital playback. Physical speaker audibility and listener assessment of pronunciation remain open.

| Fictional reference | ASR, generation and playback observation |
| --- | --- |
| English · “I need some water” | Meaning kept. Live generation and online playback. |
| BM · “Saya nak minum air” | Meaning kept. Local reviewed candidate and online playback. |
| Mandarin · “我要喝水” | Local “我想喝水” kept the request. Online playback. |
| English–BM · “I nak makan nasi lah” | The transcript contained “capital” before “I”. The candidate carried it through. |
| Mandarin–BM · “我 nak pergi tandas” | ASR replaced “我” with “oh”. The candidate no longer contained Mandarin script. |
| English–Mandarin · “Can you bring 水 please?” | ASR rendered 水 as “shui”. Generation kept that spelling, including in the spoken candidate. Another candidate awkwardly added “which”. |
| Three-language rojak · “你帮我 ambil water 可以吗？” | ASR rendered `ambil` as `安bil`. The local route offered no safe rewrite. Use my words played the recognized text. |
| Negation · “Tak sakit lah, just tired” | Both the negation and fatigue remained in the live suggestion and TTS request. |
| Urgency · “Dada sakit, susah breathe” | The urgent route retained both cues. Use my words sent the exact recognized text to TTS. |
| Fragment · “Water … nak … water” | ASR retained only “water”. The local route showed clarification. Use my words played “water”. |
| Food · “Saya nak makan roti planta” | ASR heard “roti planter”. Refinement repaired it, live generation returned a candidate and Chrome played it. Replay and Stop both completed as expected. |
| Quantity · “I took two tablets” | ASR kept “two tablets”. Java asked for clarification. Use my words sent the original quantity to playback. |
| Medication negation · “I did not take my medicine” | ASR kept “did not take”. Java asked for clarification. Use my words sent the recognized sentence. |
| Symptom · “My left arm hurts” | ASR, live generation and the TTS request all preserved “left arm”. |

In the full food journey, the browser also confirmed a new recording after Talk again, real Try again, Not right and Undo, the default male choice, switching voices, real preview, persistence after refresh, reset of visit speech consent and exact Quick Needs playback.

Five additional fixtures used the integrated Java TTS endpoint and fed its WAVs back to live ILMU ASR. The urgent sample was repeated once. Readback recovered the expected quantity, medication negation, left-arm symptom and mixed-language negation. For “dada sakit susah breathe”, it returned “dada sakit susah beruh” and then “dada sakit susah beri”. The repeat WAV is available in local evidence at `out/final-evidence/urgent-voice-4-085.wav` for listener review. Automated readback can introduce a recognition error of its own.

## Offline, personalization and privacy

- The offline launcher disables cloud ASR, refinement, generation and TTS. Local Java phrases and recovery remain available while the app can reach the Java process. Quick Needs, the local chime and selected text need only the loaded interface. Real device speech depends on installed voices that the browser exposes as local. Headless Chrome on this Mac exposed zero local voices during the native offline check and kept the selected words visible. The browser mock checked matching device voices at 0.88×. A reload needs the Java server.
- When both Java synthesis slots are busy, the latest tap can use device speech. Aborting a browser request cannot retract a provider request that already arrived. Tests covered aborts, late success, stale suggestions, voice change and fallback. Physical-device stress and timing remain in UAT.
- V1 uses retrieval and exact-trigger behavior. A consented rejection hides the same candidate for the same input. The explicitly supplied replacement is retrieved for that input and can carry the communicator's exact register, length, tone and vocabulary. A familiar phrase can be configured with its exact trigger. Repeated listening or selection provides no learning signal. Generalization across wording, learned style, and separate communicator identities within one V1 server remain outside this implementation. Run separate app instances for separate participants. The in-memory backend also caps open sessions at 20. Automated fresh Chrome profiles reached that cap and new visits could no longer open a demo session. Restart Java to recover while retaining the same data directory.
- Provider sharing for recording, online suggestions and speech, and permission to save feedback are distinct controls. TTS sends selected text and keeps WAV bytes in memory. Java display logs and remembered feedback are local runtime files. Fictional cases were used throughout.
- ASR omissions, awkward suggestions, and incomplete urgent cue coverage still require review. The wider [Hybrid evaluation](../evaluation/DEMO_REPORT.md) documents cue gaps, including severe bleeding, gas and fire. Review and correct safety-critical wording explicitly before playback. This is a student communication prototype for fictional UAT.

## Regression results

The table counts final result-bearing runs. Java entries count executable suites because several suites do not emit individual test totals. Java was compiled with JDK 27 and `--release 17`, JavaScript ran on Node 24, and browser tests ran on Chrome 158.

| Final verification group | Executed | Passed | Failed | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Java suites, including local HTTP and stub provider suites | 13 | 13 | 0 | 0 |
| JavaScript service and playback unit tests with simulated transports and audio | 15 | 15 | 0 | 0 |
| Offline browser runs, one with ASR/device speech stubs and one with native device speech | 2 | 2 | 0 | 0 |
| Live synthetic Chrome journeys, including the full control/settings case and a recovery repeat | 15 | 15 | 0 | 0 |
| Legacy Java live provider and exact display-log probes | 5 | 5 | 0 | 0 |
| Local HTTPS relay and session-cookie smoke check | 1 | 1 | 0 | 0 |
| Actual provider network denial / restored service check | 1 | 1 | 0 | 0 |
| Live TTS → ASR acoustic cue checks | 6 | 4 | 2 | 0 |
| **Total final reported runs** | **58** | **56** | **2** | **0** |

The live journey checks verify transport and playback. Five of the 14 distinct samples still showed a recognition or wording deviation listed above. Human recordings and physical-device listening were outside these runs.

Earlier attempts exposed loopback sandbox restrictions, a Chrome harness wait condition, a zero-length WAV fixture, the local 20-session cap and a stale legacy live probe. The synthetic WAV and browser timing issues were corrected. The remaining browser cases passed on a fresh local instance. The legacy probe originally expected exactly three suggestions and failed in all five attempts. Decision D11 permits one to three. The updated probe checks that range and compares each log row with the actual request ID and displayed sentence. No runtime AI behavior changed for the probe. The casual and formal legacy prompts produced different register in the matched nasi lemak examples. One legacy family-rojak result omitted part of the request. This exercises the legacy static style setting.

With the server process denied external network access, ASR and TTS returned recoverable unavailability, generation fell back and porridge was still available. With access restored and Java restarted on the same address and data, all three provider routes worked again.

The relay served the actual V1 page and playback asset over trusted loopback TLS. Requests without the test password received 401. Missing and foreign POST origins received 403. Correct-origin POST returned the HttpOnly, SameSite and Secure session cookie. Android USB and iPhone Safari still need testing on the physical devices.

The reviewed branch diff contains fictional fixtures and a Talk ripple GIF. The audit checked changed paths for credential formats, runtime directories, local config, logs, audio files, and new symlinks.

### Reproduce key runs

Run the Java classpath setup from the [earlier test report](V1_TEST_REPORT.md#reproduce-the-automated-checks), including its isolated Role B run. Also run `mywords.ai.TranscriptRefinementChecks`, `mywords.ai.TtsTransportChecks` and `mywords.web.V1PlaybackChecks` on that classpath. Run JavaScript and Chrome from the final worktree.

```sh
node --test tests/*.test.mjs
# Run against a separate instance launched with ./run-v1.sh --offline 18180
node tests/v1-ux-browser.mjs http://127.0.0.1:18180
# On macOS with the fixture voices installed
python3 evaluation/v1-refinement-benchmark.py out/test-clips --generate
# Run against a fresh instance launched with ./run-v1.sh --ilmu 18181
MYWORDS_UX_LIVE_TTS=1 MYWORDS_UX_RECORDING="$PWD/out/test-clips/planta-slow.wav" \
  MYWORDS_UX_EXPECT_REFINEMENT="saya nak makan roti planta" \
  node tests/v1-ux-browser.mjs http://127.0.0.1:18181
```

Set `MYWORDS_UX_JOURNEY_CASE` to a case label and `MYWORDS_UX_RECORDING` to a fictional WAV to run one case. Set `MYWORDS_UX_VOICE` to choose the test voice. Passing a single case requires verified online playback and the exact selected text at the TTS boundary. Provider results can vary, including whether a recording triggers a particular refinement.

## Launch and rollback

From `MyWords V1 Final` on macOS/Linux with JDK 17+, check `git branch --show-current` for `feature/v1-final-integration` and `git rev-parse HEAD` against the handoff hash. Run:

```sh
./run-v1.sh
```

Open [MyWords V1](http://127.0.0.1:18120/) and keep the terminal open. This worktree uses an ignored local config link to the existing ILMU configuration. For another clean checkout, follow the [local configuration steps](V1_INTEGRATION.md#ilmu-configuration). For an offline-only session, use `./run-v1.sh --offline`. The **Personalization** section with male/female voice choices and the dedicated result Stop control identify the combined interface.

To return to the approved UX milestone plus stability follow-up, stop the final server and run `./run-v1.sh --offline` from the original sibling `MyWords V1 UX` checkout on `feature/v1-ux-refinement` at `8954c13`. Each checkout has its own runtime data directory. Preserve both histories and the milestone tag.

## Verification and remaining acceptance

Physical Android Chrome and iPhone Safari runs, natural multilingual recordings, listener checks of the 0.85× voices, and device-specific audio failure/recovery are pending. Use the [mobile UAT checklist](V1_MOBILE_UAT.md). The official portal deadline, the fourth submission item and the separate Scanner-menu requirement still need team confirmation. The working deadline in the project brief is **10 December 2026 at 11:00 PM MYT**.
