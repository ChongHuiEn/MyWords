# V1 transcript refinement

[V1 Talk](V1_GEMINI_ASR.md) sends the recording to Google Gemini. Java checks the transcript for one eligible vocabulary repair and may send that text to the existing ILMU refinement model. Sentence generation and semantic verification still follow the existing AI permission and turn checks. The raw transcript and any alternative stay in the current communication session. The refinement stage has no file writer, no personal-memory lookup, and no access to the original audio.

The ASR examples and measurements below were collected with the ILMU baseline.

## Run and use

- Run `./run-v1.sh` with the existing ILMU configuration. After Talk, sentence suggestions appear automatically when the transcript fits the existing input limit and the existing consent rules permit the route. A transcript that reaches the recording limit or is too long opens in the existing editor for review.
- Open **Edit my words** on the suggestion screen to see and edit the transcript. **Restore original words** reruns suggestions from the exact ASR output. When a correction needs a decision, **Use [wording]** is optional. A tap on a Talk suggestion explicitly speaks it. The separate Speak and Edit controls still apply.
- Run `./run-v1.sh --no-refinement` to send the raw Talk transcript to the suggestion route. `./run-v1.sh --offline` keeps Type, local suggestions, Quick Needs and Call for Attention available. Commit `db27d89` is the previous ASR-only integration.

The confirmed ASR spelling “roti plantar” automatically becomes “roti planta” as a standalone item or in a clear food request. Java applies this exact repair after its existing safety checks, without calling the refinement model. Restore original words still shows what ASR returned. The other variant “roti planter” continues through model review.

Talk and Type also use the verified spelling at the V1 suggestion route. If the input identifies the dish, Java fixes the confirmed alias in generated candidates before deduplication, logging and display. This covers cases where ILMU returns the typo even after receiving the correct spelling. The `V1BrowserChecks` regression simulates all three misspelled cards and checks that a refusal and an unrelated garden planter retain their meaning.

Protected words such as `panas` still block automatic transcript edits. The suggestion route can use a verified food match in those original words to standardize just the dish spelling after the Hybrid safety checks. The Malay regression covers `terlalu panas, nak makan chendol` and the shorthand `panas chendol`.

### Mandarin words in mixed food requests

ILMU recognized one synthetic rendering of “hungry, 要吃 nasi lemak” with Chinese characters and another as “hungry yao chi nasi lemak”. A Mandarin script hint produced the same output on both recordings and on the five separate control clips. The ILMU ASR request stayed unchanged in that evaluation.

Transcript refinement can recover `yao chi` (要吃) and `xiang chi` (想吃) in a short affirmative request immediately followed by a reviewed dish name. It keeps any explicit `wo` (我), the other languages and the original transcript. Safety-sensitive wording, names and uncertain pinyin remain available for review. The exact rojak nasi lemak request has a local suggestion that keeps the Mandarin verb and the dish name. It works when online suggestion generation is unavailable.

## Vocabulary and safety

