# MyWords V1 speech safety investigation

**2 December 2026 · Final integration commit `73871c713b45fbd028d3920df43703f00aa4a22c` · Feature freeze open**

MyWords is a student communication aid. It does not contact emergency services and must never be used as a replacement for emergency assistance. This investigation used fictional recordings and text.

## Urgent phrase

**The selected word reached ILMU TTS. Its intelligibility in the retained female WAV remains unverified.** Both ILMU ASR and an independent recognizer heard a different final word or omitted it from their text. This evidence leaves open whether the synthesized word was omitted, pronounced unclearly, or missed by both recognizers. A human listener must review the original WAV.

| Stage | Verified evidence |
| --- | --- |
| Synthetic microphone reference | `Dada sakit, susah breathe.` The live ILMU input ASR returned `dada sakit susah breathe`. |
| Refinement and routing | Refinement kept the raw words. Java selected the local urgent route. The original-words playback path sent the selected text as received. |
| Provider body | Both approved voices carried the exact input `dada sakit susah breathe` with `model=ilmu-tts-v2.1`, `language=auto`, `speed=0.85` and `response_format=wav`. The captured JSON matched the selected input and had no pronunciation override. The isolated test server recorded the body immediately before transmission and excluded authentication headers. |
| Release WAV and readback | The two release checks returned `dada sakit susah beruh` and `dada sakit susah beri`. The first WAV was not retained. A fresh Voice 4 run supplied a byte-for-byte match for the retained second WAV, SHA-256 `345f0fee810933e21a74049e13a08ca45b9862a3264f80bb8a46b381405e7070`, and returned `dada sakit susah beri` again. |
| Fresh runs | Two exact copies per approved voice reproduced the miss. Voice 2 readback ended in `beris`; Voice 4 ended in `beri`. Adding capitalization and a comma/period in a separate fixture returned `beri` or `berhenti`. |
| Independent WAV analysis | Local multilingual Whisper Small returned `Dah ada sakit susah beri` on the retained Voice 4 WAV. Its English-hinted full and cropped passes also missed `breathe`. The English-hinted full passes recovered the word in two Voice 2 clips, alongside paraphrased wording. Automatic language detection missed it on both. The original synthetic source clip and monolingual controls confirm that recognizer outputs vary with language and context. |
| Positive controls | Live ILMU readback on both approved voices preserved `I can't breathe`, Malay `susah bernafas` and Mandarin `不能呼吸` in the separate monolingual phrases. |
| Omission and isolated-word controls | When the TTS input ended at `susah`, neither recognizer added `breathe`, including with the English hint. When the input consisted of `Breathe.` alone, local Whisper recognized it in both voices. ILMU read back `brit` for Voice 2 and `breathe` for Voice 4. This is direct evidence of decoder disagreement even on an isolated word. In the retained mixed Voice 4 WAV, both recognizers still missed the cue. |

The instrumented server returned complete, non-empty WAVs through the actual V1 endpoint. Reading back the delivered bytes rules out a browser-only text change or a playback-control failure as the explanation for these misses. The independent recognizer used the local [whisper.cpp Python bindings](https://github.com/absadiki/pywhispercpp) and [multilingual Whisper Small quantized model format](https://github.com/ggml-org/whisper.cpp/blob/master/models/README.md). The provider request fields follow the [ILMU speech API](https://docs.ilmu.ai/docs/api/text-to-speech).

## Mixed-language stage findings

Twelve synthetic WAV fixtures were traced through live ASR, refinement and generation. No refinement was attempted for these clips. The raw wording and the submitted wording matched in all twelve cases. Four additional typed controls checked urgent or negated breathing requests. The reference entered through Type separated raw audio recognition from the suggestion path.

| Input or cue | Where the difference first appeared | What Java displayed |
| --- | --- | --- |
| `I nak makan nasi lah` | When testing the synthetic input, ILMU ASR returned `capital i`. Local Whisper also transcribed the isolated original English source segment as `Capital I`. The source fixture likely contributes those words. | The recognized wording carried forward. Type with the reference `I` kept `I`. |
| `Can help me ambil air?` | An earlier run lost `ambil air` in ASR. This WAV run recovered it. The provider offered an alternative omitting `me` but the final card kept the phrase. | `Can you help me ambil air?` for both Talk words and Type. |
| `我 nak pergi tandas` | ASR replaced `我` with `oh`. This also switched downstream automatic language detection from mixed to Malay. | The recognized `Oh, nak pergi tandas` carried forward. Type kept the Mandarin subject. |
| `Can you bring 水 please?` | ASR rendered `水` as `shui`. The earlier live generation run also proposed an extra `which` candidate from that transliterated input. | The latest candidate retained the recognized romanization. Type with the original wording retained `水`. |
| `你帮我 ambil water 可以吗？` | ASR rendered `ambil` as `安bil`. Independently, live generation on the correctly typed reference dropped the Mandarin spans. | The validator withheld both unsupported generated responses. The editable words and fallback remained available. |
| `Water … nak … water` | ASR returned only `water`. | Local clarification remained available. Type retained the mixed fragment and the word `nak`. |
| `Tak sakit lah, just tired` and `我不要 makan` | The input ASR kept the negations and content words. | Live suggestions retained negation. TTS readback retained the first phrase but changed `makan` to `马卡` in both Mandarin–Malay samples. Both still contained `不要`. |
| Chest pain, breathing difficulty and symptom side | The exact mixed urgent input contained both source cues; `My left arm hurts` kept `left` at every text stage. | The local urgent route handled the mixed phrase and a typed chest-pain denial with a separate positive breathing difficulty. A typed denial of breathing difficulty stayed in ordinary suggestions. |
| Medication negation and quantity | ASR kept `did not take` and `two tablets`. The live model offered unsupported medication additions, including “I need to take my medicine now” for the typed past-tense negation. | Java withheld unsupported results on the Talk inputs and offered clarification. The typed controls displayed single faithful candidates. |

## Verification and human review

- **Transport and local protection.** Seven existing Java suites and all 15 JavaScript tests passed. The Java run included TTS transport and endpoint, ASR endpoint, transcript protection, Hybrid routing and emergency development checks. No assertions were relaxed.
- **Live readback.** The primary matrix ran **28** samples, 14 per voice. Voice 2 recovered the predefined cues in **8/14**, Voice 4 in **9/14**. All 28 request bodies matched the selected text and approved fields. Eleven automated cue checks failed, including six mixed urgent samples across the exact and punctuation inputs. These totals measure readback, with no human listening result counted as a pass.
- **Listening pack.** The local `out/speech-safety-review/human-listening-pack.zip` contains the retained WAV, fresh Voice 2 and Voice 4 renders, the synthetic ASR source, and monolingual and negation controls. It has an offline player, a blank observation sheet and a separate reference key. Record what was heard before revealing the key. The retained WAV is clip **02**.
- **Evidence.** `out/speech-safety-review/` contains the actual WAVs, payloads and checksums in `tts-traces.jsonl`, per-stage results in `mixed-stage-traces.jsonl`, independent readbacks in `independent-asr.jsonl`, and four separate omission/isolated-word controls in `acoustic-controls.jsonl`. These local files are Git-ignored.

**Freeze decision.** Keep feature freeze open until human reviewers verify urgent wording on both approved voices, the team resolves any missing or unintelligible safety cues, and a rerun confirms the fix across negation, symptoms and breathing requests. Natural multilingual recordings and physical-device listening are still needed. No pronunciation override or production workaround was introduced during this investigation.
