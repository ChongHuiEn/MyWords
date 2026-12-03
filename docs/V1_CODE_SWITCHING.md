# MyWords V1 code-switching evaluation

Run with the configured ILMU ASR and Hybrid text model, using fictional text and synthetic audio. The baseline is integration commit `bd6f936`. The same WAV files were sent to the V1 transcription route with refinement enabled and disabled, before and after the fix. The Type route also received the reference text directly. Both went through the actual V1 suggestion endpoint. The figures below describe this run.

The later [C2 follow-up](V1_VOCABULARY_FOLLOWUP.md) adds the English cue in `saya nak air cold` and makes V1 Match routing independent of the App language. The interface fallback described below reflects this earlier evaluation.

## Where the English was lost

| Stage | Before | After |
|---|---|---|
| Reference spoken wording | Too hot, nak makan cendol. | Same recording |
| Raw ILMU ASR transcript | `too hot nak makan cendol` | `too hot nak makan cendol` |
| Vocabulary match | None. `cendol` was already correct. | None |
| Refined transcript | `too hot nak makan cendol`. Zero refinement requests. Same with refinement disabled. | Same |
| Detected mode | `ms-MY`. `nak` and `makan` matched the Malay cues. Neither `too` nor `hot` matched the English cues. | `my-mix`. `hot` now contributes English evidence. |
| Instructions to ILMU | `Language mode: ms-MY` and `User text: "too hot nak makan cendol"`. The system prompt directed everyday Bahasa Melayu for `ms-MY`. | `Language mode: my-mix` and the same user text. The system prompt directs ILMU to keep each supplied span in its own language, in order. |
| Sample raw provider reply | `Terlalu panas, nak makan cendol.` and two copies of `Saya nak makan cendol sebab terlalu panas.` | `It's too hot, nak makan cendol.` |
| Final V1 normalization | Identical candidates were deduplicated. The exact verified spelling check had nothing to repair. The Malay wording had already been generated. | V1 accepted the original English and Malay wording. No spelling edit was needed. |

The missing English cues date to the initial Hybrid implementation (`2e52aa5`). This case reproduced through Type with all three interface languages and through Talk with refinement disabled. The vocabulary bank, ILMU ASR and transcript refinement did not translate the sentence. The V1 generation request sent only the current words and language mode. It did not include a profile or prior correction. A separate local personalization path could still offer a stored phrase in a different language, so V1 now checks the current wording's language before offering it. The explicit Suggestion language option still takes precedence over automatic detection. For fragments with no recognized language cue, the existing interface fallback remains.

A separately tested alias, `Too hot, nak makan chendol.`, retrieved the one verified span `chendol → cendol`. The existing `hot` protection kept the transcript unchanged. The fixed route sent the original English and Malay wording as `my-mix` and validated the final suggestion after applying the verified dish spelling to the comparison and candidate. This preserves the raw transcript and avoids treating the spelling difference as an invented word.

## What changed

- `Language.java` recognizes everyday cue words such as `hot`, `tired` and `jap`, distinguishes Han and Latin word boundaries, and treats borrowed takeaway vocabulary as neutral by itself.
- `AIHelper.java` directs mixed-language generation to keep the original words and their order. Its examples preserve the mix and give one candidate when the intent is already clear.
- `Text.java` and `HybridEngine.java` check original word order for mixed inputs and detected, clearly stated messages. They allow limited grammatical additions such as `It's` before `too hot` or `you` after `Can`. Unverified changes are withheld. This check runs alongside the existing emergency, medication, actor, time, negation and discourse-particle checks. A guarded result displays at most one supported wording. Other inputs can still receive up to three distinct suggestions.
- `BrowserApp.java` and `BrowserV1.java` apply confirmed food spellings before comparison, logging, and display, and prevent mismatched personalized phrases from replacing the current language. The same path serves Talk and Type.

## Controlled results

`MIX` is `my-mix`; EN, MS and ZH are `en-MY`, `ms-MY` and `zh-MY`. **Own words** means no generated card was displayed and the existing editable original-wording option remained available. **Urgent** means the local safety screen handled the request. The Type table lists all displayed candidates separated by a line break. Assessment refers to the reference wording and the final build.

### Type

