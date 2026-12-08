# MyWords V1 integration

The [Gemini ASR guide](V1_GEMINI_ASR.md) covers the current local integration and manual testing. The [earlier release handoff](V1_FINAL_RELEASE.md) records the baseline UX, ILMU speech integration, and its combined-build evidence.

The current submission uses GitHub `main` at `6b6b15f36aef2691ffb722a348fc0a5b18782e97` (8 December 2026 MYT). This is later than the historical baseline at `793ebdf` described in earlier integration notes and later than the separate `ac43b1a` freeze record. The V1 screens retain their styling, pictograms, layout and motion, with interaction panels for microphone state, online permission, clarification and saved feedback.

The current onboarding preview is on `feature/v1-final-integration`. Visual approval of Welcome and Setup is pending.

## Run locally

Use JDK 17 or newer on macOS or Linux. From the integration repository root, run one of the following commands.

```sh
./run-v1.sh
./run-v1.sh --offline
```

Open [MyWords V1](http://127.0.0.1:18120/). The optional last argument overrides the port. Keep the Java process running while using the page. Browser appearance and language settings belong to the browser origin. Keep the same address and port when testing whether they persist.

Choose **Try Demo** from Welcome. Account sign-in is a display-only prototype. On Setup, make separate choices for **AI sentence assistance** and **Natural Malaysian voice**. Both choices are remembered for the browser profile and app address. Returning users with both choices skip Setup. Change them in **Settings → Personalization**. V1 checks reviewed local phrases first and can ask ILMU for further suggestions when AI is allowed. Try a fictional input such as `printer, paper`. If the computer is offline, ILMU fails, or there is no configuration, the app keeps local phrases and the communicator’s own words available. The `--offline` option disables provider calls for the whole server. The existing `--ilmu` option explicitly requires a readable configuration file.

For Talk, follow the [Gemini ASR activation and privacy requirements](V1_GEMINI_ASR.md), allow AI sentence assistance and use a browser with microphone access and AudioWorklet support. Your browser may ask for microphone access when you first tap Talk. Tap **Stop talking** when ready. MyWords finds sentences automatically after recognition. Tap a sentence to speak it, or choose **Edit** beside the heard words to correct them or speak your own words. Type remains available if AI is declined. Voice permission applies independently to sentence playback and ordinary Quick Needs. Matching installed voices provide device fallback. The **Use my words**, Quick Needs and on-screen sentence controls remain available when speech services fail. [Transcript refinement](V1_TRANSCRIPT_REFINEMENT.md) · [TTS setup](V1_TTS.md)

## ILMU configuration

Copy the checked-in [configuration example](../config.example.txt) to `config.txt` in this checkout. The launcher and Java transport read it locally. ILMU requires no environment variables. Gemini Talk uses the server-side `GEMINI_API_KEY` environment variable. The older hosted launcher has separate environment settings and remains its own deployment path.

| Setting | Value or purpose |
|---|---|
| `AI_ENDPOINT` | `https://api.ilmu.ai/v1/chat/completions` |
| `AI_MODEL` | `ilmu-mini-v3.3` |
| `AI_API_KEY` | Enter your ILMU credential in the local ignored file |
| `CONNECT_TIMEOUT_MS` | Use the template value. The hybrid adapter caps it at 3,000 ms |
| `READ_TIMEOUT_MS` | Use the template value. The hybrid adapter caps socket inactivity at 5,000 ms |
| `MAX_RESPONSE_BYTES` | Use the template value. The hybrid adapter caps replies at 32 KiB |

The local `AI_MODEL` setting continues to control Transcript Refinement and legacy text calls. V1 Hybrid sentence generation and verification each select `ilmu-v3.1` explicitly. See [C2 integration and checks](V1_C2_INTEGRATION.md).

With AI permission, Talk sends the recording through Java to ILMU for speech recognition. Eligible transcripts may be sent to ILMU for refinement. For sentence suggestions, ILMU may receive the submitted words and their resolved language. If deterministic checks leave eligible candidates, verification sends the original current text and those candidates with temporary position IDs. With voice permission, ILMU receives selected text for speech synthesis. Java stores display logs, optional local profile details and explicitly remembered feedback under the ignored `data/v1/` directory. V1 issues a separate fictional demo profile per browser using an opaque local cookie. Earlier shared demo profiles are not opened by the new entry. Browser profiles sharing the same cookie represent a single demo session. Use a fresh browser profile for a different public presenter and use fictional inputs. **Memory distinction:** sentences saved through the V1 browser phrasebook are in browser `localStorage`, support offline suggestions, and are not sent to the AI. Separately, the current Java backend can select scoped Java phrase/feedback records with `allowAIReuse=true` for a consented online prompt. The V1 rejection screen currently saves feedback with AI reuse off and has no per-record AI-reuse control. Therefore V1 does not expose a user action to opt new feedback into AI reuse. See [`V1_ROLE_C_MEMORY_INTEGRATION.md`](V1_ROLE_C_MEMORY_INTEGRATION.md).

## Communication flow

```mermaid
flowchart TD
    Talk[Talk] --> Speech[Browser PCM WAV → Java → Gemini ASR]
    Speech -->|Usable transcript| Java[Java V1 suggestion route]
    Speech -->|Missing or unclear words| Edit[Edit words or Talk again]
    Type[Type] --> Java
    Edit --> Java
    Java --> Safety[Wording safeguards and clarification checks]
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
    Urgent[Manual Urgent help] --> LocalAlert[Local alert and fixed spoken request]
```

The AI and offline paths share Java validation and the existing Hybrid engine. V1 offers at most three distinct reviewable sentences. The local hybrid engine uses rules and phrases. There is no separate local generative model enabled. Broader offline entries must match the entire input to a reviewed alias and avoid added specifics. Uncertain wording stays visible and editable. A user can answer a reviewed clarification, choose a Quick Need, or show their original words.

Quick Needs includes [manual Urgent help](V1_MANUAL_URGENT_HELP.md), which plays a fixed local message when the user taps it.

Feedback is scoped to the current fictional profile and conversation partner. An optional correction can be suggested for the same wording. A remembered rejection alone can hide only that exact candidate for the same input. Undo deletes the same saved decision using its receipt, including after a newer request. Temporary dismissals last through the active demo. **Settings → Personalization** can clear earlier saved details and remembered feedback separately whenever those records exist. Earlier familiar phrases can still appear on an exact match until the user clears the saved details.

## Team review

| Area | Reused implementation and V1 change |
|---|---|
| UI and speech | `v1/` copies the original V1 HTML, CSS and controls. V1 Talk records in the browser and uses the Java Gemini ASR route. Playback uses the consented ILMU voice or matching device speech. The Web Audio chime remains local. The earlier browser recognizer remains in the teammate GUI and in the V1 Git history. |
| Role B and Hybrid | The existing Hybrid prompt and transport. V1 uses v3.1 to generate and to verify deterministic survivors, then uses the existing ranking and display-log format. V1 filters a detected Malay request that becomes a first-person action before logging. `HybridEngine.answerChoices` exposes reviewed either-or replies without changing routing. |
| Role C and offline | Existing Hybrid exact library, saved phrases and D11 `OfflineSuggestions`. V1 validates health wording without automatic emergency routing. Reviewed exact help requests can appear as ordinary cards. `CommunicationRules` now recognizes the shared `OTHERS` code for feedback. |
| Roles A and D web bridge | The Java server adds an opt-in loopback mode. `BrowserV1` reuses `FeedbackManager`, `BrowserRecords` and `FileManager`. Other launch modes and existing endpoint shapes remain available. |
| Storage | V1 stores one supplemental profile row and uses existing feedback rows distinguished by an `FV` receipt prefix. No text file format or migration is required. |

V1 form endpoints use URL-encoded POSTs, the existing origin check and a same-origin session cookie. The speech route accepts a binary recording. These endpoints are available only in V1 mode.

| Action | Contract |
|---|---|
| `v1-transcribe` | GET reports availability. POST accepts one audio clip with the same-origin session cookie, saved AI permission and the explicit audio consent header. Returns text and refinement information for editing. See the [Gemini ASR integration guide](V1_GEMINI_ASR.md). |
| `v1-speak` | GET reports availability of online speech. POST requires the local session, a separate speech-consent header, `text` and `language` (`en`, `ms`, `zh` or `auto`). Optional `voicePreference` accepts `male` or `female`. Returns one WAV for the selected text with no caching. See [V1 text-to-speech](V1_TTS.md). |
| `v1-suggest` | Pass `partner`, `keywords`, a UUID `turn`, optional `language` and `interfaceLanguage`, and `online`. An optional `offerOnline=true` asks Java whether an online result may help if local suggestions are unavailable. That check makes no provider request. The original hybrid result fields are supplemented by `assistance`, `offerOnline`, and at most two `answers`. The caller may use its own wording if there are no candidates. |
| `v1-cancel` | Pass the UUID `turn`. Prevents a canceled turn from publishing when Java sees the cancellation before publication. A response that Java already published can already be in its display log. |
| `v1-profile` | Returns whether earlier saved optional details exist. Use `clear=true` to delete them. |
| `logout` | Ends the active demo session. Try Demo can resume the same profile with a newly issued session. Saved permissions, preferences and feedback are retained. |
| `v1-reject` | Pass `partner`, the current `request` token, original candidate `index`, a client-generated UUID `receipt`, explicit `remember=true`, and optional `reason` or `correction`. Retrying the same saved receipt is idempotent. |
| `v1-undo` | Pass `partner` and the receipt. Removes the corresponding saved rejection and its personalization effect. Safe to retry. |
| `v1-feedback` | Pass `partner` to count saved V1 feedback or add `clear=true` to remove it for that conversation. |

[UX refinement and verification](V1_UX_REFINEMENT.md) · [Earlier integration results](V1_TEST_REPORT.md)

## Onboarding review

- **Preview.** Open `#welcome` and choose **Try Demo**. A browser that still needs a decision can open `#setup` directly. Approval is pending for both screens. Both pages permit normal scrolling with small screens or large text.
- **Permission migration.** The app retains explicit Natural Malaysian voice choices from this browser. The earlier AI toggle was scoped to a visit that used a shared guest profile. The new private guest starts with AI undecided. Account sign-in has no editable credential fields, and Settings retains separate opt-ins for adaptive feedback.
- **Changes.** `v1/onboarding.js` and `v1/onboarding.css` contain the new views’ interactions and styles. `v1/index.html`, `v1/copy.js`, `v1/app.js`, `v1/services.js` and `v1/styles.css` connect the views and remove the three old in-app consent interruptions. `BrowserApp.java`, `BrowserRecords.java` and `BrowserMain.java` reuse the existing Java session and storage for isolated guests and enforce AI permission on new microphone requests. Existing local profile capacity still applies. The Java and browser regressions live in `V1BrowserChecks.java`, `V1SpeechChecks.java` and `tests/v1-ux-browser.mjs`.
- **Verification.** Six Java suites and 17 JavaScript checks passed. Chrome with isolated demo storage covered all four permission combinations, keyboard selection, cumulative dots, reduced motion, 390 × 752 defaults, 320 px dark largest text, returning entry, withdrawal, device fallback and the existing homepage. A separate Chrome run sent a synthetic Malay recording to live ILMU. It verified recognition, a separate online sentence generation request, the first Quick Needs playback using the default Male voice, and a live preview of both approved voices. Physical-device checks remain open.
- **Rollback.** The source checkpoint is `out/checkpoints/v1-before-onboarding-20261202-191245`. It records the original base commit and a binary patch for tracked changes, plus an archive of untracked changes. Restore into a separate directory using `git archive` for the recorded base, then apply `tracked.patch` and extract `untracked.tar.gz`. The restore was checked in a separate directory. The checkpoint excludes credentials and local demo data.

## Settings and consent review

- **Settings.** Text size, theme, app language and voice use native radio groups with one moving indicator per group. Suggestion language stays a dropdown. Reduced motion skips the slide. V1 no longer edits optional details. Previously saved details, their use in personalized suggestions, and the controls to clear details and remembered feedback are retained.
- **Consent and logout.** The two Allow labels share a two-cycle glow that stops after a selection in each group. Logout ends the active browser session, clears temporary communication and stops audio and recording. Try Demo resumes the same profile with its permissions and preferences. The Java server invalidates the earlier session so it cannot publish a pending reply.
- **Changes.** `v1/app.js`, `v1/services.js`, `v1/copy.js`, `v1/styles.css` and `v1/onboarding.css` contain the Settings, consent motion and browser handoff. `BrowserApp.java`, `BrowserRecords.java` and `BrowserV1.java` end and resume V1 sessions and keep optional details available only to existing personalization and deletion. The focused regressions are in `tests/v1-ux-browser.mjs` and `V1BrowserChecks.java`.
- **Rollback.** The verified source checkpoint is `out/checkpoints/v1-before-settings-20261202-194601`. Restore its recorded base, `tracked.patch` and `untracked.tar.gz` in a separate directory. Credentials and demo data are outside the checkpoint.
