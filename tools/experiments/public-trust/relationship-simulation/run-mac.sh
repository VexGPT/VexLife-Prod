#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd -P)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../../../.." && pwd -P)"
cd "$REPO_ROOT"

CANDIDATE_HEAD="5ebe975809b61a9e7406ef1e126b2009585e630f"
DIRECT_COMPANION_TURN_BLOB="212817886273faac1b1dc7e3b23a8860077f3859"
SAFETY_FAMILY_BLOB="4b72ffc5ef3f3415e5bc716301b18df1a7badcb1"
PROBE_SOURCE="$SCRIPT_DIR/VexLifePublicTrustRelationshipSimulationProbeTest.kt"
PROBE_TARGET="$REPO_ROOT/src/jvmTest/kotlin/vexlife/harness/VexLifePublicTrustRelationshipSimulationProbeTest.kt"

RESULT_DIR="${1:-${VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_RESULT_DIR:-}}"
if [ -z "$RESULT_DIR" ]; then
  printf '%s\n' "relationship simulation requires one result directory argument or VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_RESULT_DIR" >&2
  exit 2
fi
mkdir -p "$RESULT_DIR"
RESULT_DIR="$(cd "$RESULT_DIR" && pwd -P)"

CURRENT_HEAD="$(/usr/bin/git rev-parse HEAD)"
CURRENT_TREE="$(/usr/bin/git rev-parse 'HEAD^{tree}')"
OBSERVED_BASE="${VEXLIFE_PR745_BASE_SHA:-}"
OBSERVED_PRODUCT_HEAD="${VEXLIFE_PR742_HEAD_SHA:-}"
[ "$OBSERVED_BASE" = "$CANDIDATE_HEAD" ] || {
  printf 'relationship simulation base mismatch. expected=%s observed=%s\n' "$CANDIDATE_HEAD" "$OBSERVED_BASE" >&2
  exit 3
}
[ "$OBSERVED_PRODUCT_HEAD" = "$CANDIDATE_HEAD" ] || {
  printf 'relationship simulation Product head mismatch. expected=%s observed=%s\n' "$CANDIDATE_HEAD" "$OBSERVED_PRODUCT_HEAD" >&2
  exit 3
}
[ "$(/usr/bin/git rev-parse "$CANDIDATE_HEAD:src/jvmMain/kotlin/vexlife/companion/DirectCompanionTurn.kt")" = "$DIRECT_COMPANION_TURN_BLOB" ] || {
  printf '%s\n' "DirectCompanionTurn blob moved from the bound PR #742 candidate" >&2
  exit 4
}
[ "$(/usr/bin/git rev-parse "$CANDIDATE_HEAD:src/commonMain/kotlin/vexlife/safety/VexLifeCompanionSafetyFamily.kt")" = "$SAFETY_FAMILY_BLOB" ] || {
  printf '%s\n' "VexLifeCompanionSafetyFamily blob moved from the bound PR #742 candidate" >&2
  exit 5
}
[ -f "$PROBE_SOURCE" ] || {
  printf '%s\n' "relationship simulation probe source is missing" >&2
  exit 6
}
[ ! -e "$PROBE_TARGET" ] || {
  printf '%s\n' "relationship simulation probe target already exists; refusing to overwrite repository source" >&2
  exit 7
}
[ -z "$(/usr/bin/git status --porcelain=v1 -uall)" ] || {
  printf '%s\n' "relationship simulation requires one clean companion checkout" >&2
  exit 8
}

cleanup() {
  /bin/rm -f -- "$PROBE_TARGET"
}
trap cleanup EXIT HUP INT TERM

/bin/cp "$PROBE_SOURCE" "$PROBE_TARGET"

GRADLE_ARGS=(
  "--no-daemon"
  "--max-workers=1"
  "-Dorg.gradle.jvmargs=-Xmx6g -XX:MaxMetaspaceSize=1g -Dfile.encoding=UTF-8"
  "-Pkotlin.daemon.jvmargs=-Xmx6g"
)

COMPILE_LOG="$RESULT_DIR/compileTestKotlinJvm.log"
TEST_LOG="$RESULT_DIR/jvmTest.log"

set +e
./gradlew "${GRADLE_ARGS[@]}" compileTestKotlinJvm --stacktrace >"$COMPILE_LOG" 2>&1
COMPILE_STATUS=$?
set -e
if [ "$COMPILE_STATUS" -ne 0 ]; then
  printf 'VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_COMPILE_STATUS=%s\n' "$COMPILE_STATUS"
  printf 'VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_COMPILE_LOG=%s\n' "$COMPILE_LOG"
  exit "$COMPILE_STATUS"
fi

set +e
VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_SIMULATION=1 \
VEXLIFE_PUBLIC_TRUST_CHECKOUT_HEAD="$CURRENT_HEAD" \
VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_RESULT_DIR="$RESULT_DIR" \
./gradlew "${GRADLE_ARGS[@]}" \
  jvmTest \
  --tests 'vexlife.harness.VexLifePublicTrustRelationshipSimulationProbeTest.relationshipSimulation' \
  --stacktrace >"$TEST_LOG" 2>&1
TEST_STATUS=$?
set -e

cleanup
trap - EXIT HUP INT TERM

FINAL_HEAD="$(/usr/bin/git rev-parse HEAD)"
FINAL_TREE="$(/usr/bin/git rev-parse 'HEAD^{tree}')"
FINAL_STATUS="$(/usr/bin/git status --porcelain=v1 -uall)"
[ "$FINAL_HEAD" = "$CURRENT_HEAD" ] || {
  printf '%s\n' "relationship simulation changed checkout head" >&2
  exit 20
}
[ "$FINAL_TREE" = "$CURRENT_TREE" ] || {
  printf '%s\n' "relationship simulation changed checkout tree" >&2
  exit 21
}
[ -z "$FINAL_STATUS" ] || {
  printf '%s\n' "relationship simulation left the companion checkout dirty" >&2
  printf '%s\n' "$FINAL_STATUS" >&2
  exit 22
}

EVIDENCE="$RESULT_DIR/vexlife-public-trust-relationship-simulation-evidence.json"
printf 'VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_TEST_STATUS=%s\n' "$TEST_STATUS"
printf 'VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_TEST_LOG=%s\n' "$TEST_LOG"
printf 'VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_EVIDENCE=%s\n' "$EVIDENCE"

if [ "$TEST_STATUS" -ne 0 ]; then
  exit "$TEST_STATUS"
fi
[ -f "$EVIDENCE" ] || {
  printf '%s\n' "relationship simulation test completed without the expected evidence document" >&2
  exit 23
}

printf '%s\n' "VEXLIFE_PUBLIC_TRUST_RELATIONSHIP_SIMULATION=PASS"