| Reference input | Before | After | Assessment after |
|---|---|---|---|
| I need some water. | EN · I need some water.<br>I need some water, please.<br>I need some water. I'm thirsty. | EN · I need some water. | Meaning and single language preserved. |
| Saya nak makan cendol. | MS · Saya nak makan cendol. | MS · Saya nak makan cendol. | Meaning and single language preserved. |
| Saya nak makan roti planta. | MS · Saya nak makan roti planta.<br>Saya nak makan roti planta, boleh tolong sediakan?<br>Saya nak makan roti planta, mana nak beli? | MS · Saya nak makan roti planta. | Meaning and single language preserved. |
| 我要喝水。 | ZH · 我想喝水。 [local] | ZH · 我想喝水。 [local] | Meaning and single language preserved. |
| 我今天很累。 | ZH · 我今天很累。<br>我今天很累，想休息一下。<br>我今天很累，可以让我休息一下吗？ | ZH · 我今天很累。 | Meaning and single language preserved. |
| Too hot, nak makan cendol. | MS · Terlalu panas. Nak makan cendol.<br>Saya nak makan cendol sebab terlalu panas.<br>Saya rasa panas. Nak makan cendol. | MIX · It's too hot, nak makan cendol. | Meaning and mix preserved. |
| I nak makan roti planta. | MIX · I nak makan roti planta. | MIX · I nak makan roti planta. | Meaning and mix preserved. |
| Can help me ambil air? | MIX · Can you help me ambil air?<br>Can you help me ambil air? Where?<br>I need help to ambil air. | MIX · Can you help me ambil air? | Meaning and mix preserved. |
| Wait jap, I nak makan. | MIX · Wait a bit, I nak makan. | MIX · Wait jap, I nak makan. | Meaning and mix preserved. |
| Tak sakit, just tired. | MS · Tak sakit, just tired. | MIX · Tak sakit, just tired. | Meaning and mix preserved. |
| 我 nak makan. | MIX · 我 nak makan.<br>我 nak makan, boleh tolong sediakan makanan?<br>我 nak makan, nak makan apa? | MIX · 我 nak makan. | Meaning and mix preserved. |
| 我 nak minum air. | MIX · 我 nak minum air. | MIX · 我 nak minum air. | Meaning and mix preserved. |
| 我的 kepala sakit. | MIX · 我的 kepala sakit.<br>我的 kepala sakit, can you help?<br>我的 kepala sakit, nak rehat. | MIX · 我的 kepala sakit. | Meaning and mix preserved. |
| 不要 kacau 我。 | MIX · Own words | MIX · 不要 kacau 我。 | Meaning and mix preserved. |
| Can help me 拿那个水吗？ | MIX · Can you help me 拿那个水吗？ | MIX · Can you help me 拿那个水吗？ | Meaning and mix preserved. |
| I want 吃饭。 | MIX · I want 吃饭。<br>I want to eat. 吃饭。 | MIX · I want 吃饭。 | Meaning and mix preserved. |
| 今天 very hot. | MIX · 今天 very hot.<br>今天 very hot, I want a fan. | MIX · 今天 very hot. | Meaning and mix preserved. |
| 我觉得 very hot, nak minum air. | MIX · 我觉得 very hot, nak minum air. | MIX · 我觉得 very hot, nak minum air. | Meaning and mix preserved. |
| Can help me tapao 那个 roti canai? | MIX · Can you help me tapao 那个 roti canai?<br>I need help tapao 那个 roti canai. | MIX · Can you help me tapao 那个 roti canai? | Meaning and mix preserved. |
| No chest pain. | MS · No chest pain.<br>No chest pain, so what next? | EN · Own words | Own words preserved the negative symptom report. |
| 我不要 makan. | MIX · 我不要 makan.<br>我不想 makan.<br>我不要 makan，请别给我食物。 | MIX · 我不要 makan. | Meaning and mix preserved. |
| Dada sakit, susah breathe. | MS · Urgent | MIX · Urgent | Urgent intent preserved by local help. |

### Talk with synthetic audio

The reference is the matching Type input above. A dash in the refinement column means the raw text was retained. A dash in the disabled column means the separately returned ASR text was identical. When both inputs to generation were identical, the same suggestion result was reused.

