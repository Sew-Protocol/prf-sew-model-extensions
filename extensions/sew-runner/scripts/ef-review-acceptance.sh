#!/usr/bin/env bash
# Compact external-review acceptance gate for the Sew runner.
#
# Usage:
#   SEW_UBERJAR=/abs/path/prf-runner-sew-<version>-uber.jar \
#     bash scripts/ef-review-acceptance.sh
#
# Current invocation contract (repaired):
#   Sew's host entry is resolver-sim.protocols.sew.host. Commands run as
#     clojure -M -m resolver-sim.protocols.sew.host <command> ...
#   from extensions/sew-integration-tests, the only Sew project whose classpath
#   resolves (extensions/sew-runner alone fails dependency resolution because
#   prf-sew-protocol-model is declared both as a local and a git dependency).
#   The former `bb build:sew` task and `resolver-sim.cli.main` JAR entry do not
#   exist in this repository; this gate no longer builds a JAR itself.
#
# Known blockers (the gate fails loudly rather than skipping them):
#   1. run-scenario on S-DR-084: the host now defaults protocol-less scenarios
#      to sew-v1, so the execute phase replays. The replay outcome is still
#      :fail: create_escrow is rejected by held-custody admission
#      (:never-overrideable), because the production host does not select
#      Sew's operation capability (resolver-sim.protocols.sew.operation-selection/
#      selected-scenario), which the integration test runner does. This is the
#      first stage and stops the gate.
#   2. The EF packet stage needs a prebuilt Sew uberjar with a .provenance.json
#      sidecar (SEW_UBERJAR). No build task exists in this repository.
#   3. run-benchmark is resolved by registered id (sew/force-authorisation-
#      custody-v1) through the host's benchmark index and suite registry. PRF
#      rejects filesystem .edn manifests for canonical --run-root bundles, so
#      the script must not pass the manifest path. The PRF pin carries the fix
#      that prints failure messages and honours the host :suite-registry.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
SEW_HOST_PROJECT="$(cd "$PROJECT_DIR/../sew-integration-tests" && pwd)"
SEW_BENCHMARK_ID="sew/force-authorisation-custody-v1"
WORK="$(mktemp -d)"
CWD="$WORK/external-cwd"
SCENARIO_ROOT="$WORK/scenario"
BENCHMARK_ROOT="$WORK/benchmark"
MISSING_ROOT="$WORK/missing-evidence"
UNDECLARED_ROOT="$WORK/undeclared-evidence"
PACKET_ROOT="$CWD/review-packet"
TAMPERED_PACKET_ROOT="$WORK/tampered-packet"

cleanup() { rm -rf "$WORK"; }
trap cleanup EXIT

expect_fail() {
  if "$@"; then
    echo "FAIL: command unexpectedly succeeded: $*" >&2
    exit 1
  fi
}

require_absent() {
  if [ -e "$1" ]; then
    echo "FAIL: undeclared external-CWD output exists: $1" >&2
    find "$1" -maxdepth 3 -print >&2 || true
    exit 1
  fi
}

sew_host() {
  (cd "$SEW_HOST_PROJECT" && clojure -M -m resolver-sim.protocols.sew.host "$@")
}

run_scenario() {
  sew_host run-scenario \
    classpath:scenarios/edn/S-DR-084-evidence-after-settlement-rejected.edn \
    --run-root "$1"
}

verify_scenario() {
  sew_host verify-scenario --run-root "$1"
}

mkdir -p "$CWD"
cd "$CWD"

echo "=== EF canonical review acceptance ==="

run_scenario "$SCENARIO_ROOT"
verify_scenario "$SCENARIO_ROOT"

python3 - "$SCENARIO_ROOT" <<'PY'
import json, os, sys
root = sys.argv[1]
with open(os.path.join(root, "manifest/diagnostic-summary.json"), encoding="utf-8") as f:
    summary = json.load(f)
if not summary.get("scenario_id"):
    raise SystemExit("scenario diagnostic summary has no scenario_id")
missing = [
    os.path.join(root, summary.get("evidence", {}).get(key, ""))
    for key in ("trace_ref", "metrics_ref", "run_finalization_ref")
    if not os.path.isfile(os.path.join(root, summary.get("evidence", {}).get(key, "")))
]
if missing:
    raise SystemExit("scenario diagnostic references do not resolve: " + ", ".join(missing))
