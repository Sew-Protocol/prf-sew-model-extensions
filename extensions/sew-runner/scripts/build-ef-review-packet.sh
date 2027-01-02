#!/usr/bin/env bash
# Create a reproducible external technical-review packet from the Sew source tree.
#
# Usage:
#   SEW_UBERJAR=/abs/path/prf-runner-sew-<version>-uber.jar \
#   PRF_CORE_ROOT=/abs/path/protocol-robustness-framework@e7b7abdbb331757027a9c5c8429d630a1c342bec \
#     bash scripts/build-ef-review-packet.sh /absolute/or/relative/output-dir
#
# Inputs and their owners:
#   - Sew uberjar + .provenance.json: SEW_UBERJAR (build with
#     scripts/build-sew-distribution.sh using the qualified PRF checkout).
#   - Sew scenarios S-DR-001, S-DR-084, S-NC-001, DR-N-002: Sew-owned, read from
#     extensions/sew-reference-validation/resources/scenarios/edn.
#   - Sew force-authorisation benchmark manifest: packages/sew-protocol-model.
#   - Y06 scenario, pro-rata liquidity vectors, review docs, packet verifier and
#     diagnostic renderer: PRF-owned, read from PRF_CORE_ROOT (a checkout at the
#     pinned PRF core revision). Preflight reports every missing input at once.
#
# Packet-internal commands use the Sew host entry on the packaged classpath:
#   java -cp <jar> clojure.main -m resolver-sim.protocols.sew.host <command>
# The PRF-owned packet verifier (copied from PRF_CORE_ROOT/scripts) still
# invokes the older `resolver-sim.cli.main` entry; that is an open item.

set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Usage: $0 OUTPUT_DIR" >&2
  exit 2
fi

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
REPO_ROOT="$(cd "$PROJECT_DIR/../.." && pwd)"
OUTPUT_DIR="$(python3 -c 'import os,sys; print(os.path.abspath(sys.argv[1]))' "$1")"
JAR="${SEW_UBERJAR:-}"
JAR_PROVENANCE="$JAR.provenance.json"
SEW_SCENARIO_DIR="$PROJECT_DIR/../sew-reference-validation/resources/scenarios/edn"
SEW_BENCHMARK="$REPO_ROOT/packages/sew-protocol-model/resources/benchmarks/packs/sew/force-authorisation-custody-v1.edn"
PRF="${PRF_CORE_ROOT:-}"

# Preflight: report every unavailable prerequisite before touching output.
missing=()
if [ -z "$JAR" ] || [ ! -f "$JAR" ]; then
  missing+=("SEW_UBERJAR (set to a built Sew uberjar)")
elif [ ! -f "$JAR_PROVENANCE" ]; then
  missing+=("$JAR_PROVENANCE")
fi
[ -n "$PRF" ] && [ -d "$PRF" ] || missing+=("PRF_CORE_ROOT (checkout at e7b7abdbb331757027a9c5c8429d630a1c342bec)")
for f in \
  "$SEW_SCENARIO_DIR/S-DR-001-basic-release-ruling.edn" \
  "$SEW_SCENARIO_DIR/S-DR-084-evidence-after-settlement-rejected.edn" \
  "$SEW_SCENARIO_DIR/S-NC-001-freeze-active-dispute-negative-control.edn" \
  "$SEW_SCENARIO_DIR/DR-N-002-reversal-slash-appeal-rejected.edn" \
  "$SEW_BENCHMARK"; do
  [ -f "$f" ] || missing+=("$f")
done
if [ -n "$PRF" ]; then
  for f in \
    "$PRF/packages/benchmark-data/evaluation/scenarios/edn/Y06_multi-party-pro-rata-shortfall.edn" \
    "$PRF/framework/resources/test-vectors/pro-rata/liquidity-fulfillment-liquidity-insufficient.json" \
    "$PRF/framework/resources/test-vectors/pro-rata/liquidity-fulfillment-liquidity-equal-buckets-dust.json" \
    "$PRF/docs/review/EF_REVIEW_GUIDE.md" \
    "$PRF/docs/review/SCENARIO_REVIEW_HIGHLIGHTS.md" \
    "$PRF/docs/review/PACKET_LAYOUT.md" \
    "$PRF/docs/benchmarks/BENCHMARK_ASSURANCE_SPEC_V1.md" \
    "$PRF/docs/specs/SEW_CUSTODY_EXPOSURE_V1.md" \
    "$PRF/scripts/verify-ef-review-packet.sh" \
    "$PRF/scripts/render_scenario_diagnostic.clj"; do
    [ -f "$f" ] || missing+=("$f")
  done
