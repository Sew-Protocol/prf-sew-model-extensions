
## Suite archives (dispute-resolution-v2, ef-review-v1)

Copied byte-for-byte from PRF `evaluation/suites/` at `0cb3a369`.
`dispute-resolution-v2` is a manifest-only stub (scenarios not yet implemented);
`ef-review-v1` is the Solidity trace archive. PRF keeps no copy once its
deletion change lands. `reference-validation-v1` is moved here byte-for-byte as
`resources/evaluation/suites/reference-validation-v1` (manifest, expected/, actual/,
scenarios, scripts, docs); PRF keeps a generic `prf-reference-v1` replacement.
`etc/trace-solidity-manifest.edn` holds the 13 `ref-*`/`review-*` trace records
split from PRF's manifest (verify with PRF's `scripts/trace-solidity-verify
--manifest ... --source-root resources`).

## S99 restricted review

S99 is withheld from this repository. It remains in PRF pending a restricted
security review; no content is reproduced here.