print("scenario diagnostic references resolve")
PY

sew_host run-benchmark "$SEW_BENCHMARK_ID" --run-root "$BENCHMARK_ROOT"
sew_host verify-benchmark --run-root "$BENCHMARK_ROOT"
python3 -c 'import json; x=json.load(open("'"$BENCHMARK_ROOT"'/completion.json")); assert x["lifecycle_status"] == "completed"; assert x["semantic_status"] in {"pass", "fail", "inconclusive"}; print("benchmark lifecycle and conclusion are distinct")'

# Completed roots are immutable by default.
expect_fail run_scenario "$SCENARIO_ROOT"

# Removing a registered artifact must fail independent scenario verification.
cp -a "$SCENARIO_ROOT" "$MISSING_ROOT"
rm "$MISSING_ROOT/manifest/diagnostic-summary.json"
expect_fail verify_scenario "$MISSING_ROOT"

# A forensic evidence file outside the committed evidence set must not be accepted.
cp -a "$SCENARIO_ROOT" "$UNDECLARED_ROOT"
FORENSIC_EVENT_DIR="$(find "$UNDECLARED_ROOT/scenarios" -type d -path "*/forensic/event-evidence" -print -quit)"
test -n "$FORENSIC_EVENT_DIR"
printf '{}' > "$FORENSIC_EVENT_DIR/undeclared-review-artifact.json"
expect_fail verify_scenario "$UNDECLARED_ROOT"

require_absent "$CWD/results"
require_absent "$CWD/prf-runs"
require_absent "$CWD/prf-artifacts"
require_absent "$CWD/target"

if [ -n "$(find "$CWD" -mindepth 1 -maxdepth 1 -print -quit)" ]; then
  echo "FAIL: external CWD contains undeclared files" >&2
  find "$CWD" -maxdepth 3 -print >&2
  exit 1
fi

echo "=== EF packet build and independent verification ==="
# The packet stage packages a prebuilt uberjar; this repository cannot build one.
if [ -z "${SEW_UBERJAR:-}" ] || [ ! -f "$SEW_UBERJAR" ] || [ ! -f "$SEW_UBERJAR.provenance.json" ]; then
  echo "EF packet stage blocked: set SEW_UBERJAR to a built Sew uberjar with a .provenance.json sidecar" >&2
  exit 2
fi
bash "$PROJECT_DIR/scripts/build-ef-review-packet.sh" review-packet
bash "$PACKET_ROOT/bin/verify-review-packet.sh" "$PACKET_ROOT"
test -s "$PACKET_ROOT/README.md"

# Recompute the ordinary checksum inventory after tampering, then require the
# manifest-to-completion check to detect the inconsistent declared outcome.
cp -a "$PACKET_ROOT" "$TAMPERED_PACKET_ROOT"
python3 - "$TAMPERED_PACKET_ROOT/REVIEW_PACKET_MANIFEST.json" <<'PY'
import json, sys
with open(sys.argv[1], encoding="utf-8") as f:
    manifest = json.load(f)
manifest["examples"][0]["semantic_outcome"] = "tampered"
with open(sys.argv[1], "w", encoding="utf-8") as f:
    json.dump(manifest, f, indent=2)
    f.write("\n")
PY
(
  cd "$TAMPERED_PACKET_ROOT"
  mapfile -t packet_files < <(find . -type f ! -name SHA256SUMS -printf '%P\n' | LC_ALL=C sort)
  java -cp bin/prf-runner-sew-0.1.0-uber.jar clojure.main -m resolver-sim.protocols.sew.host ref-file \
    "${packet_files[@]}" > SHA256SUMS
)
expect_fail bash "$TAMPERED_PACKET_ROOT/bin/verify-review-packet.sh" "$TAMPERED_PACKET_ROOT"

echo "PASS: external EF review path runs and verifies scenario and benchmark bundles"
echo "PASS: relative packet build, full packet checksums, and manifest outcome binding"
echo "PASS: completed-root reuse, missing evidence, and undeclared evidence are rejected"