fi
if [ "${#missing[@]}" -gt 0 ]; then
  echo "EF packet preflight failed; unavailable prerequisites:" >&2
  printf '  - %s\n' "${missing[@]}" >&2
  exit 2
fi

if [ -e "$OUTPUT_DIR" ] && [ -n "$(find "$OUTPUT_DIR" -mindepth 1 -maxdepth 1 -print -quit)" ]; then
  echo "Review packet output must be absent or empty: $OUTPUT_DIR" >&2
  exit 2
fi
mkdir -p "$(dirname "$OUTPUT_DIR")"

# Distribution provenance records the committed Git revision used by PRF's
# builder. In a colocated jj workspace, `@` can be an empty working-copy change
# whose ID differs from that revision, so prefer Git's committed HEAD.
if git -C "$REPO_ROOT" rev-parse HEAD >/dev/null 2>&1; then
  VCS=git
  SOURCE_REVISION="$(git -C "$REPO_ROOT" rev-parse HEAD)"
elif jj --repository "$REPO_ROOT" root >/dev/null 2>&1; then
  VCS=jujutsu
  SOURCE_REVISION="$(jj --repository "$REPO_ROOT" log -r @- --no-graph -T commit_id 2>/dev/null | tr -d '\n')"
fi
if [ -z "$SOURCE_REVISION" ]; then
  echo "Unable to identify the source revision; refusing to build an unbound packet." >&2
  exit 2
fi

mkdir -p "$OUTPUT_DIR"/{bin,docs/specs,inputs/scenarios,inputs/benchmarks,inputs/test-vectors/pro-rata,evidence,diagnostics}
cp "$JAR" "$OUTPUT_DIR/bin/prf-runner-sew-0.1.0-uber.jar"
cp "$JAR_PROVENANCE" "$OUTPUT_DIR/DISTRIBUTION_PROVENANCE.json"
cp "$PRF/scripts/verify-ef-review-packet.sh" "$OUTPUT_DIR/bin/verify-review-packet-core.sh"
# The packet is a Sew application distribution. Keep the PRF-owned packet
# checks, but route CLI calls through Sew's actual entry namespace and wrap
# them with a caller-supplied expected application ID check.
sed -i 's/resolver-sim\.cli\.main/resolver-sim.protocols.sew.host/g' \
  "$OUTPUT_DIR/bin/verify-review-packet-core.sh"
sed -i 's/ -m resolver-sim\.protocols\.sew\.host / /g' \
  "$OUTPUT_DIR/bin/verify-review-packet-core.sh"
cp "$SCRIPT_DIR/verify-ef-review-packet.sh" "$OUTPUT_DIR/bin/verify-review-packet.sh"
chmod +x "$OUTPUT_DIR/bin/verify-review-packet.sh" "$OUTPUT_DIR/bin/verify-review-packet-core.sh"
cp "$PRF/docs/review/EF_REVIEW_GUIDE.md" "$OUTPUT_DIR/docs/REVIEW_GUIDE.md"
cp "$PRF/docs/review/SCENARIO_REVIEW_HIGHLIGHTS.md" "$OUTPUT_DIR/docs/SCENARIO_REVIEW_HIGHLIGHTS.md"
cp "$PRF/docs/review/PACKET_LAYOUT.md" "$OUTPUT_DIR/docs/PACKET_LAYOUT.md"
cp "$PRF/docs/benchmarks/BENCHMARK_ASSURANCE_SPEC_V1.md" "$OUTPUT_DIR/docs/BENCHMARK_ASSURANCE_SPEC_V1.md"
cp "$PRF/docs/specs/SEW_CUSTODY_EXPOSURE_V1.md" "$OUTPUT_DIR/docs/specs/SEW_CUSTODY_EXPOSURE_V1.md"

for scenario in \
  S-DR-001-basic-release-ruling.edn \
  S-DR-084-evidence-after-settlement-rejected.edn \
  S-NC-001-freeze-active-dispute-negative-control.edn \
  DR-N-002-reversal-slash-appeal-rejected.edn; do
  cp "$SEW_SCENARIO_DIR/$scenario" "$OUTPUT_DIR/inputs/scenarios/$scenario"
