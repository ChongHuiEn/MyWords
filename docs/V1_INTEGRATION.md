# MyWords V1 integration

The [final release handoff](V1_FINAL_RELEASE.md) records the approved UX, ILMU speech integration, and latest combined-build evidence.

The V1 integration starts from GitHub `main` at `793ebdf`, which includes the team's browser speech, offline phrasebook, personalization and Hybrid + ILMU work. The V1 screens come from the original local prototype. The integrated copy retains its styling, pictograms, layout and motion. Changes to the interaction panels reflect microphone state, online permission, clarification, and saved feedback.

The requester approved these additive changes for the isolated `feature/v1-full-stack-integration` branch on 1 December 2026. Approval from the affected teammates is pending. The follow-up removes the V1 Settings switch and moves the communicator’s decision into the first request that needs online help.

## Run locally

Use JDK 17 or newer on macOS or Linux. From the integration repository root, run one of the following commands.

```sh
./run-v1.sh
./run-v1.sh --offline
```

Open [MyWords V1](http://127.0.0.1:18120/). The optional last argument overrides the port. Keep the Java process running while using the page. Browser appearance and language settings belong to the browser origin. Keep the same address and port when testing whether they persist.

V1 uses reviewed local phrases first. With a local ILMU configuration, it offers online assistance the first time the submitted words need it. Choose **Allow AI suggestions for this visit** to let later requests use ILMU automatically when needed, or **Use offline** to stay with local assistance. Reloading starts a fresh visit. Try a fictional input such as `printer, paper`. If the computer is offline, ILMU fails, or there is no configuration, the app keeps local phrases and the communicator’s own words available. The `--offline` option disables provider calls for the whole server. The existing `--ilmu` option explicitly requires a readable configuration file.

For Talk, use a browser that supports microphone recording through MediaRecorder, such as the Chrome build used in the checks. Read the voice notice, allow the microphone, and tap **Stop talking** when ready. MyWords finds sentences automatically after recognition. Tap a sentence to speak it, or choose **Edit** beside the heard words to correct them or speak your own words. See [transcript refinement](V1_TRANSCRIPT_REFINEMENT.md) for the vocabulary bank, original words and rollback. **Settings → Personalization** saves the preferred voice and offers separate permission for ILMU speech. Matching installed voices provide device fallback. [TTS setup](V1_TTS.md) The **Use my words**, Quick Needs and on-screen sentence controls remain available when speech services fail.

## ILMU configuration

Copy the checked-in [configuration example](../config.example.txt) to `config.txt` in this checkout. The launcher and Java transport read it locally. V1 requires no environment variables. The older hosted launcher has separate environment settings and remains its own deployment path.

| Setting | Value or purpose |
|---|---|
| `AI_ENDPOINT` | `https://api.ilmu.ai/v1/chat/completions` |
| `AI_MODEL` | `ilmu-mini-v3.3` |
| `AI_API_KEY` | Enter your ILMU credential in the local ignored file |
| `CONNECT_TIMEOUT_MS` | Use the template value. The hybrid adapter caps it at 3,000 ms |
| `READ_TIMEOUT_MS` | Use the template value. The hybrid adapter caps socket inactivity at 5,000 ms |
| `MAX_RESPONSE_BYTES` | Use the template value. The hybrid adapter caps replies at 32 KiB |

V1 sends submitted words and their resolved language to the provider only after consent. Talk has its own recording disclosure and sends the microphone clip through Java to ILMU ASR. MyWords keeps the clip and returned transcript in memory during the request. A usable transcript follows the same submission path as Type. Audio and online suggestions retain their separate consent prompts. Java stores display logs, optional local profile details and remembered feedback under the ignored `data/v1/` directory. V1 uses a single fictional local demo profile and is served on loopback. Use fictional inputs. The current model receives no separate profile fields, stored phrases or feedback.

## Communication flow

```mermaid
flowchart TD
    Talk[Talk] --> Speech[Browser recording → Java → ILMU ASR]
    Speech -->|Usable transcript| Java[Java V1 suggestion route]
    Speech -->|Missing or unclear words| Edit[Edit words or Talk again]
    Type[Type] --> Java
    Edit --> Java
    Java --> Safety[Hybrid safety and clarification checks]
    Safety --> Local[Reviewed local phrases, saved phrases and offline phrasebook]
    Safety --> ILMU[ILMU with permission]
    ILMU --> Validate[Validate wording and log returned AI candidates]
    ILMU -->|Unavailable or unusable reply| Local
    Local --> Choose[Tap a sentence to speak]
    Validate --> Choose
    Choose --> Speak[Stay on suggestions and repeat or stop]
    Choose --> Edit
    Choose --> Feedback[Optional remembered rejection or correction]
    Feedback --> Local
    Quick[Quick Needs] --> Speak
    Attention[Call for Attention] --> Chime[Local chime]
```

The AI and offline paths share Java validation and the existing Hybrid engine. V1 offers at most three distinct reviewable sentences. The local hybrid engine uses rules and phrases. There is no separate local generative model enabled. Broader offline entries must match the entire input to a reviewed alias and avoid added specifics. Uncertain wording stays visible and editable. A user can answer a reviewed clarification, choose a Quick Need, or show their original words.

Feedback is scoped to the current fictional profile and conversation partner. An optional correction can be suggested for the same wording. A remembered rejection alone can hide only that exact candidate for the same input. Undo deletes the same saved decision using its receipt, including after a newer request. Temporary dismissals stay in the current browser visit. **Settings → Personal details** can clear saved details and remembered feedback separately. To offer a familiar phrase, explicitly save both the phrase and its exact trigger. Other optional profile fields are retained for the communicator to review and edit.

## Team review

| Area | Reused implementation and V1 change |
|---|---|
| UI and speech | `v1/` copies the original V1 HTML, CSS and controls. V1 Talk uses browser MediaRecorder and the Java ILMU ASR route. Playback uses the consented ILMU voice or matching device speech. The Web Audio chime remains local. The earlier browser recognizer remains in the teammate GUI and in the V1 Git history. |
| Role B and Hybrid | Existing `AIHelper.forHybrid`, provider model, transport, validation, and display-log format. V1 filters a detected Malay request that becomes a first-person action before logging. `HybridEngine.answerChoices` exposes reviewed either-or replies without changing routing. |
| Role C and offline | Existing Hybrid exact library, urgency checks, saved phrases and D11 `OfflineSuggestions`. V1 adds a reviewed subset of whole-input phrasebook matches and an exact direct-help path. `CommunicationRules` now recognizes the shared `OTHERS` code for feedback. |
| Roles A and D web bridge | The Java server adds an opt-in loopback mode. `BrowserV1` reuses `FeedbackManager`, `BrowserRecords` and `FileManager`. Other launch modes and existing endpoint shapes remain available. |
| Storage | V1 stores one supplemental profile row and uses existing feedback rows distinguished by an `FV` receipt prefix. No text file format or migration is required. |

V1 form endpoints use URL-encoded POSTs, the existing origin check and a same-origin session cookie. The speech route accepts a binary recording. These endpoints are available only in V1 mode.

| Action | Contract |
|---|---|
| `v1-transcribe` | GET reports availability. POST accepts one audio clip with the same-origin session cookie and an explicit audio consent header. Returns only the transcript for editing. See the [speech integration and live test report](V1_ILMU_ASR.md). |
| `v1-speak` | GET reports availability of online speech. POST requires the local session, a separate speech-consent header, `text` and `language` (`en`, `ms`, `zh` or `auto`). Optional `voicePreference` accepts `male` or `female`. Returns one WAV for the selected text with no caching. See [V1 text-to-speech](V1_TTS.md). |
| `v1-suggest` | Pass `partner`, `keywords`, a UUID `turn`, optional `language` and `interfaceLanguage`, and `online`. An optional `offerOnline=true` asks Java whether an online result may help if local suggestions are unavailable. That check makes no provider request. The original hybrid result fields are supplemented by `assistance`, `offerOnline`, and at most two `answers`. The caller may use its own wording if there are no candidates. |
| `v1-cancel` | Pass the UUID `turn`. Prevents a canceled turn from publishing when Java sees the cancellation before publication. A response that Java already published can already be in its display log. |
| `v1-profile` | Read with an empty body. Use `save=true` with optional `name`, `people`, `routines`, `phrase`, `trigger`, `preferences`, or use `clear=true`. Phrase and trigger are confirmed together. |
| `v1-reject` | Pass `partner`, the current `request` token, original candidate `index`, a client-generated UUID `receipt`, explicit `remember=true`, and optional `reason` or `correction`. Retrying the same saved receipt is idempotent. |
| `v1-undo` | Pass `partner` and the receipt. Removes the corresponding saved rejection and its personalization effect. Safe to retry. |
| `v1-feedback` | Pass `partner` to count saved V1 feedback or add `clear=true` to remove it for that conversation. |

[UX refinement and verification](V1_UX_REFINEMENT.md) · [Earlier integration results](V1_TEST_REPORT.md)
