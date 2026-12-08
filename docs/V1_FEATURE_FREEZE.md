# MyWords V1 feature freeze and team handoff

> **Historical baseline, not the current submission build.** This record selects `ac43b1a` and tag `mywords-v1.0.0`. The team chose current `main` (`6b6b15f36aef2691ffb722a348fc0a5b18782e97`, 8 December 2026 MYT) for the submission. The test results and limitations below describe the historical `ac43b1a` baseline only; see [`V1_TEST_REPORT.md`](V1_TEST_REPORT.md) for current-main evidence.

**3 December 2026, Malaysia time** · Universiti Malaya WIX1002 FOP Hackathon, Track 3 Healthcare

The selected runtime is **`ac43b1af4ad431abf3b428687958898df618759b`**. The local release branch is `release/mywords-v1` and the annotated tag is `mywords-v1.0.0`. The release commits this handoff, the architecture diagram, and the archived comparison evidence on top of the selected implementation. MyWords is a student communication aid prototype for fictional demonstrations. It has no clinical validation.

Feature development is closed. Model comparisons, fine-tuning, prompt optimization, safety-rule adjustments, vocabulary expansion and new features are outside this freeze. Reopen feature development only if the team advances to the competition’s final stage and decides to proceed. Finishing the pending Talk check requires no runtime changes.

## Architecture and components

[Open the V1 AI architecture diagram](V1_AI_ARCHITECTURE.html).

| Component | Frozen behavior |
| --- | --- |
| Browser GUI and Java backend | The browser handles the approved Type, Talk, Heard/Edit, Suggestions, Use my words, Quick Needs, Urgent help, Call for attention, personalization and playback controls. Java owns routing, domain validation, AI transport, records and text persistence. The communicator reviews the wording and initiates playback. |
| Gemini ASR, Configuration C | Java sends a single mono 16 kHz, 16-bit PCM WAV of up to 90 seconds per Stop to `gemini-3.5-transcribe`. The request uses verbatim mode, `en-GB`, `ms-MY` and `cmn-Hans-CN` language hints, 16 reviewed vocabulary terms and `store: false`. An unavailable service returns to Type and Quick Needs. [Configuration C](V1_GEMINI_ASR.md) |
| Malaysian Vocabulary Bank | Java uses the reviewed `v1/malaysian-vocabulary.psv` for scoped spellings and protected wording. It supplies the reviewed ASR hints and narrowly checks transcript, typed and generated terms. A term in an unrelated context or protected name stays as entered. [Vocabulary and protection](V1_TRANSCRIPT_REFINEMENT.md) |
| Transcript refinement | For an eligible Talk transcript, a deterministic correction or one bounded `ilmu-mini-v3.3` request can review a single bank replacement. Java applies only the approved span. The model receives transcript text and the scoped replacement, and returns `correct`, `keep` or `review`. Raw wording remains recoverable. [Transcript refinement](V1_TRANSCRIPT_REFINEMENT.md) |
| Language routing | The existing script and lexical cues route current wording to English (`en-MY`), Bahasa Malaysia (`ms-MY`), Mandarin (`zh-MY`) or rojak (`my-mix`). Hybrid uses the resolved mode to preserve local terms and mixed scripts. Speech has its own language hints and automatic mode for mixed or uncertain text. [Code-switching](V1_CODE_SWITCHING.md) |
| ILMU v3.1 Hybrid Generation | Java tries applicable local routes first. For an eligible, current, consented turn it sends current wording and language mode to `ilmu-v3.1` once. Structured output can propose suggestions or request clarification or fallback. [Generation and verification wiring](V1_C2_INTEGRATION.md) |
| Three-level controlled intent expansion | Eligible everyday wording can yield one faithful direct completion, one optional practical request, and a second optional request with a different practical goal. The direct completion must survive for its optional requests to appear. Sensitive or uncertain inputs take the conservative path. [Intent expansion](V1_INTENT_EXPANSION.md) |
| Deterministic guardrails and conditional semantic verification | Java checks the response shape, explicit facts and anchors, negation, actor, timing, quantities, script, and sensitive wording before verification. If any candidates qualify, one `ilmu-v3.1` call sees the original current text and eligible candidates with position IDs. Only validated PASS decisions continue to deduplication, ranking and the local display log. Invalid or unavailable verification falls back. Consent and current turn are checked around provider calls and publication. [C2 verification](V1_C2_INTEGRATION.md) |
| Adaptive Personalization | Local, consented, exact-input corrections and rejection preferences can change suggestions for that input. Familiar phrases use an explicit trigger. The session can dismiss or undo a rejection. Java’s local persistence supports retrieval and clearing remembered data. |
| Offline Intelligence | Java offers matching saved phrases, reviewed phrases and clarification where appropriate. Type, Edit and Use my words remain available with the Java server running. Quick Needs, bundled Urgent help clips and the attention chime are local. |
| ILMU TTS | With separate voice permission, Java sends selected text to `ilmu-tts-v2.1` and streams the returned WAV to the browser for playback. Male `voice_2` and female `voice_4` use 0.85×. A compatible installed device voice can play at 0.88× if online speech is disabled, slow or unavailable. The chosen text remains visible. [Voice and playback details](V1_TTS.md) |