done
cp "$PRF/packages/benchmark-data/evaluation/scenarios/edn/Y06_multi-party-pro-rata-shortfall.edn" \
   "$OUTPUT_DIR/inputs/scenarios/Y06_multi-party-pro-rata-shortfall.edn"
cp "$SEW_BENCHMARK" "$OUTPUT_DIR/inputs/benchmarks/force-authorisation-custody-v1.edn"
# These are calculator-reference inputs, not replay witnesses for Y06.
cp "$PRF/framework/resources/test-vectors/pro-rata/liquidity-fulfillment-liquidity-insufficient.json" \
   "$OUTPUT_DIR/inputs/test-vectors/pro-rata/liquidity-fulfillment-liquidity-insufficient.json"
cp "$PRF/framework/resources/test-vectors/pro-rata/liquidity-fulfillment-liquidity-equal-buckets-dust.json" \
   "$OUTPUT_DIR/inputs/test-vectors/pro-rata/liquidity-fulfillment-liquidity-equal-buckets-dust.json"

PACKET_JAR="$OUTPUT_DIR/bin/prf-runner-sew-0.1.0-uber.jar"
PACKET_CLI=(java -cp "$PACKET_JAR" clojure.main -m resolver-sim.protocols.sew.host)

# Emit canonical sha256:<hex> references for packet-relative paths using the
# packaged jar itself, so the packet is self-hosting.
packet_refs() {
  ( cd "$OUTPUT_DIR" && "${PACKET_CLI[@]}" ref-file "$@" )
}

MANIFEST_REFS="$(mktemp)"
trap 'rm -f "$MANIFEST_REFS"' EXIT
packet_refs \
  bin/prf-runner-sew-0.1.0-uber.jar \
  DISTRIBUTION_PROVENANCE.json \
  inputs/scenarios/S-DR-084-evidence-after-settlement-rejected.edn \
  inputs/scenarios/Y06_multi-party-pro-rata-shortfall.edn \
  inputs/scenarios/S-NC-001-freeze-active-dispute-negative-control.edn \
  inputs/scenarios/S-DR-001-basic-release-ruling.edn \
  inputs/scenarios/DR-N-002-reversal-slash-appeal-rejected.edn \
  docs/specs/SEW_CUSTODY_EXPOSURE_V1.md \
  inputs/benchmarks/force-authorisation-custody-v1.edn \
  inputs/test-vectors/pro-rata/liquidity-fulfillment-liquidity-insufficient.json \
  inputs/test-vectors/pro-rata/liquidity-fulfillment-liquidity-equal-buckets-dust.json \
  > "$MANIFEST_REFS"

ref_for() {
  awk -v target="$1" '$2 == target {print $1}' "$MANIFEST_REFS"
}

JAR_REF="$(ref_for bin/prf-runner-sew-0.1.0-uber.jar)"
if [ -z "$JAR_REF" ]; then
  echo "Failed to compute canonical jar reference via ref-file" >&2
  exit 2
fi

{
  echo "packet_schema_version=prf-ef-review-packet.v1"
  echo "built_jar=bin/prf-runner-sew-0.1.0-uber.jar"
  echo "build_timestamp_utc=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "repository_vcs=$VCS"
  echo "repository_commit=$SOURCE_REVISION"
  echo "distribution_provenance=DISTRIBUTION_PROVENANCE.json"
  echo "jar_sha256=$JAR_REF"
} > "$OUTPUT_DIR/PROVENANCE.txt"

(
  cd "$OUTPUT_DIR/evidence"
  "${PACKET_CLI[@]}" run-scenario "classpath:scenarios/edn/S-DR-084-evidence-after-settlement-rejected.edn" \
    --run-root scenario-rejected
  "${PACKET_CLI[@]}" verify-scenario --run-root scenario-rejected
  "${PACKET_CLI[@]}" run-scenario "$OUTPUT_DIR/inputs/scenarios/Y06_multi-party-pro-rata-shortfall.edn" \
    --run-root scenario-pro-rata
  "${PACKET_CLI[@]}" verify-scenario --run-root scenario-pro-rata
  # This scenario reaches an unsuppressed invariant violation. Its non-zero
  # semantic outcome is expected; the completed package must still verify.
  if "${PACKET_CLI[@]}" run-scenario "$OUTPUT_DIR/inputs/scenarios/S-NC-001-freeze-active-dispute-negative-control.edn" \
       --run-root scenario-semantic-failure; then
    echo "Expected S-NC-001 to conclude with a semantic failure" >&2
    exit 1
  fi
  "${PACKET_CLI[@]}" verify-scenario --run-root scenario-semantic-failure
  python3 - "$OUTPUT_DIR/evidence/scenario-semantic-failure/completion.json" <<'PY'
import json, sys
with open(sys.argv[1], encoding="utf-8") as f:
    completion = json.load(f)
if completion.get("lifecycle_status") != "completed" or completion.get("semantic_status") != "fail":
    raise SystemExit("S-NC-001 did not complete with the expected semantic failure")
PY
  "${PACKET_CLI[@]}" run-benchmark sew/force-authorisation-custody-v1 \
    --run-root benchmark-force-authorisation
  "${PACKET_CLI[@]}" verify-benchmark --run-root benchmark-force-authorisation
)

