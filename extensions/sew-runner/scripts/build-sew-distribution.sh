#!/usr/bin/env bash
# Build Sew's executable distribution through PRF's generic application task.
#
# Usage:
#   PRF_BUILD_ROOT=/checkout/of/PRF-at-e7b7abdbb331757027a9c5c8429d630a1c342bec \
#     bash scripts/build-sew-distribution.sh [output.jar]
#
# The PRF checkout must contain the generic :application build variant. The
# application project and entry namespace remain Sew-owned; PRF contributes
# only the generic uberjar/bootstrap and provenance machinery.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SEW_ROOT="$(cd "$SCRIPT_DIR/../../.." && pwd)"
PRF_ROOT="${PRF_BUILD_ROOT:-}"
OUTPUT_INPUT="${1:-$SEW_ROOT/target/prf-runner-sew-0.1.0-uber.jar}"
OUTPUT="$(python3 -c 'import os,sys; print(os.path.abspath(sys.argv[1]))' "$OUTPUT_INPUT")"
PROJECT="$SEW_ROOT/extensions/sew-integration-tests/deps.edn"
APPLICATION_ID="sew"
# Keep dependency checkout writes out of restricted home-directory caches.
export GITLIBS="${GITLIBS:-${TMPDIR:-/tmp}/sew-gitlibs}"
ENTRY_NS="resolver-sim.protocols.sew.host"

if [ -z "$PRF_ROOT" ] || [ ! -f "$PRF_ROOT/deps.edn" ] || [ ! -f "$PRF_ROOT/scripts/build.clj" ]; then
  echo "Set PRF_BUILD_ROOT to the qualified PRF checkout containing the generic application build task." >&2
  exit 2
fi
if ! rg -q 'variant application' "$PRF_ROOT/scripts/build.clj"; then
  echo "PRF_BUILD_ROOT does not contain the generic :application build task." >&2
  exit 2
fi
if [ ! -f "$PROJECT" ]; then
  echo "Sew executable project descriptor is missing: $PROJECT" >&2
  exit 2
fi

mkdir -p "$(dirname "$OUTPUT")"
RESOLVED_PROJECT="$(mktemp "${TMPDIR:-/tmp}/sew-application-deps.XXXXXX.edn")"
trap 'rm -f "$RESOLVED_PROJECT"' EXIT
# tools.deps resolves :local/root against its process working directory. The
# generic PRF build runs from PRF_ROOT, so stage an equivalent project descriptor
# with Sew's local roots made absolute. Keep it alongside the original Sew
# project only for source-repository discovery and remove it on exit.
python3 - "$PROJECT" "$RESOLVED_PROJECT" <<'PY'
from pathlib import Path
import re
import sys

source = Path(sys.argv[1]).resolve()
target = Path(sys.argv[2])
text = source.read_text()
text = re.sub(
    r'(:local/root\s+)"([^"]+)"',
    lambda match: match.group(1) + '"' + str((source.parent / match.group(2)).resolve()) + '"',
    text,
)
target.write_text(text)
PY
PROJECT_EDN="\"$RESOLVED_PROJECT\""
OUTPUT_EDN="\"$OUTPUT\""
APPLICATION_ID_EDN="\"$APPLICATION_ID\""

(cd "$PRF_ROOT" && clojure -Srepro -T:build uberjar \
  :variant application \
  :project "$PROJECT_EDN" \
  :application-id "$APPLICATION_ID_EDN" \
  :entry-ns "$ENTRY_NS" \
  :output "$OUTPUT_EDN" \
  :source-revision "\"$(git -C "$SEW_ROOT" rev-parse HEAD)\"")

test -s "$OUTPUT"
test -s "$OUTPUT.provenance.json"
echo "Built Sew executable: $OUTPUT"
echo "Provenance sidecar: $OUTPUT.provenance.json"
