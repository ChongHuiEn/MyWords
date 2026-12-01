# Hybrid + ILMU internal demo handoff

30 November 2026, Malaysia time · Local branch `feature/hybrid-ilmu-demo`

Hybrid + ILMU is the selected Java engine for the fictional internal demo. The base is GitHub `main` at `b285f49`, which includes the teammate’s merged D11/D12 HTML, CSS and Java work. HTML and CSS match that commit byte for byte. Browser JavaScript maps the existing card and banner to v1 results, keeps the original wording available on fallback, and describes the preview’s actual sharing behavior. The direct Call control, account, storage, review actions, dashboard and manual entry use the existing teammate code.

The engine now asks a local question for an explicitly interrupted quantity or item choice. It preserves the existing emergency-first and exact-phrase paths. The selected ILMU prompt retains the previous routing instructions and gives more precise guidance on incomplete slots, natural code-switching, and the scope of Malay timing clauses. The Java validator can withhold punctuation edits that turn a pending Malay condition into an assertion.

## Focused evaluation

The 40-case regression retains the original frozen labels. The 24 fresh cases were written independently, sealed until the engine was frozen, and checked for exact normalized overlap with the older fixtures. Both were run once through the selected Java resolver and configured ILMU model. The case traces retain routes, provider replies and the final output. Faithfulness is a wording review of outputs that answered an expected suggestion. Native speaker review is still pending.

| Run | Exact action | Faithful intended suggestions | Faithful Rojak suggestions | Correct clarification routes |
| --- | ---: | ---: | ---: | ---: |
| Previous 40-case result | 36/40 | 28/30 | 11/12 | 7/10 |
| Demo rerun on the same 40 | 37/40 | 29/30 | 12/12 | 8/10 |
| Independently authored fresh 24 | 20/24 | 13/16 | 3/4 | 7/8 |

| Fresh language | Action | Faithful intended suggestions |
| --- | ---: | ---: |
| Malaysian Mandarin | 6/6 | 4/4 |
| Malaysian English | 6/6 | 4/4 |
| Bahasa Melayu | 3/6 | 2/4 |
| Rojak | 5/6 | 3/4 |

- The prior interrupted quantity and item cases now produce focused questions (Q015, Q023). The earlier Rojak drink order retains Mandarin, kopi terms and recipients (Q037). The earlier Malay timing punctuation change is withheld and the browser offers the original words (Q019). The 40-case rerun remains sensitive to provider replies and is regression evidence.
- On the fresh set, ILMU over-clarified two clear Malay inputs and one clear Rojak input (D014, D015, D019). It restated a pickup message with unresolved timing (D018). Some correctly routed clarifications were generic or asked about the wrong slot. Correct action counts give those routes credit.
- The browser smoke test used a live Rojak request and verified the AI card, **Use this**, and the existing Speak screen. It also showed the focused quantity prompt, a local emergency message and the offline Drink tile. The 27 hybrid HTTP checks covered v1 fields, native local fallback, consent, stale requests, failures and local review. The teammate’s browser suite, 126 hybrid checks, eight focused wording checks, 31 emergency checks, 83 Role B checks, seven Role C groups and 12 offline checks passed.

[Fresh fixtures](demo-blind-24.jsonl) · [Fresh case results](demo-fresh-results.jsonl) · [40-case rerun](demo-regression-results.jsonl) · [Blinded multilingual review](NATIVE_REVIEW.md)

## Emergency recognition stays separate

The same Java screen runs before ILMU with consent on or off. Known urgent cues and uncertain reports can return locally while the model is busy. The offline replay of the earlier 64 cases still reached **3/12 urgent routes and 0/8 exact safety checks**. Misses include fire, submersion, gas, severe bleeding paraphrases and reports whose time or source is unclear. Two expected check cases instead triggered urgent routing. One ordinary denial of fainting still triggered a check. This is a release blocker for patient use. The demo is for fictional internal testing.

[Offline safety trace](demo-safety-trace.jsonl) · [Startup and browser walkthrough](../docs/HYBRID_DEMO.md)

## Reproduce

The freeze manifest and scores describe the evaluated checkout before support for multiple suggestions per input.
Use that snapshot to reproduce this report.

Compile tests with the app and copy the phrase file. Run the fresh test through ILMU and the separate safety replay with no network.

```sh
mkdir -p out
find src tests -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d out
cp src/mywords/hybrid/phrases.psv out/mywords/hybrid/
shasum -a 256 -c evaluation/demo-engine-freeze.sha256
python3 evaluation/demo-eval.py fresh out /tmp/mywords-demo-fresh.jsonl
python3 evaluation/demo-eval.py safety out /tmp/mywords-demo-safety.jsonl
```

The old fixtures used by the `regression` and `safety` modes are in the adjacent hybrid preview checkout. The fresh fixture is part of this checkout.
