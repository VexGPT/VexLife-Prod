#!/bin/bash
set -euo pipefail

# [VXG RealForever]
# Final lived browser/natural-voice witness for PR742. Lived evidence only; not SourceOwner proof.

PRODUCT_REPO="VexGPT/VexLife-Prod"
PRODUCT_PR="742"
PRODUCT_HEAD="01707390df6d85d908fcd42e2b4833f8ac105cbe"
PRODUCT_TREE="bfea18d7890a51b7af938b951a9c52886291e7df"
PRODUCT_BRANCH="VXG-120226-public-trust-minimum-surfaces-a001"
ORIGIN="http://127.0.0.1:18210"
OUT_DIR="$HOME/Downloads"
RUN_ROOT="$(/usr/bin/mktemp -d "$OUT_DIR/.vexlife-pr742-natural-voice-a034.XXXXXX")"

cleanup() {
  case "$RUN_ROOT" in
    "$OUT_DIR"/.vexlife-pr742-natural-voice-a034.*) /bin/rm -rf -- "$RUN_ROOT" ;;
  esac
}
trap cleanup EXIT HUP INT TERM

pick() {
  for x in "$@"; do
    [ -x "$x" ] && [ -f "$x" ] && { printf '%s' "$x"; return 0; }
  done
  return 1
}

GH="$(pick /opt/homebrew/bin/gh /usr/local/bin/gh)" || { echo "A034: GitHub CLI unavailable." >&2; exit 2; }
NODE="$(pick /opt/homebrew/bin/node /usr/local/bin/node /usr/bin/node)" || NODE="$(type -P node || true)"
[ -n "$NODE" ] && [ -x "$NODE" ] || { echo "A034: Node unavailable." >&2; exit 3; }
GIT="/usr/bin/git"
CURL="/usr/bin/curl"
SHASUM="/usr/bin/shasum"
DITTO="/usr/bin/ditto"
OPEN="/usr/bin/open"
[ -x "$GIT" ] && [ -x "$CURL" ] && [ -x "$SHASUM" ] && [ -x "$DITTO" ] && [ -x "$OPEN" ] || {
  echo "A034: required macOS executable unavailable." >&2
  exit 4
}
[ "$(uname -s)" = "Darwin" ] || { echo "A034: macOS required." >&2; exit 5; }
case "$(uname -m)" in arm64|aarch64) ;; *) echo "A034: Apple silicon required." >&2; exit 6 ;; esac
"$GH" auth status --hostname github.com >/dev/null 2>&1 || { echo "A034: GitHub authentication unavailable." >&2; exit 7; }

json_get() {
  "$NODE" -e '
    const fs=require("node:fs");
    const file=process.argv[1], path=process.argv[2];
    let value=JSON.parse(fs.readFileSync(file,"utf8"));
    for (const key of path.split(".")) {
      if (value === null || value === undefined || !(key in Object(value))) process.exit(3);
      value=value[key];
    }
    if (value === null || value === undefined) process.exit(3);
    process.stdout.write(typeof value === "string" ? value : JSON.stringify(value));
  ' "$1" "$2"
}

echo "[1/6] exact hosted Product binding"
[ "$("$GH" api "repos/$PRODUCT_REPO/pulls/$PRODUCT_PR" --jq .head.sha)" = "$PRODUCT_HEAD" ] || {
  echo "A034: PR742 head moved; stop and rebind." >&2; exit 10;
}
[ "$("$GH" api "repos/$PRODUCT_REPO/pulls/$PRODUCT_PR" --jq .head.ref)" = "$PRODUCT_BRANCH" ] || {
  echo "A034: PR742 branch moved." >&2; exit 11;
}
[ "$("$GH" api "repos/$PRODUCT_REPO/git/commits/$PRODUCT_HEAD" --jq .tree.sha)" = "$PRODUCT_TREE" ] || {
  echo "A034: PR742 tree moved." >&2; exit 12;
}

SRC="$RUN_ROOT/source"
BUILD_LOG="$RUN_ROOT/build.log"
"$GH" repo clone "$PRODUCT_REPO" "$SRC" -- --no-checkout >/dev/null
"$GIT" -C "$SRC" checkout --detach "$PRODUCT_HEAD" >/dev/null
[ "$("$GIT" -C "$SRC" rev-parse HEAD)" = "$PRODUCT_HEAD" ] || exit 13
[ "$("$GIT" -C "$SRC" rev-parse 'HEAD^{tree}')" = "$PRODUCT_TREE" ] || exit 14
[ -z "$("$GIT" -C "$SRC" status --porcelain=v1 -uall)" ] || exit 15