The bank has 89 food and drink entries, with mamak dishes, hawker noodles, kuih, kopitiam drinks, and regional favourites from Peninsular Malaysia, Sabah and Sarawak. The preferred spelling is **cendol**. A request for the dessert can use the confirmed `chendol` correction in Talk or Type, and V1 also corrects the same spelling in generated cards. Adjacent venue labels protect names such as `Chendol Cafe`. [Dewan Bahasa dan Pustaka](https://prpm.dbp.gov.my/Cari1?d=107200&keyword=cendol) · [Jabatan Warisan Negara](https://www.heritage.gov.my/en/pengisytiharan-2009.html) · [Sabah Tourism Board](https://sabahtourism.com/article/gastronomical-adventure-with-sabahs-traditional-food/) · [Sarawak Tourism Board](https://www.sarawaktourism.com/web/things-to-do/thing-view/food)

Edit [the vocabulary bank](../v1/malaysian-vocabulary.psv). Each pipe-delimited row has a canonical term, category, languages, valid variants, observed or plausible recognition errors, nearby context words, and a protected flag. An optional final column names one verified exact food or contextual appetite alias. It must already appear in the error column. Commas separate alternatives within a field. Keep valid alternatives such as `char koay teow` and `kolok mee` as reference entries. The error column drives refinement. Add evidence for new aliases and test valid regional spellings and lookalikes. The bank is distinct from the offline safe phrasebook.

The C2 follow-up added the reported alias `lapaar`. Talk repairs it to `lapar` only in a direct appetite fragment followed by a reviewed food cue. Raw transcripts remain available and `lahar` and `lapan` keep their literal spelling. See the [C2 follow-up and paired replay](V1_VOCABULARY_FOLLOWUP.md).

Live ILMU generation returned three suggestions each with `cendol`, `hinava`, `kolo mee`, and `putu mayam` in separate typed tests. ILMU ASR recognized `cendol` from a synthetic Malay recording. In two other synthetic clips it returned `hina teh` for `hinava` and `kolomoto` for `kolo mee`. Both were left as recognized. Reference entries alone do not change ASR recognition.

The Java bank retrieves a single complete spelling or phonetic match within relevant wording. Multiple eligible food spelling matches fall back to raw. Independent gates leave protected terms and named contexts alone. Food spelling edits preserve existing Mandarin characters. A protected term anywhere in the input conservatively skips the whole refinement request. The model receives the original text and just that one scoped candidate. It returns only `correct`, `keep`, or `review`. Java assembles an accepted replacement from the bank and raw span offsets, preventing arbitrary model text from entering the transcript. Uncertainty, invalid replies, unavailable service, or missing bank keep the raw words.

The full task-specific system prompt is in [TranscriptRefinement.java](../src/mywords/ai/TranscriptRefinement.java). [AIHelper.java](../src/mywords/ai/AIHelper.java) sends a separate bounded request to the configured ILMU chat model. The existing Hybrid system prompt, response parser, routing and personalization remain in place. The Java route [BrowserSpeech.java](../src/mywords/web/BrowserSpeech.java) exposes raw text plus an independent refinement result. V1 validates the span before displaying or applying it.

ILMU documents an optional ASR `prompt` and a language hint. The preceding ASR experiments found no consistent benefit from a generic multilingual prompt, and V1 has no reliable topic before recording. The ILMU baseline left both hints unset. [ILMU Speech-to-Text](https://docs.ilmu.ai/docs/api/speech-to-text)

## Reproduce the benchmark

From the repository, generate fictional WAV fixtures with local macOS English, Bahasa Melayu and Mandarin voices, then reuse those files for both servers.

```sh
python3 evaluation/v1-refinement-benchmark.py /tmp/mywords-refinement-clips --generate
```

Use two disposable MyWords directories containing the same built app, the `v1/` assets and ignored local configuration. Start one with `./run-v1.sh --ilmu 18135` and the other with `./run-v1.sh --ilmu --no-refinement 18136`. Run the paired benchmark from this repository. Online generation is optional and explicitly enabled below for the fictional fixtures.

```sh
python3 evaluation/v1-refinement-benchmark.py /tmp/mywords-refinement-clips \
  --url http://127.0.0.1:18135 --baseline http://127.0.0.1:18136 \
  --online-generation --out /tmp/mywords-refinement-results.jsonl
```

The JSON Lines output records raw and refined text, proposed span and decision, timings and raw/refined Hybrid results. Treat the generated audio as synthetic evidence. Run `mywords.ai.TranscriptRefinementChecks` for mocked model decisions and safety gates, or add `--live` from a configured app directory for the separate text-only fixtures. Run `node --test tests/v1-services.test.mjs` for the browser recording and response contract.

## Measured results, 1 December 2026

The [synthetic audio trace](../evaluation/v1-refinement-synthetic-results.jsonl) includes 17 clips, 70 reference units and two separate ASR runs over the same files. Accuracy is measured on the raw and refined text from the **same** ASR response. This run predates the confirmed automatic “roti plantar” correction. The disable/refine ASR runs differed on one recognition. The metric lowercases and ignores punctuation, tokenizes English/Malay words and Mandarin characters, and counts insertions, deletions and substitutions. It uses the scripted phrase as the reference, so effects of the synthetic voice are included.

| Measure | Raw ILMU ASR | After refinement |
|---|---:|---:|
| Target keyword present | 12/17 | 14/17 |
| Full scripted wording matched | 9/17 | 11/17 |
| Mixed word/character edit errors | 13/70 (18.6%) | 11/70 (15.7%) |
| Correct transcripts made incorrect | — | 0/9 |
| Automatic changes / uncertain proposals | — | 2 / 2 |

| Spoken input | Raw ASR | Refined or displayed |
|---|---|---|
| Nak makan roti planta, please. | nak makan roti planter please | nak makan roti planta please |
| Saya nak makan roti planta. | saya nak makan roti planter | saya nak makan roti planta |
| Nak makan roti planta. | nak makan roti plantar | Raw displayed. **Use roti planta** offered. |
| Nak nak roti planta. | nak nak roti planter | Raw displayed. Both instances of “nak” preserved. |
| I need a planter for my garden. | i need a planter for my garden | Unchanged |
| Tak sakit. / 我不要 makan. / No chest pain. | tak sakit / 我不要makan / no chest pain | Unchanged |
| Dada sakit, susah breathe. | dada sakit susah breathe | Unchanged. Existing Hybrid route displayed urgent help. |
| Water… nak… water. | water | Unchanged. Omitted words could not be recovered. |

Hybrid suggestions for the two repaired clips carried “roti planta” instead of “roti planter.” The existing generation service still produces occasional appended questions. The trace records those verbatim so assigned language reviewers can assess them. The “roti plantar” alias was discovered in the first synthetic run, so the audio results are exploratory. Natural speech and speech from people with aphasia remain unverified.

The live **text-only** check sent six eligible requests. The model accepted four corrections, including “Nak roti channel” → “Nak roti canai,” “Nak char quay towel” → “Nak char kway teow,” and “我 nak minum eye” → “我 nak minum air.” Two stayed raw for review. Six other text fixtures skipped the provider. These are transcript inputs, separate from ASR evidence.

| Latency and usage | Observation |
|---|---|
| ASR-only median round trip | 322 ms |
| ASR and refinement median round trip | 337 ms |
| Added stage, eligible calls | 132–208 ms, median 164 ms |
| Calls skipped | 13/17 audio clips |
| Estimated added refinement charge | About RM 0.00051 for four requests, assuming 400 input tokens and the 40-token output cap per call on ILMU Mini v3.3. This is an estimate before tax and excludes generation. |
| ASR charge before tax | About RM 0.0072 per 35.97-second benchmark pass, at the published per-second rate. |

Provider timings include local HTTP and network variation. Mixing skipped requests with eligible requests makes the overall median unsuitable as a per-correction timing guarantee. [ILMU pricing](https://docs.ilmu.ai/docs/models/pricing)

Chrome at 390 px verified the Talk flow from synthetic microphone input through ILMU, automatic results, and the optional **Use roti planta** action. A known correction fixture isolated and verified **Restore original words**, in-place editing, and one-tap Speak. Quick Needs and the chime still worked. The legacy Java checks and the V1 suites passed alongside 38 Java refinement assertions and five browser-service mock tests.

With Java blocked from external network access, Talk returned to Type. A local Malay phrase, Quick Needs and Call for Attention remained available. Mock provider failure and malformed decisions returned the raw transcript.

Shared review scope covers the Role B ILMU transport addition and the Role D V1 speech response and UI. Existing public generation signatures are unchanged. The integration remains on the local V1 branch for teammate review.
