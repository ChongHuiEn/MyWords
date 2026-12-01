# MyWords V1 test report

1 December 2026, Malaysia time. Tests used fictional data. The baseline was GitHub `main` at `793ebdf`.

| Scenario | Result | Evidence |
|---|---|---|
| Baseline and compatibility | Passed | All eight original Java suites passed before and after integration. The AI suite ran from a temporary directory without credentials, and HTTP tests ran on loopback. All sources compiled with `javac --release 17`. |
| Online typed input and multilingual results | Passed | Chrome submitted four fictional English, Malay, Mandarin and Rojak inputs to real ILMU Mini v3.3. The V1 UI displayed 3, 1, 1 and 1 AI candidates respectively. Java logged six outputs. This is integration evidence from one input per language. |
| Online Talk with a successful transcript | Unverified | Chrome started native recording with a synthetic WAV microphone source, then reported no words captured. The mock recognizer passed final-text and editable-transcript boundary checks. A successful real transcript and physical microphone remain unverified. |
| Microphone denial and recognition interruption | Passed | Chrome denied microphone permission and V1 returned to editable Type input with the waveform gone. The actual synthetic stream with no transcript also returned to the editor. Mock tests covered unsupported browsers, offline recognition, cancellation callbacks and over-limit transcript review. |
| Sentence selection and editing | Passed | Chrome selected a Java phrase, edited it, and displayed the exact edited text. The Speak action invokes the selected or edited text. |
| Audible Speak and multilingual voices | Unverified | The real Chrome run returned “Voice unavailable” and the sentence stayed visible. Separate mock voice tests verified text, locale, start and finish callbacks, and prevention of overlapping playback. Device audio and multilingual voice availability need a headed browser with voices installed. |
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
    mywords.web.HybridBrowserChecks mywords.web.V1BrowserChecks; do
  java -cp "$checks_dir" "$suite"
done
role_b_dir=$(mktemp -d)
(cd "$role_b_dir" && java -cp "$checks_dir" mywords.ai.RoleBAIChecks)
node --test tests/v1-services.test.mjs
```

The browser HTTP tests use temporary loopback sockets. The eight original suites recorded 83 AI assertions, 7 logic groups, 12 offline checks, 127 hybrid checks, 8 focused wording checks, 31 emergency checks, 36 hybrid HTTP checks and a passing legacy browser HTTP suite. The added V1 HTTP suite and all four V1 browser-service mock tests passed.

## Remaining limitations

- Successful real speech recognition and audible text-to-speech still require a device check. Browser recognition may depend on internet access and processes one language setting per recording. Local voice availability and natural Rojak pronunciation vary by device.
- An internet outage is supported while the Java process is running locally. If that process is stopped, an already-loaded page can still show Quick Needs and the user's words. A refresh requires restarting Java. V1 is a loopback demo and has no hosted offline cache.
- The real provider can return awkward wording. One English candidate in the run ended with “the row near the entrance which one?” The communicator still reviews every sentence. The limited live sample does not establish multilingual or clinical reliability.
- Existing emergency cue coverage remains incomplete. The earlier [Hybrid demo evaluation](../evaluation/DEMO_REPORT.md) records missed severe bleeding, gas and fire examples. The new exact help path and regressions cover specific cases only. Use fictional internal testing pending wider language and safety verification.
- The current V1 data scope is one local fictional demo communicator, shared by tabs using this Java instance. The V1 profile and feedback stay on this device. Branch review by the affected teammates remains pending.

[Setup, configuration and shared contracts](V1_INTEGRATION.md)
