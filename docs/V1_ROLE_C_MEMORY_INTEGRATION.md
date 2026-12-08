# V1 and Role C memory integration

Date: 8 December 2026 (MYT)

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
