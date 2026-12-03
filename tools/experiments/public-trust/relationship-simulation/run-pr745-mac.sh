#!/bin/bash
set -euo pipefail

REPOSITORY="VexGPT/VexLife-Prod"
PR_NUMBER="745"
MODE="${2:-relationship}"
case "$MODE" in
  relationship)
    RUNNER_PATH="tools/experiments/public-trust/relationship-simulation/run-mac.sh"
    RESULT_STEM="VEXLIFE-PR745-RELATIONSHIP-RESULT"
    ;;
  cadence-proof)
    RUNNER_PATH="tools/experiments/public-trust/relationship-simulation/run-support-cadence-proof-mac.sh"
    RESULT_STEM="VEXLIFE-PR745-CADENCE-PROOF"
    ;;
  *)
    printf 'PR #745: unknown mode: %s\n' "$MODE" >&2
    exit 9
    ;;
esac

resolve_exec() {
  local candidate
  for candidate in "$@"; do
    if [ -x "$candidate" ] && [ -f "$candidate" ]; then
      printf '%s' "$candidate"
      return 0
    fi
  done
  return 1
}

GH_BIN="$(resolve_exec /opt/homebrew/bin/gh /usr/local/bin/gh)" || {
  printf '%s\n' "PR #745 relationship simulation requires GitHub CLI." >&2
  exit 10
}
GIT_BIN="$(resolve_exec /usr/bin/git)" || {
  printf '%s\n' "PR #745 relationship simulation requires Git." >&2
  exit 11
}
BASH_BIN="$(resolve_exec /bin/bash)" || {
  printf '%s\n' "PR #745 relationship simulation requires Bash." >&2
  exit 12
}

EXPECTED_HEAD="${1:-}"
if [ -z "$EXPECTED_HEAD" ]; then
  EXPECTED_HEAD="$("$GH_BIN" api "repos/$REPOSITORY/pulls/$PR_NUMBER" --jq '.head.sha')"
fi
[[ "$EXPECTED_HEAD" =~ ^[0-9a-f]{40}$ ]] || {
  printf '%s\n' "PR #745 current head is invalid." >&2
  exit 13
}

OBSERVED_HEAD="$("$GH_BIN" api "repos/$REPOSITORY/pulls/$PR_NUMBER" --jq '.head.sha')"
[ "$OBSERVED_HEAD" = "$EXPECTED_HEAD" ] || {
  printf 'PR #745 moved before execution. expected=%s observed=%s\n' "$EXPECTED_HEAD" "$OBSERVED_HEAD" >&2
  exit 14
}
OBSERVED_BASE="$("$GH_BIN" api "repos/$REPOSITORY/pulls/$PR_NUMBER" --jq '.base.sha')"
PRODUCT_HEAD="$("$GH_BIN" api "repos/$REPOSITORY/pulls/742" --jq '.head.sha')"
[ "$OBSERVED_BASE" = "$PRODUCT_HEAD" ] || {
  printf 'PR #745 is not based on the current PR #742 candidate. pr745.base=%s pr742.head=%s\n' "$OBSERVED_BASE" "$PRODUCT_HEAD" >&2
  exit 18
}

ROOT="$(/usr/bin/mktemp -d "$HOME/.vexlife-pr745-host.XXXXXX")"
cleanup() {
  case "$ROOT" in
    "$HOME"/.vexlife-pr745-host.*) /bin/rm -rf -- "$ROOT" ;;
  esac
}
trap cleanup EXIT HUP INT TERM

REPO="$ROOT/VexLife-Prod"
"$GIT_BIN" init -q "$REPO"
"$GIT_BIN" -C "$REPO" remote add origin "https://github.com/$REPOSITORY.git"
"$GIT_BIN" -C "$REPO" fetch -q --depth 1 origin "$EXPECTED_HEAD"
"$GIT_BIN" -C "$REPO" checkout -q --detach "$EXPECTED_HEAD"
[ "$("$GIT_BIN" -C "$REPO" rev-parse HEAD)" = "$EXPECTED_HEAD" ] || {
  printf '%s\n' "PR #745 exact checkout failed." >&2
  exit 15
}
[ -f "$REPO/$RUNNER_PATH" ] || {
  printf '%s\n' "PR #745 source-owned runner is missing." >&2
  exit 16
}

RESULT_DIR="$(/usr/bin/mktemp -d "$HOME/Downloads/$RESULT_STEM.XXXXXX")"
VEXLIFE_PR745_BASE_SHA="$OBSERVED_BASE" \
VEXLIFE_PR742_HEAD_SHA="$PRODUCT_HEAD" \
"$BASH_BIN" "$REPO/$RUNNER_PATH" "$RESULT_DIR"

printf 'VEXLIFE_PR745_HEAD=%s\n' "$EXPECTED_HEAD"
printf 'VEXLIFE_PR745_BASE=%s\n' "$OBSERVED_BASE"
printf 'VEXLIFE_PR742_HEAD=%s\n' "$PRODUCT_HEAD"
printf 'VEXLIFE_PR745_MODE=%s\n' "$MODE"
printf 'VEXLIFE_PR745_RESULT_DIR=%s\n' "$RESULT_DIR"

if [ "$MODE" = "relationship" ]; then
  EVIDENCE="$RESULT_DIR/vexlife-public-trust-relationship-simulation-evidence.json"
  [ -f "$EVIDENCE" ] || {
    printf '%s\n' "PR #745 relationship run completed without the expected evidence document." >&2
    exit 17
  }
  printf 'VEXLIFE_PR745_EVIDENCE=%s\n' "$EVIDENCE"
  printf '%s\n' '--- VEXLIFE PR745 EVIDENCE BEGIN ---'
  /bin/cat "$EVIDENCE"
  printf '%s\n' '--- VEXLIFE PR745 EVIDENCE END ---'
fi