echo "[2/6] form exact source-bound VexLife.app"
(
  cd "$SRC"
  ./gradlew --no-daemon \
    "-Dorg.gradle.jvmargs=-Xmx4g" \
    "-Dkotlin.daemon.jvm.options=-Xmx4g" \
    -PvexlifeAppVersion=0.0.0 \
    -PvexlifeDistributionChannel=candidate \
    archiveVexLifeProdMacApplication
) >"$BUILD_LOG" 2>&1 || {
  echo "A034: candidate app formation failed." >&2
  /usr/bin/tail -n 80 "$BUILD_LOG" >&2
  exit 20
}

APP="$SRC/build/vexlife-prod-mac-application/$PRODUCT_HEAD/VexLife.app"
INFO="$APP/Contents/Info.plist"
SETUP="$APP/Contents/Resources/private-service-image/bin/vexlife-prod-setup"
[ -f "$INFO" ] && [ -x "$SETUP" ] || { echo "A034: exact app/setup launcher missing." >&2; exit 21; }
[ "$(/usr/bin/plutil -extract VexLifeProdExpectedSourceSha raw -o - "$INFO")" = "$PRODUCT_HEAD" ] || {
  echo "A034: app source binding mismatch." >&2; exit 22;
}

echo "[3/6] discover existing Vex Home without forming a new one"
HOME_PATH=""
SERVICE_RECEIPT="$HOME/Library/Application Support/VexLife/ProductService/service-lifetime.json"
if [ -f "$SERVICE_RECEIPT" ] && [ ! -L "$SERVICE_RECEIPT" ]; then
  HOME_PATH="$(json_get "$SERVICE_RECEIPT" "homeBinding.homePath" 2>/dev/null || true)"
fi
if [ -z "$HOME_PATH" ] && [ -d "$HOME/.vexlife" ] && [ ! -L "$HOME/.vexlife" ]; then
  HOME_PATH="$HOME/.vexlife"