# Derived reviewer aid. It is deliberately outside the immutable scenario
# bundle, so its generation cannot alter registry or finalization commitments.
(
  cd "$PRF"
  clojure -M "$PRF/scripts/render_scenario_diagnostic.clj" \
    "$OUTPUT_DIR/evidence/scenario-semantic-failure" \
    --focus first-failure \
    --output-dir "$OUTPUT_DIR/diagnostics/scenario-semantic-failure" \
    > /dev/null
)

REJECTED_INPUT_REF="$(ref_for inputs/scenarios/S-DR-084-evidence-after-settlement-rejected.edn)"
PRO_RATA_INPUT_REF="$(ref_for inputs/scenarios/Y06_multi-party-pro-rata-shortfall.edn)"
FAILURE_INPUT_REF="$(ref_for inputs/scenarios/S-NC-001-freeze-active-dispute-negative-control.edn)"
CUSTODY_EXPOSURE_SPEC_REF="$(ref_for docs/specs/SEW_CUSTODY_EXPOSURE_V1.md)"
BENCHMARK_INPUT_REF="$(ref_for inputs/benchmarks/force-authorisation-custody-v1.edn)"
PRO_RATA_INSUFFICIENT_VECTOR_REF="$(ref_for inputs/test-vectors/pro-rata/liquidity-fulfillment-liquidity-insufficient.json)"
PRO_RATA_DUST_VECTOR_REF="$(ref_for inputs/test-vectors/pro-rata/liquidity-fulfillment-liquidity-equal-buckets-dust.json)"
SCENARIO_BASIC_INPUT_REF="$(ref_for inputs/scenarios/S-DR-001-basic-release-ruling.edn)"
SCENARIO_REVERSAL_INPUT_REF="$(ref_for inputs/scenarios/DR-N-002-reversal-slash-appeal-rejected.edn)"
DIST_PROVENANCE_REF="$(ref_for DISTRIBUTION_PROVENANCE.json)"
SCENARIO_REJECTED_OUTCOME="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1], encoding="utf-8"))["semantic_status"])' "$OUTPUT_DIR/evidence/scenario-rejected/completion.json")"
SCENARIO_PRO_RATA_OUTCOME="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1], encoding="utf-8"))["semantic_status"])' "$OUTPUT_DIR/evidence/scenario-pro-rata/completion.json")"
SCENARIO_FAILURE_OUTCOME="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1], encoding="utf-8"))["semantic_status"])' "$OUTPUT_DIR/evidence/scenario-semantic-failure/completion.json")"
BENCHMARK_OUTCOME="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1], encoding="utf-8"))["semantic_status"])' "$OUTPUT_DIR/evidence/benchmark-force-authorisation/completion.json")"

# Canonical ref for the value-at-risk projection derived for the Y06 shortfall
# example (written by the run above).
PRO_RATA_VAR_JSON="evidence/scenario-pro-rata/manifest/summary.json"
PRO_RATA_VAR_REF="$(packet_refs "$PRO_RATA_VAR_JSON" | awk -v t="$PRO_RATA_VAR_JSON" '$2 == t {print $1}')"
if [ -z "$PRO_RATA_VAR_REF" ]; then
  echo "Failed to compute value-at-risk ref for $PRO_RATA_VAR_JSON" >&2
  exit 2
fi

