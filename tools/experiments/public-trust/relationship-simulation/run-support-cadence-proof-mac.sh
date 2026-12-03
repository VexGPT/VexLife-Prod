#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd -P)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../../../.." && pwd -P)"
cd "$REPO_ROOT"

CANDIDATE_HEAD="5ebe975809b61a9e7406ef1e126b2009585e630f"
CURRENT_HEAD="$(/usr/bin/git rev-parse HEAD)"
CURRENT_TREE="$(/usr/bin/git rev-parse 'HEAD^{tree}')"
OBSERVED_BASE="${VEXLIFE_PR745_BASE_SHA:-}"
OBSERVED_PRODUCT_HEAD="${VEXLIFE_PR742_HEAD_SHA:-}"
[ "$OBSERVED_BASE" = "$CANDIDATE_HEAD" ] || {
  printf 'support-cadence proof base mismatch. expected=%s observed=%s\n' "$CANDIDATE_HEAD" "$OBSERVED_BASE" >&2
  exit 3
}
[ "$OBSERVED_PRODUCT_HEAD" = "$CANDIDATE_HEAD" ] || {
  printf 'support-cadence proof Product head mismatch. expected=%s observed=%s\n' "$CANDIDATE_HEAD" "$OBSERVED_PRODUCT_HEAD" >&2
  exit 3
}

RESULT_DIR="${1:-}"
[ -n "$RESULT_DIR" ] || {
  printf '%s\n' "support-cadence proof requires one result directory" >&2
  exit 4
}
mkdir -p "$RESULT_DIR"
RESULT_DIR="$(cd "$RESULT_DIR" && pwd -P)"

NODE_BIN="$(command -v node 2>/dev/null || true)"
if [ -z "$NODE_BIN" ]; then
  for C in /opt/homebrew/bin/node /usr/local/bin/node /usr/bin/node; do
    if [ -x "$C" ] && [ -f "$C" ]; then NODE_BIN="$C"; break; fi
  done
fi
[ -n "$NODE_BIN" ] || {
  printf '%s\n' "support-cadence proof requires Node.js" >&2
  exit 5
}

GRADLE_ARGS=(
  "--no-daemon"
  "--max-workers=1"
  "-Dorg.gradle.jvmargs=-Xmx6g -XX:MaxMetaspaceSize=1g -Dfile.encoding=UTF-8"
  "-Pkotlin.daemon.jvmargs=-Xmx6g"
)

LOCALIZATION_LOG="$RESULT_DIR/localization-identity-audit.log"
JVM_LOG="$RESULT_DIR/jvmTest.log"
SUMMARY="$RESULT_DIR/support-cadence-proof.txt"

set +e
"$NODE_BIN" tools/localization-identity-audit.mjs >"$LOCALIZATION_LOG" 2>&1
LOCALIZATION_STATUS=$?
set -e
if [ "$LOCALIZATION_STATUS" -ne 0 ]; then
  printf 'LOCALIZATION_STATUS=%s\n' "$LOCALIZATION_STATUS" >"$SUMMARY"
  printf 'LOCALIZATION_LOG=%s\n' "$LOCALIZATION_LOG" >>"$SUMMARY"
  /bin/cat "$SUMMARY"
  printf '%s\n' '--- localization audit tail ---' >&2
  /usr/bin/tail -n 120 "$LOCALIZATION_LOG" >&2 || true
  exit "$LOCALIZATION_STATUS"
fi

set +e
./gradlew "${GRADLE_ARGS[@]}" jvmTest \
  --tests 'vexlife.web.VexLifeWebP1RuntimeArtifactsTest' \
  --tests 'vexlife.web.VexLifeWebP1Test' \
  --tests 'vexlife.workspace.VexLifeWorkspaceBlueprintTest' \
  --tests 'vexlife.text.VexLifeStringsTest' \
  --tests 'vexlife.safety.VexLifeCompanionSafetyFamilyTest' \
  --tests 'vexlife.site.VexLifeLegalTrustSiteTest' \
  --stacktrace >"$JVM_LOG" 2>&1
JVM_STATUS=$?
set -e

FINAL_HEAD="$(/usr/bin/git rev-parse HEAD)"
FINAL_TREE="$(/usr/bin/git rev-parse 'HEAD^{tree}')"
FINAL_STATUS="$(/usr/bin/git status --porcelain=v1 -uall)"

{
  printf 'VEXLIFE_PR742_SUPPORT_CADENCE_PROOF=%s\n' "$([ "$JVM_STATUS" -eq 0 ] && printf PASS || printf FAIL)"
  printf 'CANDIDATE_HEAD=%s\n' "$CANDIDATE_HEAD"
  printf 'CHECKOUT_HEAD=%s\n' "$CURRENT_HEAD"
  printf 'LOCALIZATION_STATUS=%s\n' "$LOCALIZATION_STATUS"
  printf 'JVM_STATUS=%s\n' "$JVM_STATUS"
  printf 'LOCALIZATION_LOG=%s\n' "$LOCALIZATION_LOG"
  printf 'JVM_LOG=%s\n' "$JVM_LOG"
  printf 'CHECKOUT_CLEAN=%s\n' "$([ -z "$FINAL_STATUS" ] && printf true || printf false)"
} >"$SUMMARY"

[ "$FINAL_HEAD" = "$CURRENT_HEAD" ] || { /bin/cat "$SUMMARY"; exit 20; }
[ "$FINAL_TREE" = "$CURRENT_TREE" ] || { /bin/cat "$SUMMARY"; exit 21; }
[ -z "$FINAL_STATUS" ] || { /bin/cat "$SUMMARY"; printf '%s\n' "$FINAL_STATUS" >&2; exit 22; }

/bin/cat "$SUMMARY"
if [ "$JVM_STATUS" -ne 0 ]; then
  printf '%s\n' '--- jvmTest tail ---' >&2
  /usr/bin/tail -n 160 "$JVM_LOG" >&2 || true
fi
exit "$JVM_STATUS"
