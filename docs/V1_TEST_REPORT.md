# MyWords V1 test report

> **Baseline warning:** The dated results below test historical commit `793ebdf` and its integration work; they are not evidence for current submission `main` (`6b6b15f36aef2691ffb722a348fc0a5b18782e97`). Current-main checks must be recorded separately below. The older `ac43b1a` freeze results are also historical.

## Current submission evidence — `main` at `6b6b15f` (8 December 2026 MYT)

These checks were run against the selected current-main commit, not the historical baselines above:

| Check | Result | Limit |
|---|---|---|
| Compile all 76 Java source and test files with Java 17 | Passed | Compilation only does not establish live provider behavior. |
| 19 Java regression suites | Passed | Includes `RoleBAIChecks` (83 checks), `V1MemoryPromptChecks` (12 assertions), `RoleCLogicChecks` (8 groups), offline logic, and V1/browser HTTP suites. All fixtures were fictional; local HTTP tests used loopback. |
| 21 V1 JavaScript service/playback checks | Passed | Simulated services and audio; no live provider request. |
| Live Talk through Gemini | Not established on this submission commit | The historical freeze record's most recent live Talk result was HTTP 429; repeat against current `main` only with approved access. |
| Physical phone/tablet acceptance | Not performed | No physical device was available; microphone, speaker and mobile-browser checks remain open. |

No claim of successful current-main live Talk, physical-device operation, clinical benefit, or clinical validation is made.

1 December 2026, Malaysia time. Tests used fictional data. The baseline was GitHub `main` at `793ebdf`. The follow-up has a separate [transcript refinement benchmark](V1_TRANSCRIPT_REFINEMENT.md).

| Scenario | Result | Evidence |
|---|---|---|
| Baseline and compatibility | Passed | All eight original Java suites passed before and after integration. The AI suite ran from a temporary directory without credentials, and HTTP tests ran on loopback. All sources compiled with `javac --release 17`. |
| Online typed input and multilingual results | Passed | Chrome submitted four fictional English, Malay, Mandarin and Rojak inputs to real ILMU Mini v3.3. The V1 UI displayed 3, 1, 1 and 1 AI candidates respectively. Java logged six outputs. This is integration evidence from one input per language. |
| Online Talk with a successful transcript | Passed with synthetic speech | Chrome recorded WebM through MediaRecorder and a live ILMU response entered the editor. A Malay–English negation survived. Another browser recording lost the Malay suffix. Physical-microphone performance remains unverified. [ASR multilingual evidence](V1_ILMU_ASR.md) |
| Microphone denial and recognition interruption | Passed | Chrome denied microphone permission and V1 returned to editable Type with the waveform gone. With the Java process blocked from the internet, the real ASR attempt recovered to Type, local phrases, Quick Needs and Call for Attention. Mock tests covered unsupported browsers, disabled ASR, cancellation and over-limit transcript review. |
| Sentence selection and editing | Passed | Chrome selected a Java phrase, edited it, and displayed the exact edited text. The Speak action invokes the selected or edited text. |
| Speak and multilingual voices | Browser playback verified for one Malay sentence | Chrome reported successful playback for the edited Malay sentence in the ASR run. Mock voice tests verified exact text, locale and prevention of overlapping playback. Physical speaker audibility and the full device voice matrix remain unverified. |
| Individual rejection, Undo and Try again | Passed | Chrome saved a consented rejection, undid it and restored the card. Try again returned to editable words and submitted a new Java request. Java also tested Undo after a newer request, retained corrections after restart, and removal of the personalization effect. |
| Automatic online assistance | Passed | The V1 HTTP regression verified the first-use offer makes no provider call. Local phrases, local-only launch, and immediate-help input skip the offer. Once the communicator accepts, online-capable requests can use ILMU and provider failures still fall back. |
| No permission to remember | Passed | The Java regression verified zero records on a decline and verified that turning off sharing for a turn prevented the provider call. |
| Provider failure and invalid response | Passed | The Java HTTP suite exercised a failed provider, malformed response and canceled in-flight request using mock providers. Java produced local fallback and withheld canceled results. |
| No internet, local phrases and refresh | Passed | OS-level rules denied the Java process external network access while allowing localhost. A browser AI request fell back, the existing phrasebook offered porridge, and a page refresh could still retrieve it. Java and the browser ran on the same device. |
| Local persistence on restart | Passed | The V1 HTTP regression reopened FileManager and Java on the same data directory. The stored correction and profile trigger survived. Clearing them removed their effects. |
| Call for Attention and Quick Needs | Passed | Chrome reported the local chime and showed the full Water phrase without AI or external browser requests. Physical audibility was unverified. |
| Settings and accessibility | Passed | Chrome at 390 px verified dark mode, largest text, Malay interface text, no horizontal overflow, Java profile save and clear, and persistence on refresh. Original and integrated mobile screenshots were compared. The V1 stylesheet is byte-identical to the original, including reduced-motion rules and press animations. A physical tablet, screen reader and mobile device were unverified. |
| Meaning and urgent inputs | Passed for covered cases | Java covered negative English, Malay and Mandarin wording, contradictory water input, exact clarification replies, unsupported mixed-language phrases, chest pain, difficulty breathing and immediate help. Chrome displayed the original breathing request. A live Malay actor reversal was reproduced and filtered by a targeted regression. |

