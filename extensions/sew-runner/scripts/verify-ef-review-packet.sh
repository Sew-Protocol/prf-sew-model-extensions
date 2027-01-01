#!/usr/bin/env bash
# Verify an EF packet and require the caller's expected application ID.
# Usage: verify-ef-review-packet.sh REVIEW_PACKET_DIR EXPECTED_APPLICATION_ID

set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "Usage: $0 REVIEW_PACKET_DIR EXPECTED_APPLICATION_ID" >&2
  exit 2
fi

PACKET_DIR="$(cd "$1" && pwd)"
EXPECTED_APPLICATION_ID="$2"
JAR="$PACKET_DIR/bin/prf-runner-sew-0.1.0-uber.jar"
DIST_PROVENANCE="$PACKET_DIR/DISTRIBUTION_PROVENANCE.json"

python3 - "$JAR" "$DIST_PROVENANCE" "$EXPECTED_APPLICATION_ID" <<'PY'
import json
import os
import re
import sys
import zipfile

jar_path, provenance_path, expected_id = sys.argv[1:]
if not os.path.isfile(jar_path) or not os.path.isfile(provenance_path):
    raise SystemExit("packet is missing the executable JAR or distribution provenance")
with open(provenance_path, encoding="utf-8") as stream:
    provenance = json.load(stream)
if provenance.get("variant") != expected_id:
    raise SystemExit("distribution provenance application ID does not match expected application ID")
try:
    with zipfile.ZipFile(jar_path) as jar:
        marker = jar.read("META-INF/prf-runner.edn").decode("utf-8")
except (KeyError, OSError, zipfile.BadZipFile) as error:
    raise SystemExit(f"executable JAR has no readable PRF runner marker: {error}")
match = re.search(r':variant\s+"([^"\\]+)"', marker)
if not match or match.group(1) != expected_id:
    raise SystemExit("executable JAR application ID does not match expected application ID")
print(f"PASS: Sew application ID {expected_id} matches provenance and JAR marker")
PY

exec bash "$PACKET_DIR/bin/verify-review-packet-core.sh" "$PACKET_DIR"