## Teammate setup and launch

Use JDK 17 or newer, a modern Chrome or Edge browser, and a writable local checkout. Run the launcher from the repository root on macOS or Linux. On Windows, use a POSIX shell such as Git Bash with `java` and `javac` on PATH. The app serves the HTML and assets itself and needs no frontend build. Keep the Java terminal open and use the same browser profile and address for any persistence check.

After the tag is made available through an approved handoff, check it out in a separate worktree. Start in offline mode so the evaluator can open the GUI without credentials.

```sh
git worktree add --detach ../MyWords-V1 mywords-v1.0.0
cd ../MyWords-V1
./run-v1.sh --offline 18120
```

Open [http://127.0.0.1:18120/](http://127.0.0.1:18120/). Choose **Try Demo** and review the two permissions. Open **Type**, enter `porridge`, choose **Find suggestions**, then try **Edit** and **Use my words**. Browser/device audio depends on installed voices.

For the ILMU Type, generation, verification and TTS demo, copy `config.example.txt` to ignored `config.txt` and fill in the settings locally. Stop the offline server first, then run:

```sh
./run-v1.sh --ilmu 18120
```

| Setting | Requirement |
| --- | --- |
| `AI_API_KEY` | ILMU secret in local `config.txt`. Use the team's approved access. |
| `AI_ENDPOINT` | `https://api.ilmu.ai/v1/chat/completions` in `config.txt`. |
| `AI_MODEL` | `ilmu-mini-v3.3` in `config.txt` for refinement and legacy text calls. V1 generation and semantic verification select `ilmu-v3.1` in Java. |
| `CONNECT_TIMEOUT_MS`, `READ_TIMEOUT_MS`, `MAX_RESPONSE_BYTES` | In `config.txt`, keep the template values `5000`, `15000` and `65536`. Individual Java adapters enforce their own caps. |
| `GEMINI_API_KEY` | Optional environment variable for Configuration C, supplied privately in the launch shell for permitted testing or a demo cleared by the organiser. Use the approved billing-disabled project. |
| `PORT` | The V1 launcher clears this hosting variable and uses the port argument. Setting `PORT` when calling `BrowserMain` directly selects the legacy hosted mode. |

To check live Talk, start a new Java process from a shell that already has an approved `GEMINI_API_KEY` exported. The explicit Gemini flag arms Talk. Use `--trace` only on loopback with fictional inputs when collecting test evidence.

```sh
./run-v1.sh --ilmu --approved-gemini-demo 18120
```

Read the Google and ILMU disclosures and grant AI sentence assistance for this visit. Grant microphone access when prompted. Say a fictional line such as “The lamp on the desk is too bright,” press **Stop talking**, verify **Heard** and adjust it if needed. Check the resulting suggestions and play a selected line using the separately enabled **Natural Malaysian voice**. To collect evidence, add `--trace` before the port and check the local `v1-transcribe` and `v1-suggest` responses for HTTP 200, the Gemini trace, correct transcript/route, and any semantic verdicts.

## Final verification

Java was compiled on macOS with JDK 27 and `--release 17`. JavaScript ran on Node 24 and the browser checks ran on desktop Chrome 158. Live tests used fictional text and generated speech.

| Check | Result on `ac43b1a` |
| --- | --- |
| Java backend | **18 of 18 suites passed**. Coverage includes local HTTP, Configuration C wire format and failure handling, refinement, semantic validation and fallback, intent expansion, invalid inputs, storage, scoped memory, restart, and TTS transport. |
| Browser services | **21 of 21 JavaScript tests passed** with simulated transports and audio. |
| Offline Chrome journey | **15 of 15 groups passed**, including Type, Talk recording and Stop with stub ASR, Suggestions, Edit, Use my words, Quick Needs, settings, offline recovery and playback control. |
| Live Type and Suggestions | “The lamp on the desk is too bright” produced an ILMU generation payload with three candidates. Java accepted all three for review, the verifier kept the direct sentence and the request to dim the lamp, and it rejected the request to turn it off. Chrome displayed the two kept cards, and both were in the local AI display log. |
| Live TTS, Edit and Use my words | Chrome sent the selected card and then the exact edited text “Could you dim the desk lamp, please?” to ILMU. Both WAV replies were HTTP 200, decoded to non-silent audio and played to completion through native Web Audio. Use my words made no extra generation request. |
| Live Talk | Chrome recorded a synthetic mic fixture and uploaded one clip per check. Both the initial check and a follow-up returned **Gemini HTTP 429** (project quota or rate limit). MyWords returned HTTP 503 to the UI, reopened Type and made no suggestion request. Live transcription and the successful Talk → Heard → Suggestions path remain **pending quota recovery**. The default injected-audio harness stopped before upload on this host, so the result-bearing check used Chrome’s built-in file-backed synthetic mic. |
| Physical devices | Physical microphone, speaker listening and Android/iPhone acceptance are pending. [Mobile UAT checklist](V1_MOBILE_UAT.md) |

After Gemini quota recovers, repeat the live Talk launch and walkthrough above with privately supplied approved credentials. The temporary evaluation credential has been removed. Record successful transcript, Heard/edit, suggestions or the expected local route, and playback. Keep billing disabled and retain Configuration C. Google applies limits per project. Confirm the active quota window in AI Studio. [Gemini rate limits](https://ai.google.dev/gemini-api/docs/rate-limits)

To reproduce the offline groups, run the following from the repository root. The Java suites that bind local HTTP test ports and the browser harness need loopback networking. The Chrome harness uses the standard macOS path by default. Set `CHROME` to the executable path on other machines.

```sh
checks_dir=$(mktemp -d)
empty_dir=$(mktemp -d)
find src tests -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d "$checks_dir"
cp src/mywords/hybrid/phrases.psv "$checks_dir/mywords/hybrid/"
for source in tests/mywords/*/*Checks.java; do
  suite=${source#tests/}
  suite=${suite%.java}
  suite=$(printf '%s' "$suite" | tr / .)
  if [ "$suite" = mywords.ai.RoleBAIChecks ]; then
    (cd "$empty_dir" && java -cp "$checks_dir" "$suite") || exit 1
  else
    java -cp "$checks_dir" "$suite" || exit 1
  fi
done
node --test tests/*.test.mjs
# In a separate terminal, first run ./run-v1.sh --offline 18180.
node tests/v1-ux-browser.mjs http://127.0.0.1:18180
```

### Accepted comparison evidence

The archived [final generation comparison](../evaluation/v1-freeze/generation-comparison-ac43b1a.json) covers eight fictional Type cases per arm. ILMU v3.1 produced eight generation batches and 14 verified suggestions, with three-card results on three cases. Median times were 872 ms generation, 913 ms verification where recorded, and 1,653.5 ms end to end. The Gemini 3.8 Flash arm produced zero usable generation batches (seven HTTP 503 responses and one timeout). The comparison established an availability difference on this run. Gemini wording quality could not be assessed. The freeze uses the accepted ILMU result from this archived run. [Earlier intent expansion evaluation](V1_INTENT_EXPANSION.md) · [Earlier integration evaluation](V1_FINAL_RELEASE.md)

## Known limitations

- **Rojak semantic reconstruction.** ASR can omit or transliterate mixed-language words. Sparse Han/Latin fragments such as `很饿 roti canai` can lose script in raw generation or fall back. Review the wording or use the original.
- **Language routing.** Short, unfamiliar or mixed wording can route to the wrong mode or sound unnatural. Code switching and pronunciation vary with the provider and the installed voice.
- **False rejection and unsupported assumptions.** Conservative guards and the verifier can reject reasonable alternatives, including a faithful completion. Occasionally a displayed suggestion can still make an unsupported assumption. Review the exact wording before speaking it.
- **Variable suggestion counts.** A turn can show zero to three cards. Local matches, ambiguity, failed direct completions, duplicate options, rejected candidates and provider failures all affect the count.
- **Availability and rate limits.** Talk needs Gemini, online sentences need ILMU, and Natural Malaysian voice needs ILMU TTS. Network timeouts, quota, provider model access or service outages can remove online functionality. The local Java server is required for Java-backed offline suggestions. Device playback depends on installed compatible voices.
- **Prototype scope.** Local memory is based on explicit feedback and exact triggers. It does not generalize across wording. Mixed-language and safety-sensitive cues have gaps. Audio transport tests establish digital playback only. Use this prototype for fictional communication demos.

## Privacy and competition eligibility

- Use fictional text, scripted audio and fictional profiles. The Talk disclosure identifies Google, and AI assistance and Natural Malaysian voice identify the relevant ILMU text transmissions. Only the communicator decides which wording to use and whether to remember feedback. MyWords holds recordings and returned TTS WAVs in memory. Gemini’s `store: false` request does not change Google’s free API data-use terms. Google can use unpaid API input and output for service improvement and human review. [Gemini API terms](https://ai.google.dev/gemini-api/terms) · [V1 privacy flow](PRIVACY.md#v1-talk-recording)
- The current online generation and verifier calls receive current wording and scoped candidate data. The current V1 path keeps stored feedback and profile details local. Final AI candidates prepared for display are logged in `data/v1/ai_log.txt`. Keep `config.txt`, keys, environment files, private recordings, browser exports, runtime text files and logs out of Git, screenshots and submission archives. Use the tracked placeholder and sanitized fictional sample data. Stop the demo server when finished.
- Competition runtime permission for Google Gemini remains unconfirmed. Obtain written organiser confirmation before enabling Gemini for judging or distributing an enabled demo. Confirm the required credentials mechanism and AI disclosure as part of that decision. Keep Talk disabled in the judging launch unless permission is recorded. Type and the consented ILMU route can be demonstrated independently. [Official WIX1002 event](https://hackathon.ilmu.ai/competitions/3)
- The event requires a team of four from the same OCC, compulsory UM SiswaMail registration and one track. MyWords is Track 3 Healthcare and addresses SDG 3, with SDG 10 as a secondary alignment. The public event description gives **10 December 2026, 11:00 PM** and identifies the hackathon portal plus Spectrum or the lecturer’s specified course platform. Confirm the authenticated submission page in Malaysia time. The event describes four submissions, while the lecturer PDF lists three (source ZIP, report and 5–7 minute video). The announcement requires Scanner and at least ten Java classes. Keep the existing Scanner menu alongside the GUI while the lecturer reconciles these requirements and confirms the fourth item. [Official WIX1002 event](https://hackathon.ilmu.ai/competitions/3) · [Lecturer requirements](REQUIREMENTS.md) · [Open questions](OPEN_QUESTIONS.md)

## Deployment and rollback

- **V1 deployment:** use the loopback launcher with the entire `v1/` directory, Java sources and phrasebook resources present. Allow outbound HTTPS to ILMU and, where approved, Gemini. The offline path works without outbound HTTPS. Keep each demo’s writable `data/v1/` separate and retain it only as authorized. Restart the Java process to recover the demo session pool if it reaches its 20-session cap.
- **Device demos:** use Android USB loopback forwarding or an approved private HTTPS relay for iPhone access, with a trusted certificate and test authentication. Keep the Java origin checks and use fictional data. The checked-in Dockerfile and `deploy-start.sh` launch the legacy hosted UI and omit V1 assets. They are unsuitable as-is for a V1 deployment. Hosted V1 and a public multi-user service are outside this release. [Private mobile setup](V1_MOBILE_UAT.md)
- **Restore exact runtime:** stop Java and open a clean worktree with `git worktree add --detach ../MyWords-V1-runtime ac43b1a`. Launch it as above using separate runtime data.
- **Earlier comparison baselines:** `87cd795` precedes the final optional-goal distinction, `86b5c99` precedes controlled expansion, and `a7075ee` is the earlier ILMU-ASR checkpoint. These are historical references for local investigation. The accepted V1 provider configuration stays fixed.
- **Experiment retention:** development branches and worktrees remain intact, including `feature/v1-intent-expansion`, `experiment/gemini-asr-evaluation`, `experiment/v1-semantic-reconstruction`, `experiment/v1-c2-multilingual-completion` and `experiment/generation-quality-v2`. Preserve the evaluation directories and unpublished evidence in their original locations for possible V2 work. The archived final generation evidence is also included here. The temporary Gemini evaluation key file was removed. Release refs are local and await explicit approval before any push or merge.
