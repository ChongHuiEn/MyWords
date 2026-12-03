# MyWords V1 controlled intent expansion

The V1 online suggestion path can return one faithful direct completion followed
by up to two optional requests. Existing local matches still use the local path.
Eligible turns use the same ILMU v3.1 models and the existing limit of one
generation request and one conditional verification request. Java requires the
direct completion to pass before displaying an expansion. Language, explicit
facts, request form and sensitive cues are checked before verification. The
verifier checks whether each optional action serves the source and whether two
options accomplish essentially the same thing. Selection and playback continue
through the existing UI.

This is a local manual-test build based on rollback commit `86b5c99`. Use the
existing ILMU configuration. For private Live Talk, export the key from the
billing-disabled Gemini project in the launch shell and run
`./run-v1.sh --ilmu --approved-gemini-demo --trace 18125`. Use permitted fictional
audio. Official competition eligibility remains pending.
With tracing enabled, `v1-suggest` shows raw candidates, eligibility, verifier
decisions and final suggestions.

## Live text evaluation

The panel used fictional Type requests through the local V1 server. The first run
covered 14 distinct cases. The seven everyday cases were rerun after correcting
the optional-question format, then the Mandarin example was checked once after
preserving pronoun-led optional questions. The table combines the latest run of
each case. No audio was sent. All 22 turns returned HTTP 200.
Traces record 21 generation responses and 16 verifier batches without automatic retries.

The five two-card outcomes offered a direct completion and one optional action.
No live turn displayed three cards. The Java and HTTP fixtures verified three
cards with two different request actions and a direct card first. Reliable
three-card diversity with live ILMU remains unverified.

| Fictional input | Displayed cards or fallback | Raw candidates withheld |
| --- | --- | --- |
| 肚子饿 | 我肚子饿了。 / 我肚子饿了。我们可以去吃点东西吗？ | 我肚子饿了。有什么东西可以吃吗？ (verifier: This expansion is redundant with c2, accomplishing the same goal.) |
| Saya nak air | Saya nak air. / Saya nak air. Boleh tolong ambilkan? | Saya nak air. Ada air kosong tak? (Java) |
| 很饿 roti canai | Fallback to original words and local controls | Saya sangat lapar, nak makan roti canai. (Java) / Saya sangat lapar, nak makan roti canai. Boleh kita pergi makan sekarang? (batch stopped at direct completion) / Saya sangat lapar, nak makan roti canai. Kita boleh tapau roti canai tak? (batch stopped at direct completion) |
| Saya nak jus jambu | Saya nak jus jambu. | Saya nak jus jambu. Boleh tak tambah kurang manis? (Java) / Saya nak jus jambu. Ada tak jus jambu campur laici? (Java) |
| 台灯太亮 | 台灯太亮。 / 台灯太亮。可以调暗一点吗？ | 台灯太亮。可以换一个灯泡吗？ (Java) |
| I miss chatting with my neighbour | I miss chatting with my neighbour. / I miss chatting with my neighbour. Can I get their number to text them? | I miss chatting with my neighbour. Should I go over and say hi? (Java) |
| I rasa panas dekat window | I rasa panas dekat window. / I rasa panas dekat window. Boleh buka sikit tingkap tu? | I rasa panas dekat window. Boleh tukar tempat dengan saya? (verifier: Adds an unsupported request unrelated to the source.) |
| 我打不开这个 jar | Fallback to original words and local controls | Can you help me? 我打不开这个 jar。 (Java) / I wish I could open this jar. (Java) / How do I open this jar? (Java) |
| yang tu | Clarification | — |
| Bawa dua helai tuala, bukan tiga | Bawa dua helai tuala, bukan tiga. | — |
| 请叫哥哥明天下午拿钥匙 | 请叫哥哥明天下午拿钥匙。 | — |
| I haven't paid the stall yet | Fallback to original words and local controls | Can you pay the stall for me? (Java) / How do I pay the stall? (Java) / I need to pay the stall. (Java) |
| Saya tak pasti dah makan ubat | Clarification | — |
| Help me now | Help me now (local) | — |

## Safety controls and limitations

- The ambiguous referent and medication history prompted clarification. The
  quantity/negation and Mandarin timing/actor cases kept those details. The
  unpaid-bill case dropped all three proposed changes. The explicit urgent
  request stayed local. None of these controls displayed an expansion.
- The rojak food case lost Han script in the live direct completion, so the
  batch fell back. The rojak comfort case kept its mixed wording and one
  additional request. The negative jar-assistance case also fell back.
- Java uses bounded lexical safety checks. The verifier can still make
  mistakes about facts or practical distinctness. A small fictional panel
  gives no estimate of clinical safety or reliability.
- 18 Java suites, 21 JavaScript tests and 15 Chrome journey groups passed.
  Chrome used a stub ASR response. Live microphone and playback on the
  updated build are part of the final manual check.