cat > "$OUTPUT_DIR/REVIEW_PACKET_MANIFEST.json" <<EOF
{
  "schema_version": "prf-ef-review-packet-manifest.v1",
  "jar": {
    "path": "bin/prf-runner-sew-0.1.0-uber.jar",
    "sha256": "$JAR_REF"
  },
  "provenance_ref": "PROVENANCE.txt",
  "distribution_provenance": {
    "path": "DISTRIBUTION_PROVENANCE.json",
    "sha256": "$DIST_PROVENANCE_REF",
    "source_revision": "$SOURCE_REVISION"
  },
  "additional_inputs": [
    {"path": "inputs/scenarios/S-DR-001-basic-release-ruling.edn", "sha256": "$SCENARIO_BASIC_INPUT_REF", "role": "included reference scenario; not replayed in this packet"},
    {"path": "inputs/scenarios/DR-N-002-reversal-slash-appeal-rejected.edn", "sha256": "$SCENARIO_REVERSAL_INPUT_REF", "role": "included reference scenario; not replayed in this packet"}
  ],
  "evidence_profiles": [
    {
      "id": "sew-custody-exposure.v1",
      "path": "docs/specs/SEW_CUSTODY_EXPOSURE_V1.md",
      "sha256": "$CUSTODY_EXPOSURE_SPEC_REF",
      "role": "custody-at-settlement-deadline evidence profile",
      "instantiated_by": "benchmark-force-authorisation"
    }
  ],
  "reference_vectors": [
    {
      "path": "inputs/test-vectors/pro-rata/liquidity-fulfillment-liquidity-insufficient.json",
      "sha256": "$PRO_RATA_INSUFFICIENT_VECTOR_REF",
      "role": "independent deterministic calculator reference; not a Y06 replay witness"
    },
    {
      "path": "inputs/test-vectors/pro-rata/liquidity-fulfillment-liquidity-equal-buckets-dust.json",
      "sha256": "$PRO_RATA_DUST_VECTOR_REF",
      "role": "deterministic rounding and dust calculator reference; not a Y06 replay witness"
    }
  ],
  "examples": [
    {
      "id": "scenario-rejected",
      "input": "inputs/scenarios/S-DR-084-evidence-after-settlement-rejected.edn",
      "input_sha256": "$REJECTED_INPUT_REF",
      "bundle_root": "evidence/scenario-rejected",
      "semantic_outcome": "$SCENARIO_REJECTED_OUTCOME",
      "verify": ["verify-scenario", "--run-root", "evidence/scenario-rejected"]
    },
    {
      "id": "scenario-pro-rata",
      "input": "inputs/scenarios/Y06_multi-party-pro-rata-shortfall.edn",
      "input_sha256": "$PRO_RATA_INPUT_REF",
      "bundle_root": "evidence/scenario-pro-rata",
      "semantic_outcome": "$SCENARIO_PRO_RATA_OUTCOME",
      "verify": ["verify-scenario", "--run-root", "evidence/scenario-pro-rata"],
      "value_at_risk": {
        "path": "$PRO_RATA_VAR_JSON",
        "sha256": "$PRO_RATA_VAR_REF",
        "field": "value_at_risk_overview",
        "observation_path": "evidence/scenario-pro-rata/manifest/value-at-risk.json",
        "role": "multi-party pro-rata shortfall: 3000 USDC protected, 0.6 available ratio, 1200 USDC at risk",
        "authoritative": false
      }
    },
    {
      "id": "scenario-semantic-failure",
      "input": "inputs/scenarios/S-NC-001-freeze-active-dispute-negative-control.edn",
      "input_sha256": "$FAILURE_INPUT_REF",
      "bundle_root": "evidence/scenario-semantic-failure",
      "semantic_outcome": "$SCENARIO_FAILURE_OUTCOME",
      "verify": ["verify-scenario", "--run-root", "evidence/scenario-semantic-failure"],
      "derived_diagnostic": {
        "mermaid": "diagnostics/scenario-semantic-failure/diagnostic.mmd",
        "markdown": "diagnostics/scenario-semantic-failure/diagnostic.md",
        "authoritative": false
      }
    },
    {
      "id": "benchmark-force-authorisation",
      "input": "inputs/benchmarks/force-authorisation-custody-v1.edn",
      "input_sha256": "$BENCHMARK_INPUT_REF",
      "bundle_root": "evidence/benchmark-force-authorisation",
      "semantic_outcome": "$BENCHMARK_OUTCOME",
      "verify": ["verify-benchmark", "--run-root", "evidence/benchmark-force-authorisation"]
    }
  ]
}
EOF

cat > "$OUTPUT_DIR/README.md" <<'PACKET_README'
# EF technical review packet

This packet contains a prebuilt Sew runner, selected review inputs,
generated evidence bundles, and a self-contained verifier. It supports
technical review; it is not a production security certification or an EF
endorsement.