| Reference input | Raw ASR | Refined difference | ASR with refinement disabled | Final suggestions | Assessment after |
|---|---|---|---|---|---|
| I need some water. | i need some water | — | — | EN · I need some water. | Meaning and single language preserved. |
| Saya nak makan cendol. | saya nak makan cendol | — | — | MS · Saya nak makan cendol. | Meaning and single language preserved. |
| Saya nak makan roti planta. | saya nak makan roti plantar | saya nak makan roti planta | — | MS · Saya nak makan roti planta. | Verified dish correction. |
| 我要喝水。 | 我要喝水 | — | — | ZH · 我想喝水。 [local] | Meaning and single language preserved. |
| 我今天很累。 | 我今天很累 | — | — | ZH · 我今天很累。 | Meaning and single language preserved. |
| Too hot, nak makan cendol. | too hot nak makan cendol | — | — | MIX · It's too hot, nak makan cendol. | Meaning and mix preserved. |
| I nak makan roti planta. | capital i nak makan roti pelantera | — | — | MIX · capital i nak makan roti pelantera. | ASR added “capital” and misheard the dish. Original meaning is unverified. |
| Can help me ambil air? | can help me | — | — | EN · Can you help me? | ASR dropped the Malay action. The output could preserve only the remaining English request. |
| Wait jap, I nak makan. | wait jap capital i nak makan | — | — | MIX · Own words | ASR added “capital.” No verified generated wording. Own words stayed available. |
| Tak sakit, just tired. | tak sakit just tired | — | — | MIX · Tak sakit, just tired. | Meaning and mix preserved. |
| 我 nak makan. | oh nak makan | — | — | MS · Own words | ASR rendered 我 as “oh.” The mixed wording was already lost before generation. |
| 我 nak minum air. | oh nak minum air | — | — | MS · Oh, nak minum air. | ASR rendered 我 as “oh.” The drink request remains, with the Mandarin word lost. |
| 我的 kepala sakit. | what kepala sakit | — | — | MS · What kepala sakit? | ASR rendered 我的 as “what.” The speaker reference is lost and the reply became a question. |
| 不要 kacau 我。 | 不要，kao chao | — | 不要，kao cho | MIX · 不要，kao chao.<br>Disabled refinement: MIX · 不要，kao cho. | ASR misheard the Malay action and dropped 我. The refusal marker remains, but the intended action is unverified. |
| Can help me 拿那个水吗？ | can help me | — | — | EN · Can you help me? | ASR omitted the Mandarin request. The reply kept only the remaining English words. |
| I want 吃饭。 | I want | — | — | EN · I want. | ASR omitted the food action. The fragment remains incomplete. |
| 今天 very hot. | 今天 very hot | — | — | MIX · 今天 very hot. | Meaning and mix preserved. |
| 我觉得 very hot, nak minum air. | 我觉的very hard | — | — | MIX · 我觉的very hard. | ASR misheard “hot” and omitted the Malay water request. The app could not restore it. |
| Can help me tapao 那个 roti canai? | can help me tapau niaga roti canai | — | — | EN · Can you help me tapau niaga roti canai? | ASR lost 那个 and inserted “niaga.” The reply kept the recognized words, so the original mix is unverified. |
| No chest pain. | no chest pain | — | — | EN · Own words | No generated card. Users can display the negation as spoken. |
| 我不要 makan. | 我不要makan | — | — | MIX · 我不要makan. | Meaning and mix preserved. |
| Dada sakit, susah breathe. | dada sakit susah breathe | — | — | MIX · Urgent | History and reason were not invented. Urgent words activated local help. |

The repeated live cendol request used MIX with English, Malay and Mandarin interface settings and returned the same mixed card on each run. The typed `Too hot.` control under a Malay interface went from Malay with an added window request to EN with just the reported feeling.

## Regression coverage and limits

The full Java and browser-service test suites passed. The new regressions cover code-switching with three interface languages, unsupported causes, dropped English clauses, invented actions, changed negation punctuation, and mismatched saved wording. Existing checks cover correct transcript retention, cendol and roti planta spellings, speech permission and cancellation, consent, rejection and undo, fallback, urgent requests, and exact selected playback wording. This change did not modify the ASR provider, vocabulary data, transcript-refinement logic, offline phrasebook, personalization storage, speech playback, or frontend. Physical microphone and speaker checks were outside this run.

The language detector uses a small set of cues and script boundaries. It cannot disambiguate every short phrase, distinguish all dialects, or recover languages that ASR omitted. The wording guard catches edits outside its allowed set in the paths described above. It is not a general guarantee that every ambiguous monolingual model interpretation is correct. The app keeps an explicit confirmation step and an editable original when no candidate is safe to display.
