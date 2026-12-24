# sew-integration-tests

Sew-dependent tests moved out of protocol-robustness-framework (PRF) in Step 5.
Run from this directory: `clojure -M:test` (part of scripts/test.sh once PRF is pinned).; 30 are recorded in
`known-gaps.edn` (untriaged regressions of the move or environment needs: PRF
data paths, XTDB). They are not part of `scripts/test.sh` until the PRF pin is
bumped to a revision containing the host capabilities used here, and the known
gaps are triaged.