fi
case "$HOME_PATH" in
  /*) ;;
  *) echo "A034: existing Vex Home could not be discovered. This witness will not create one." >&2; exit 30 ;;
esac
printf 'A034_HOME=%s\n' "$HOME_PATH"

TRACE="$RUN_ROOT/front-door-trace.tsv"
: > "$TRACE"
PRODUCT_ORIGIN=""
LAST_STATE=""
LAST_CONTROL=""

inspect_front_door() {
  local ordinal="$1"
  local inspect_file="$RUN_ROOT/inspect-$ordinal.json"
  "$SETUP" --inspect-front-door --home "$HOME_PATH" --expected-source-sha "$PRODUCT_HEAD" > "$inspect_file"
  LAST_STATE="$(json_get "$inspect_file" "semanticStateRef")"
  LAST_CONTROL="$(json_get "$inspect_file" "displayState.primaryControlRef" 2>/dev/null || true)"
  local shown_control="$LAST_CONTROL"
  [ -n "$shown_control" ] || shown_control="NONE"
  printf '%s\tINSPECT\t%s\t%s\n' "$ordinal" "$LAST_STATE" "$shown_control" >> "$TRACE"
  printf 'A034_ENTRY_STATE=%s control=%s\n' "$LAST_STATE" "$shown_control"
}

echo "[4/6] perform at most one lawful Product entry effect, then observe"
inspect_front_door "initial"

case "$LAST_CONTROL" in
  OPEN_CURRENT)
    PRODUCT_ORIGIN="$ORIGIN"
    ;;
  CONVERGE_DESIRED|RECOVER_STALE_SERVICE|START)
    EFFECT_CONTROL="$LAST_CONTROL"
    ACT="$RUN_ROOT/activate-once.json"
    "$SETUP" --activate-front-door-control "$EFFECT_CONTROL" --home "$HOME_PATH" --expected-source-sha "$PRODUCT_HEAD" > "$ACT"
    MANIFESTATION="$(json_get "$ACT" "manifestationRef" 2>/dev/null || true)"
    NEXT_STATE="$(json_get "$ACT" "semanticStateRef" 2>/dev/null || true)"
    [ -n "$NEXT_STATE" ] || NEXT_STATE="UNKNOWN"
    [ -n "$MANIFESTATION" ] || MANIFESTATION="UNKNOWN"
    printf 'effect\tACTIVATE:%s\t%s\t%s\n' "$EFFECT_CONTROL" "$NEXT_STATE" "$MANIFESTATION" >> "$TRACE"
    printf 'A034_ENTRY_EFFECT=%s resultState=%s manifestation=%s\n' "$EFFECT_CONTROL" "$NEXT_STATE" "$MANIFESTATION"

    if [ "$MANIFESTATION" = "OPEN_PRODUCT" ]; then
      PRODUCT_ORIGIN="$(json_get "$ACT" "productOrigin" 2>/dev/null || true)"
      [ -n "$PRODUCT_ORIGIN" ] || PRODUCT_ORIGIN="$ORIGIN"
    elif [ "$MANIFESTATION" = "REFRESH_ENTRY" ]; then
      # The Product service-lifetime owner already performs its own bounded source/PID readiness wait.
      # REFRESH_ENTRY therefore earns only read-only re-observation here. Never replay the effect.
      for poll in $(/usr/bin/seq 1 30); do
        /bin/sleep 1
        inspect_front_door "poll-$poll"
        if [ "$LAST_STATE" = "CURRENT" ] && [ "$LAST_CONTROL" = "OPEN_CURRENT" ]; then
          PRODUCT_ORIGIN="$ORIGIN"
          break
        fi
        case "$LAST_CONTROL" in
          SET_UP|FORM_HOME)
            echo "A034: post-effect state now requires broader acquisition/formation ($LAST_CONTROL); refusing." >&2
            cat "$TRACE" >&2
            exit 32
            ;;
        esac
      done
      [ -n "$PRODUCT_ORIGIN" ] || {
        echo "A034: one Product entry effect completed but the front door did not settle to CURRENT." >&2
        echo "A034_LAST_STATE=$LAST_STATE control=$LAST_CONTROL" >&2
        echo "A034 intentionally will not replay $EFFECT_CONTROL." >&2
        cat "$TRACE" >&2
        exit 35
      }
    else
      echo "A034: Product entry returned unexpected manifestation $MANIFESTATION." >&2
      cat "$ACT" >&2
      exit 31
    fi
    ;;
  SET_UP|FORM_HOME)
    echo "A034: existing Home requires acquisition/formation ($LAST_CONTROL). This voice witness refuses that broader effect." >&2
    exit 32
    ;;
  "")
    echo "A034: Product front door is held in state $LAST_STATE with no lawful primary effect." >&2
    exit 33
    ;;
  *)
    echo "A034: unexpected Product control $LAST_CONTROL in state $LAST_STATE." >&2
    exit 34
    ;;
esac

SOURCE_JSON="$RUN_ROOT/source-currentness.json"
CURRENT_OK=0
for n in $(/usr/bin/seq 1 30); do
  if "$CURL" -fsS "$PRODUCT_ORIGIN/api/v1/source-currentness" > "$SOURCE_JSON" 2>/dev/null; then
    OBSERVED_SOURCE="$(json_get "$SOURCE_JSON" "sourceSha" 2>/dev/null || true)"
    if [ "$OBSERVED_SOURCE" = "$PRODUCT_HEAD" ]; then CURRENT_OK=1; break; fi
  fi
  /bin/sleep 1
done
[ "$CURRENT_OK" -eq 1 ] || {
  echo "A034: Product service did not converge to exact source $PRODUCT_HEAD." >&2
  [ -f "$SOURCE_JSON" ] && cat "$SOURCE_JSON" >&2 || true
  exit 36
}

echo "[5/6] verify served natural-voice runtime identity and open real Product"
SERVED_JS="$RUN_ROOT/vexweb.js"
"$CURL" -fsS "$PRODUCT_ORIGIN/vexweb.js" > "$SERVED_JS"
for expected in \
  "@huggingface/transformers@3.5.1" \
  "phonemize@2.0.1" \
  "onnx-community/Kokoro-82M-v1.0-ONNX" \
  "1939ad2a8e416c0acfeecc08a694d14ef25f2231" \
  "voice: 'kokoro:af_heart'" \
  "readThoughts: false" \
  "rate: 1"; do
  /usr/bin/grep -F -- "$expected" "$SERVED_JS" >/dev/null || {
    echo "A034: served speech runtime identity missing: $expected" >&2
    exit 40
  }
done
SERVED_JS_SHA="$("$SHASUM" -a 256 "$SERVED_JS" | /usr/bin/awk '{print $1}')"
"$OPEN" "$PRODUCT_ORIGIN"

cat <<'INSTRUCTIONS'

A034 HUMAN LISTEN
-----------------
The exact proved Product is open in your browser.

1. Click the Swirl in the top bar, then the speaker / Read Aloud action.
2. Turn Speech ON.
3. Use Voice: Heart, Speed: 1.0x, Read thoughts: OFF.
4. If the natural voice is loading, let the first local model load finish.
5. Press Play to hear the most recent Vex response.
   If there is no Vex response to read, send one ordinary short prompt and listen.
6. Judge the actual lived audio: intelligible, no clipping/warbling, natural-enough pacing,
   and the controls actually start/stop/read Vex.

Return to this Terminal after listening.
INSTRUCTIONS

VERDICT=""
while true; do
  printf 'Type PASS, FAIL, or HELD: '
  IFS= read -r VERDICT
  VERDICT="$(printf '%s' "$VERDICT" | /usr/bin/tr '[:lower:]' '[:upper:]')"
  case "$VERDICT" in PASS|FAIL|HELD) break ;; *) echo "Please type PASS, FAIL, or HELD." ;; esac
done
printf 'Optional short note (press Enter for none): '
IFS= read -r NOTE

echo "[6/6] seal lived witness"
EVIDENCE_DIR="$RUN_ROOT/evidence"
mkdir -p "$EVIDENCE_DIR"
cp "$SOURCE_JSON" "$EVIDENCE_DIR/source-currentness.json"
cp "$TRACE" "$EVIDENCE_DIR/front-door-trace.tsv"
BUILD_SHA="$("$SHASUM" -a 256 "$BUILD_LOG" | /usr/bin/awk '{print $1}')"
A034_HEAD="$PRODUCT_HEAD" A034_TREE="$PRODUCT_TREE" A034_ORIGIN="$PRODUCT_ORIGIN" \
A034_HOME="$HOME_PATH" A034_JS_SHA="$SERVED_JS_SHA" A034_BUILD_SHA="$BUILD_SHA" \
A034_VERDICT="$VERDICT" A034_NOTE="$NOTE" A034_EVIDENCE="$EVIDENCE_DIR/evidence.json" \
"$NODE" -e '
  const fs=require("node:fs");
  const evidence={
    schemaVersion:"vexlife.public-trust.natural-voice-lived-witness/v1",
    continuity:"[VXG RealForever]",
    product:{repository:"VexGPT/VexLife-Prod",pr:742,head:process.env.A034_HEAD,tree:process.env.A034_TREE},
    homePath:process.env.A034_HOME,
    productOrigin:process.env.A034_ORIGIN,
    sourceCurrentnessVerified:true,
    servedVexwebSha256:process.env.A034_JS_SHA,
    candidateBuildLogSha256:process.env.A034_BUILD_SHA,
    speechWitness:{
      requestedVoice:"kokoro:af_heart",
      requestedRate:1.0,
      requestedReadThoughts:false,
      runtimeIdentityChecked:{
        transformers:"3.5.1",
        phonemize:"2.0.1",
        model:"onnx-community/Kokoro-82M-v1.0-ONNX",
        revision:"1939ad2a8e416c0acfeecc08a694d14ef25f2231"
      },
      humanVerdict:process.env.A034_VERDICT,
      humanNote:process.env.A034_NOTE
    },
    repositoryMutationPerformed:false,
    freshHomeFormationPerformed:false,
    modelAcquisitionAuthorized:false
  };
  fs.writeFileSync(process.env.A034_EVIDENCE,JSON.stringify(evidence,null,2)+"\n");
'
cat > "$EVIDENCE_DIR/README.txt" <<EOF
A034 natural-voice lived witness
Product head: $PRODUCT_HEAD
Product tree: $PRODUCT_TREE
Human verdict: $VERDICT
This is lived browser/audio quality evidence, not repository SourceOwner proof.
EOF

TMP_ZIP="$OUT_DIR/.VEXLIFE-PR742-NATURAL-VOICE-LIVED-A034.forming.zip"
rm -f "$TMP_ZIP"
(
  cd "$EVIDENCE_DIR"
  "$DITTO" -c -k --sequesterRsrc . "$TMP_ZIP"
)
ZIP_SHA="$("$SHASUM" -a 256 "$TMP_ZIP" | /usr/bin/awk '{print $1}')"
ZIP="$OUT_DIR/VEXLIFE-PR742-NATURAL-VOICE-LIVED-A034--sha256-$ZIP_SHA.zip"
[ ! -e "$ZIP" ] || { echo "A034: output already exists; refusing overwrite." >&2; exit 41; }
mv "$TMP_ZIP" "$ZIP"

echo "A034_VERDICT=$VERDICT"
echo "A034_RETURN=$ZIP"
echo "A034_RETURN_SHA256=$ZIP_SHA"
"$OPEN" -R "$ZIP" >/dev/null 2>&1 || true
echo "Upload the A034 ZIP so the lived result can be consumed."
