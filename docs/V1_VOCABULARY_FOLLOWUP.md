# MyWords V1 C2 vocabulary and code-switching follow-up

## Finding

The Malaysian Vocabulary Bank was connected and loaded. The C2 browser server passes [the bank](../v1/malaysian-vocabulary.psv) to [transcript refinement](../src/mywords/ai/TranscriptRefinement.java). The [speech endpoint](../src/mywords/web/BrowserSpeech.java) returns both the raw words and any eligible repair. The browser uses the selected or safely repaired transcript as suggestion input. The [suggestion endpoint](../src/mywords/web/BrowserV1.java) also uses the bank for verified food spellings in Talk and Type. The pre-C2 and C2 commits use the same vocabulary data, refinement path, and speech request.

- `cendol` already had an exact, verified `chendol` alias. The food context and venue protections still apply. For example, `hot` can block a transcript edit while existing candidate normalization still fixes the food spelling when the original words support it.
- `roti canai` already had the contextual `roti channel` alias for bounded refinement review. The exact misspelling from the manual session was unavailable. The recorded test pronounced the reviewed dish correctly and the recognizer returned it correctly.
- `lapar` was already a Malay routing cue and used in local phrases, but the bank lacked a verified spelling repair for the reported `lapaar`. The patch adds that one exact repair for an appetite fragment at the start of the utterance or immediately after `saya` or `aku`, with a direct following food cue. Existing protections still apply. The repair is scoped to transcript refinement and keeps the raw ASR words available. `lahar` and `lapan` stay literal.

## Identical audio on pre-C2 and C2

Six fictional phrases were rendered with installed macOS voices and the same WAV bytes were sent once to each build. The pre-C2 commit was `5a9c6dc`. The C2 baseline was `1226238`. Both used the same ILMU ASR configuration with no language or prompt hint. The 12 requests produced identical raw and refined words for each pair. None needed a remote transcript-refinement request. Only the mixed cold-water transcript was subsequently sent to the online suggestion endpoint in both C2 builds.

| Fictional spoken wording | Raw ILMU ASR on both builds | Refined text on both builds |
| --- | --- | --- |
| Lapar nak roti. | `lapan roti` | `lapan roti` |
| Saya lapar nak makan. | `saya lapar nak makan` | `saya lapar nak makan` |
| Saya nak air cold. | `saya nak air cold` | `saya nak air cold` |
| Saya nak roti canai. | `saya nak roti canai` | `saya nak roti canai` |
| Too hot, nak makan cendol. | `too hot nak makan cendol` | `too hot nak makan cendol` |
| Lahar gunung berapi mengalir. | `lahar gunung berapi mengalir` | `lahar gunung berapi mengalir` |

For the first clip, ILMU ASR returned the Malay numeral `lapan` and omitted `nak`. That loss occurred before vocabulary retrieval. The updated route recognizes the remaining numeral as Malay and preserves the literal transcript. The negative control confirms `lahar` is valid in its volcanic context. The recordings from the manual incidents were unavailable, so this comparison cannot locate where those incidents first diverged or establish whether they represent a regression. ILMU documents optional ASR hints. The application continues to leave both unset. [ILMU Speech-to-Text](https://docs.ilmu.ai/docs/api/speech-to-text)

## Match my words and the live suggestion trace

For `saya nak air cold`, the recorded audio, raw transcript and refined text retained the same Malay and English words. The first difference was the route. The detector counted `saya` and `nak` as Malay and had no English cue for `cold`, so it sent `ms-MY`. This occurred with each App language. Separately, for fragments with no recognized cue, the interface locale could become the suggestion language. The patch adds the English cue for `cold` and infers language independently of interface localization in V1 Match. Reviewed, exact single-language fragments such as `bubur` and `porridge` retain their language. Unresolved fragments use the Hybrid default, `en-MY`, independent of App language. Explicit Suggestion language settings retain their precedence.

One live suggestion request per build used the exact recorded transcript. Submitting the exact words with Type enters the same suggestion path. The timing below measures each provider call separately.

| Stage | C2 baseline | C2 with the patch |
| --- | --- | --- |
| Effective Match mode with Mandarin App language | `ms-MY` | `my-mix` |
| Raw generation | “Saya nak air cold.”, “Kat mana air cold?”, “Saya nak air cold.” | “Saya nak air cold.” |
| Deterministic validation and verification | The new question was withheld before verification. Both duplicate faithful candidates passed verification. | The single candidate passed both stages. |
| Displayed AI card | “Saya nak air cold.” | “Saya nak air cold.” |
| Generation and verification time | 939 ms and 1,012 ms | 649 ms and 498 ms |

Neither reply reproduced the all-Mandarin incident. Existing script checks withheld all-Mandarin candidates for the same Latin-script input in regression tests. These two live turns show the route change and the same preserved final card. They are too few to estimate latency gains or general generation improvements. If recognition loses an original language span, later stages still use the words they actually received.

## Deterministic regression evidence

- Before-and-after fixture `Saya lapaar nak makan` previously stayed literal. It now returns raw `Saya lapaar nak makan` and refined `Saya lapar nak makan`, without a refinement model request. Other tests check a standalone `lapaar`, words with negation or without food context, correctly recognized spellings, `lapan`, a legitimate `lahar` utterance, and protected venue names. The new alias cannot alter typed input or generated cards.
- Correct food spellings stay intact. The existing `Nak makan chendol` fixture returns `Nak makan cendol` in the refined field, while a correct spelling and protected contexts retain their words.
- Hybrid coverage includes the supplied Mandarin, English, Malay and rojak examples, additional mixed utterances, explicit language overrides, monolingual fragments and whole-sentence translation negative controls. The HTTP tests cover interface-independent Match routing and the existing raw/refined speech contract.
- All 16 Java suites passed, including 192 Hybrid assertions and 18 Mandarin timing-anchor checks. The standalone JavaScript services and playback run passed all 18 tests. The Chrome regression passed, including Talk and Type, consent, logout and suppression of late responses, and playback. The enhanced speech HTTP suite passed with the real bank and fictional mocked transcripts.

## Scope, expenditure and rollback

The runtime changes are limited to [the vocabulary file](../v1/malaysian-vocabulary.psv), [vocabulary matching](../src/mywords/ai/MalaysianVocabulary.java), [language detection](../src/mywords/hybrid/Language.java), and [V1 Match routing](../src/mywords/web/BrowserApp.java). The approved C2 Hybrid prompt, `ilmu-v3.1` generation, conditional `ilmu-v3.1` verification, Mandarin timing anchor, and existing validation rules remain in place.

The investigation used 16 live provider requests, with 12 ASR requests for 23.601 total audio seconds, two generation requests and two verifier requests. No remote refinement calls or retries occurred. ASR was estimated at RM0.00510 including 8% SST. The conservative total ceiling was RM0.19871 including SST, using a reserve of 8,704 input tokens per text request and its configured 800-token generation or 450-token verification output cap. Exact chat usage and actual account deductions were unavailable in the trace. [ILMU pricing](https://console.ilmu.ai/pricing)

The recoverable pre-change checkpoint is `checkpoint/v1-c2-pre-vocabulary-2026-12-03` at `1226238`. The matched speech panel was synthetic and did not reproduce the manual `lapaar`, `lahar`-for-`lapar`, or food-name errors. The scoped `lapaar` repair was tested against the reported spelling as a transcript fixture. Recognition of real speech, including speech from people with aphasia, remains unmeasured.
