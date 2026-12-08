# V1 and Role C memory integration

Date: 8 December 2026 (MYT)

Submission baseline: current `main`, `6b6b15f36aef2691ffb722a348fc0a5b18782e97`.

## Storage and consent boundary

The V1 **Saved by you** phrasebook lives in the browser's `localStorage`. The
browser uses it for offline suggestions; it is not loaded into this Java memory
selection and is not sent to ILMU. Separately, `BrowserApp` may select Java
`Phrase` and `Feedback` records from `FileManager` for an online prompt, but only
when each record has `allowAIReuse=true` and matches the active profile,
partner, context and input. Profile AI permission and the current online choice
are also required. The V1 rejection handler currently creates feedback with
`allowAIReuse=false`; the V1 screen does not let a person turn that permission
on. Therefore this integration does not make browser-saved phrases reusable by
AI and does not enable AI reuse for new V1 rejection records.

## Behavior

For an online V1 suggestion, Java first reads phrase and feedback arrays scoped by
the active profile and selected partner. `MemoryManager` ranks only relevant
same-context records that separately allow AI reuse (up to three phrases and two
feedback records). These selected records are added to the V1 request snapshot
and quoted in the generation prompt as wording preferences. `PromptBuilder`
checks profile, partner, context and reuse permission again before adding any
example. The existing V1 validation, current-turn checks, final-card log and
offline fallback remain in place. With AI sharing or per-turn online sharing
off, no memory snapshot is sent to the provider.

## Checks run

- JDK 17 compilation of every `.java` file under `src/` and `tests/`: passed.
- `mywords.ai.V1MemoryPromptChecks`: passed, 12 assertions for profile, partner,
  context and reuse-permission filtering, plus the opt-out prompt.
- `mywords.logic.RoleCLogicChecks`: passed, 8 scenario groups.
- `mywords.web.V1BrowserChecks`: passed using fictional fixtures and a local
  loopback server. It checks the active profile/partner snapshot, selected
  consented memories, exclusion of other profiles/partners and unconsented
  records, V1 logging, fallback, and existing offline/session behavior.

No live AI request was made. These checks show that the request and prompt
respect the configured scope and consent rules; they do not measure wording
quality or clinical effectiveness.