## Reproduce the automated checks

From the repository root with JDK 17+ and Node 22+:

```sh
checks_dir=$(mktemp -d)
find src tests -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d "$checks_dir"
cp src/mywords/hybrid/phrases.psv "$checks_dir/mywords/hybrid/"
for suite in mywords.logic.RoleCLogicChecks mywords.logic.OfflineChecks \
    mywords.hybrid.HybridChecks mywords.hybrid.DemoWordingChecks \
    mywords.hybrid.EmergencyDevelopmentChecks mywords.web.BrowserChecks \
    mywords.web.HybridBrowserChecks mywords.web.V1BrowserChecks mywords.web.V1SpeechChecks; do
  java -cp "$checks_dir" "$suite"
done
role_b_dir=$(mktemp -d)
(cd "$role_b_dir" && java -cp "$checks_dir" mywords.ai.RoleBAIChecks)
node --test tests/v1-services.test.mjs
```

The browser HTTP tests use temporary loopback sockets. The eight original suites recorded 83 AI assertions, 7 logic groups, 12 offline checks, 127 hybrid checks, 8 focused wording checks, 31 emergency checks, 36 hybrid HTTP checks and a passing legacy browser HTTP suite. The added V1 HTTP suite and all four V1 browser-service mock tests passed.

## Remaining limitations

- ILMU ASR requires an internet connection. It receives the entire clip without an interface-language hint. Some mixed-language phrases lose words or change script, so review matters. Natural human speech and physical microphone and speaker tests are pending. Local voice availability and Rojak pronunciation vary by device.
- An internet outage is supported while the Java process is running locally. If that process is stopped, an already-loaded page can still show Quick Needs and the user's words. A refresh requires restarting Java. V1 is a loopback demo and has no hosted offline cache.
- The real provider can return awkward wording. One English candidate in the run ended with “the row near the entrance which one?” The communicator still reviews every sentence. The limited live sample does not establish multilingual or clinical reliability.
- Existing emergency cue coverage remains incomplete. The earlier [Hybrid demo evaluation](../evaluation/DEMO_REPORT.md) records missed severe bleeding, gas and fire examples. The new exact help path and regressions cover specific cases only. Use fictional internal testing pending wider language and safety verification.
- The current V1 data scope is one local fictional demo communicator, shared by tabs using this Java instance. The V1 profile and feedback stay on this device. Branch review by the affected teammates remains pending.

[Setup, configuration and shared contracts](V1_INTEGRATION.md)
