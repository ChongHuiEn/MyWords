# MyWords V1 C2 integration handoff

The approved C2 integration is on local branch `feature/v1-c2-integration`. It is based on the full recoverable pre-integration snapshot `checkpoint/v1-pre-c2-2026-12-03` at `5a9c6dc1907dd2f250e07a0e1337060becf57e42`. That snapshot includes the 38 tracked and untracked project changes present in the original V1 checkout. The original `feature/v1-final-integration` checkout retains its pending edits. Local credentials, runtime communication data and generated output remain outside Git.

## Runtime behavior

1. V1 tries the existing local route first. An online request requires the current profile's AI permission and the turn's online choice.
2. The Java backend sends the existing Hybrid prompt to `ilmu-v3.1`. The original V1 Hybrid generation system prompt and the validated verifier system prompt were checked against their recorded versions.
3. Java parses the generated batch and applies the existing candidate checks. The timing check now treats `明早` and `明天早上` as the same ordered anchor. It still checks timing counts and order.
4. If any candidate is eligible, one `ilmu-v3.1` verification request sends the original current wording, eligible candidate texts and their positions. Java requires a complete reply and checks each candidate ID. Only PASS preserves eligibility. The verifier does not write replacement sentences.
5. The backend applies the existing deduplication, ranking and local card rules. It logs any final AI cards before displaying them. Clarifications and local, invalid or fully withheld batches do not call the verifier. Existing local ranking or feedback can still remove candidates after verification.
6. Java checks the session, profile consent, revision and partner before generation, before verification and before publishing. Logout, consent changes, newer turns and Talk again invalidate pending replies. Transport failure, timeout, invalid or incomplete judgments and all-rejected batches preserve the usual fallback. Edit, Use my words, Quick Needs and other independent controls remain on the existing UI.

V1 generation and verification select `ilmu-v3.1` explicitly. Local `AI_MODEL` still controls the existing Transcript Refinement and legacy text calls. ASR, TTS, voice types and speeds, consent settings, personalization, and offline phrases keep their existing configuration. See [V1 configuration](V1_INTEGRATION.md) and [V1 privacy](PRIVACY.md).

## Files in the integration commit

| Path | Change |
| --- | --- |
| `src/mywords/ai/AIHelper.java` | V1-only v3.1 generation and verifier calls through the existing ILMU HTTPS transport. Legacy configuration stays in place. |
| `src/mywords/ai/AIResponseParser.java` | Strict verifier envelope, schema, field, model and per-candidate ID checks. Only decisions reach the caller. |
| `src/mywords/ai/SemanticVerifier.java` | Exact validated verifier prompt, 450-token cap and quoted input and candidates. |
| `src/mywords/hybrid/HybridEngine.java` | Filters eligible candidates before optional verification and preserves final candidate order and ranking. |
| `src/mywords/hybrid/Text.java` | Exact two-form Mandarin timing-anchor correction. |
| `src/mywords/web/BrowserApp.java` | Consent and stale-turn guards around the second call. Keeps provider I/O outside the session lock and retains existing fallbacks. |
| `src/mywords/web/BrowserMain.java` | Wires C2 only to the local V1 online suggestion path. |
| `tests/mywords/ai/SemanticVerifierChecks.java`, `tests/mywords/hybrid/TimingAnchorChecks.java` | Parser safety and all 18 timing cases. |
| `tests/mywords/web/V1SemanticVerificationChecks.java`, `tests/mywords/web/V1BrowserChecks.java` | Candidate filtering, consent, failure and stale-turn coverage, plus the existing V1 regression suite with a fake verifier. |
| `docs/PRIVACY.md`, `docs/V1_INTEGRATION.md`, `docs/V1_FINAL_RELEASE.md`, this handoff | Consent scope, launch configuration and review evidence. |

## Verification on 3 December 2026 MYT

- Compiled all Java sources and tests with `--release 17`. All 16 functional Java test entry points passed. These include 153 Hybrid, 18 Mandarin timing, 83 Role B and 71 Transcript Refinement assertions, as well as V1 HTTP, speech, playback, offline, feedback and privacy checks. The new HTTP checks cover candidate IDs, conditional skip, malformed and incomplete batches, synthetic network and timeout failures, a newer request, Talk again, consent withdrawal/re-enable and logout.
- A no-network replay through the integrated request handler matched all 25 recorded results (24 held-out cases and the saved Mandarin timing case) and all 21 verifier decisions.
- All 18 JavaScript checks passed. The existing Chrome harness passed 15 groups against the isolated V1 backend, including real Java suggestions after a stub ASR reply, Type and Talk, original wording, edit, selection, device playback, Quick Needs, urgent audio, settings, personalization/feedback, and session cleanup.
- Four live, consented V1 Type requests returned verified AI cards and logged the four final suggestions. Each case used fictional text and the standard local V1 server entry point. The client measured from the loopback HTTP request to receipt and parsing of the final JSON below.

| Language | Verified live card | Loopback time |
| --- | --- | ---: |
| English | Please tell the driver my uncle already paid, then ask him to stop at the side gate after four. | 1,333 ms |
| Malay | Bagi dua mangkuk sup, tak nak lada. | 943 ms |
| Mandarin | 请提醒姐姐明早带钥匙，也跟她说我今晚不回家。 | 1,038 ms |
| Rojak | Can you tolong pass 那个 green tray, bukan yang dekat sink? | 944 ms |

The live sample had a **991 ms median** and a descriptive **1,245 ms p90**. It includes both provider calls and loopback backend overhead. Browser rendering, Talk-to-Suggestion time, live microphone audio, physical phones and live speaker playback were outside this smoke test. All final suites and smoke cases passed. One Role B rerun stopped at its isolation guard after the local configuration link was added. It passed from temporary storage with a test-owned configuration. Physical-device and manual approval remain open.

The smoke test made eight provider calls, one generation and one verification per turn, with no retry. Comparable same-input usage from the earlier ledger gives an estimated **RM0.01623 including SST**. A conservative uncached upper estimate of **RM0.38722** uses 8,704 input tokens per call, generation and verification caps of 800 and 450, and published rates. Actual token and account charges for these smoke requests were unavailable from the V1 API. No additional credits were purchased. [ILMU PAYG rates and SST](https://console.ilmu.ai/pricing)

## Limitations and release status

In the held-out validation, three faithful symptom reconstructions were withheld by the existing wording check, and two partially faithful alternatives passed the verifier. Complex code-switching and fragmented speech recognition remain imperfect. Verification can make mistakes. Slow sequential provider calls can exceed the existing 11-second browser deadline and lead to the existing fallback. An already dispatched call cannot be recalled when consent or the session changes. Backend timing does not represent the full Talk-to-Suggestion journey. Real-patient usability and clinical safety have not been established.

The integration is ready for manual retest. Shared main, GitHub and official Feature Freeze remain pending final approval.

## Manual retest and rollback

In this C2 worktree, use JDK 17 or newer and run:

```sh
./run-v1.sh --ilmu
```

Open [MyWords V1 on localhost](http://127.0.0.1:18120/), choose **Try Demo**, and enable **AI sentence assistance**. The checkout's ignored local `config.txt` links to the existing ILMU configuration. This checkout uses its own local `data/v1` storage. To retest offline, run `./run-v1.sh --offline`. Add a port as the last argument if 18120 is already in use. Use only fictional words for manual testing.

The original **MyWords V1 Final** checkout still runs the integrated Mini version. To inspect the recoverable checkpoint separately, make a new checkout or worktree of `checkpoint/v1-pre-c2-2026-12-03`. Keep current pending edits in their original checkout.