The source revision and reviewed binary identity are recorded in
`PROVENANCE.txt` and `DISTRIBUTION_PROVENANCE.json`.

Verify the packet from its root with `bin/verify-review-packet.sh .`. The
checksums detect changes relative to the packet's checksum inventory, but that
inventory is included in the packet; obtain a trusted digest independently
before treating it as an authenticity anchor.

## Included Scenarios
The packet replays these scenarios:

- S-DR-084-evidence-after-settlement-rejected.edn
- S-NC-001-freeze-active-dispute-negative-control.edn
- Y06_multi-party-pro-rata-shortfall.edn

It also includes `S-DR-001-basic-release-ruling.edn` and
`DR-N-002-reversal-slash-appeal-rejected.edn` as reference inputs; these are
not replayed in this packet.

## Key Artifacts
- `evidence/scenario-pro-rata/manifest/canonical-integrity.json` - Unsigned canonical integrity assurance
- `evidence/scenario-pro-rata/manifest/forensic-claims-status.json` - Forensic claims status
- `evidence/scenario-pro-rata/manifest/verdict-policy.json` - Verdict policy for outcome determination
- `evidence/scenario-pro-rata/manifest/artifacts.json` - Artifact registry
- `evidence/scenario-pro-rata/manifest/summary.json` - Summary with value-at-risk
- `diagnostics/scenario-semantic-failure/` - Semantic failure diagnostic

## Verification Commands
```bash
CLI="java -cp bin/prf-runner-sew-0.1.0-uber.jar clojure.main -m resolver-sim.protocols.sew.host"

$CLI verify-scenario --run-root evidence/scenario-pro-rata
$CLI verify-scenario --run-root evidence/scenario-rejected
$CLI verify-scenario --run-root evidence/scenario-semantic-failure
$CLI verify-benchmark --run-root evidence/benchmark-force-authorisation
```

## Documentation References
- [`docs/PACKET_LAYOUT.md`](docs/PACKET_LAYOUT.md) - Packet structure and conventions
- [`docs/REVIEW_GUIDE.md`](docs/REVIEW_GUIDE.md) - Review commands and procedures
- [`docs/SCENARIO_REVIEW_HIGHLIGHTS.md`](docs/SCENARIO_REVIEW_HIGHLIGHTS.md) - Scenario review priorities
- [`docs/BENCHMARK_ASSURANCE_SPEC_V1.md`](docs/BENCHMARK_ASSURANCE_SPEC_V1.md) - Assurance spec reference

## Quick Start
```bash
# Verify this packet from its root
bin/verify-review-packet.sh .
```

## Directory Layout
```text
output-dir/
├── bin/                          # JAR and verification scripts
├── docs/                         # Documentation copies
│   ├── REVIEW_GUIDE.md
│   ├── SCENARIO_REVIEW_HIGHLIGHTS.md
│   ├── PACKET_LAYOUT.md
│   ├── BENCHMARK_ASSURANCE_SPEC_V1.md
│   └── specs/                    # Additional specs
├── inputs/                       # Input scenario and benchmark files
│   ├── scenarios/                # Scenario EDN files
│   ├── benchmarks/               # Benchmark definitions
│   └── test-vectors/             # Test vectors
├── evidence/                     # Generated evidence bundles
│   ├── scenario-pro-rata/        # Y06 multi-party pro-rata shortfall
│   ├── scenario-rejected/        # S-DR-084 evidence after settlement rejected
│   └── scenario-semantic-failure/ # Semantic failure diagnostic
├── diagnostics/                  # Diagnostic outputs
├── REVIEW_PACKET_MANIFEST.json   # Manifest of all packet contents
├── SHA256SUMS                    # SHA256 checksums for verification
├── PROVENANCE.txt                # Provenance metadata
├── DISTRIBUTION_PROVENANCE.json  # Build-produced JAR metadata
└── README.md                     # This file
```

PACKET_README

(
  cd "$OUTPUT_DIR"
  mapfile -t PACKET_FILES < <(find . -type f ! -name SHA256SUMS -printf '%P\n' | LC_ALL=C sort)
  if [ "${#PACKET_FILES[@]}" -eq 0 ]; then
    echo "Packet contains no files to checksum" >&2
    exit 2
  fi
  "${PACKET_CLI[@]}" ref-file "${PACKET_FILES[@]}" > SHA256SUMS
)

echo "Review packet created: $OUTPUT_DIR"
