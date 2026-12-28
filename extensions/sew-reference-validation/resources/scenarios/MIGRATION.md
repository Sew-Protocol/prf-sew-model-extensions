# Scenario resource migration (PRF -> Sew)

Sew-owned scenarios were copied byte-for-byte from the PRF repository at
`integration-dev` `0cb3a369d80f` (`evaluation/scenarios/edn`). Ownership and
disposition per file: `docs/migration/scenario-ownership.tsv` in the PRF repo
(inventory PR `sew-suite-extraction-inventory`).

- 286 files moved; `edn/` holds the main corpus, `edn/appeal-primitive/` the
  appeal-primitive scenarios.
- **Case-collision pairs (12).** PRF held `DR-N-001..004`, `DR-O-001..003`,
  `DR-P-001..002`, `DR-Q-001..002`, `DR-R-001` (reversal-slashing family) and
  lower-case `dr-*` files (coverage series) with the *same* `:scenario-id` but
  different content. Both are preserved with logical ids unchanged. Path
  migration: upper-case `DR-*` keeps `edn/<name>`; lower-case `dr-*` moves to
  `edn/dispute-coverage/<name>`. Paths are unique case-insensitively
  (checked by `scenario-resources-test`).
- **S99 is excluded.** It is held out pending a restricted security review and
  must not be copied into Sew resources or generated artefacts.
- Kebab-case files and their snake_case generated exports (e.g. `S43_...` and
  `s43_...`) share historical ids; both are retained until the export is
  generated deterministically from the authoritative Sew definition.
- Files are unmodified, so scenario ids, expectations and negative controls are
  as they were in PRF.

## Single copy

Sew keeps one copy of its scenarios, under `scenarios/edn`. The earlier
`evaluation/scenarios/edn` mirror was removed; callers load
`scenarios/edn/<file>` instead. Only PRF-owned generic scenarios (for example
Y01 and Y04) are still read from the `evaluation/scenarios/edn` path, and those
come from PRF's benchmark data.

## Known stale definition: S19

`edn/S19_dr3-kleros-escalation-rejected-l0-resolves.edn` is the old PRF
definition, kept byte-identical. Replayed, it ends `fail`. The corrected
definition is `baseline/s19` in the Sew invariant scenarios
(`protocols/sew/invariant_scenarios/baseline.clj`, Sew PR #27). Do not treat this
EDN copy as a passing or authoritative scenario until it is regenerated from
`baseline/s19`; resource tests only check that it parses and that its path and id
layout are consistent.
