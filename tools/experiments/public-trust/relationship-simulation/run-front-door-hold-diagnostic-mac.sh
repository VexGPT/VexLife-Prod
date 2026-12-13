#!/bin/bash
set -euo pipefail

# [VXG RealForever]
# Read-only diagnosis for the A034 HOLD_UNKNOWN front-door state.
PRODUCT_HEAD="01707390df6d85d908fcd42e2b4833f8ac105cbe"
OUT_DIR="$HOME/Downloads"
RUN_ROOT="$(/usr/bin/mktemp -d "$OUT_DIR/.vexlife-pr742-front-door-a035.XXXXXX")"
cleanup(){ case "$RUN_ROOT" in "$OUT_DIR"/.vexlife-pr742-front-door-a035.*) /bin/rm -rf -- "$RUN_ROOT" ;; esac; }
trap cleanup EXIT HUP INT TERM

NODE=""
for C in /opt/homebrew/bin/node /usr/local/bin/node /usr/bin/node; do
  if [ -x "$C" ]; then NODE="$C"; break; fi
done
[ -n "$NODE" ] || { echo "A035: Node unavailable." >&2; exit 2; }
DITTO="/usr/bin/ditto"
SHASUM="/usr/bin/shasum"
[ -x "$DITTO" ] && [ -x "$SHASUM" ] || { echo "A035: required macOS tools unavailable." >&2; exit 3; }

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

HOME_PATH=""
MACHINE_RECEIPT="$HOME/Library/Application Support/VexLife/ProductService/service-lifetime.json"
if [ -f "$MACHINE_RECEIPT" ] && [ ! -L "$MACHINE_RECEIPT" ]; then
  HOME_PATH="$(json_get "$MACHINE_RECEIPT" "homeBinding.homePath" 2>/dev/null || true)"
fi
if [ -z "$HOME_PATH" ] && [ -d "$HOME/.vexlife" ] && [ ! -L "$HOME/.vexlife" ]; then
  HOME_PATH="$HOME/.vexlife"
fi
case "$HOME_PATH" in /*) ;; *) echo "A035: existing Vex Home not discoverable." >&2; exit 4 ;; esac

IMAGE="$HOME_PATH/runtime/product-service/images/$PRODUCT_HEAD"
SETUP="$IMAGE/bin/vexlife-prod-setup"
MANIFEST="$IMAGE/service-image.json"
[ -x "$SETUP" ] || { echo "A035: exact installed setup binary is absent: $SETUP" >&2; exit 5; }
[ -f "$MANIFEST" ] && [ ! -L "$MANIFEST" ] || { echo "A035: exact installed image manifest is absent." >&2; exit 6; }
[ "$(json_get "$MANIFEST" "sourceSha" 2>/dev/null || true)" = "$PRODUCT_HEAD" ] || { echo "A035: installed image source mismatch." >&2; exit 7; }

INSPECT="$RUN_ROOT/inspect-front-door.json"
"$SETUP" --inspect-front-door --home "$HOME_PATH" --expected-source-sha "$PRODUCT_HEAD" > "$INSPECT"

STATE="$(json_get "$INSPECT" "semanticStateRef" 2>/dev/null || true)"
DETAIL="$(json_get "$INSPECT" "serviceDetail" 2>/dev/null || true)"
SERVICE_SHA="$(json_get "$INSPECT" "currentServiceSourceSha" 2>/dev/null || true)"
SERVICE_PID="$(json_get "$INSPECT" "currentServicePid" 2>/dev/null || true)"
CONTROL="$(json_get "$INSPECT" "displayState.primaryControlRef" 2>/dev/null || true)"
HOME_DISPOSITION="$(json_get "$INSPECT" "currentState.homeDisposition" 2>/dev/null || true)"
RUNTIME_STATE="$(json_get "$INSPECT" "currentState.runtimeState" 2>/dev/null || true)"
RUNTIME_CURRENTNESS="$(json_get "$INSPECT" "currentState.runtimeCurrentness" 2>/dev/null || true)"

[ -n "$STATE" ] || STATE="UNKNOWN"
[ -n "$DETAIL" ] || DETAIL="NONE"
[ -n "$SERVICE_SHA" ] || SERVICE_SHA="NONE"
[ -n "$SERVICE_PID" ] || SERVICE_PID="NONE"
[ -n "$CONTROL" ] || CONTROL="NONE"
[ -n "$HOME_DISPOSITION" ] || HOME_DISPOSITION="UNKNOWN"
[ -n "$RUNTIME_STATE" ] || RUNTIME_STATE="UNKNOWN"
[ -n "$RUNTIME_CURRENTNESS" ] || RUNTIME_CURRENTNESS="UNKNOWN"

printf 'A035_STATE=%s\n' "$STATE"
printf 'A035_CONTROL=%s\n' "$CONTROL"
printf 'A035_SERVICE_DETAIL=%s\n' "$DETAIL"
printf 'A035_CURRENT_SERVICE_SOURCE=%s\n' "$SERVICE_SHA"
printf 'A035_CURRENT_SERVICE_PID=%s\n' "$SERVICE_PID"
printf 'A035_HOME_DISPOSITION=%s\n' "$HOME_DISPOSITION"
printf 'A035_RUNTIME_STATE=%s\n' "$RUNTIME_STATE"
printf 'A035_RUNTIME_CURRENTNESS=%s\n' "$RUNTIME_CURRENTNESS"

E="$RUN_ROOT/evidence"
mkdir -p "$E"
cp "$INSPECT" "$E/inspect-front-door.json"
cat > "$E/SUMMARY.txt" <<EOF
[VXG RealForever]
A035 read-only front-door HOLD diagnostic
productHead=$PRODUCT_HEAD
home=$HOME_PATH
state=$STATE
control=$CONTROL
serviceDetail=$DETAIL
currentServiceSource=$SERVICE_SHA
currentServicePid=$SERVICE_PID
homeDisposition=$HOME_DISPOSITION
runtimeState=$RUNTIME_STATE
runtimeCurrentness=$RUNTIME_CURRENTNESS
effectsPerformed=false
EOF

TMP="$OUT_DIR/.VEXLIFE-PR742-FRONT-DOOR-HOLD-A035.forming.zip"
rm -f "$TMP"
(
  cd "$E"
  "$DITTO" -c -k --sequesterRsrc . "$TMP"
)
SHA="$("$SHASUM" -a 256 "$TMP" | /usr/bin/awk '{print $1}')"
ZIP="$OUT_DIR/VEXLIFE-PR742-FRONT-DOOR-HOLD-A035--sha256-$SHA.zip"
[ ! -e "$ZIP" ] || { echo "A035: output already exists; refusing overwrite." >&2; exit 8; }
mv "$TMP" "$ZIP"
echo "A035_RETURN=$ZIP"
echo "A035_RETURN_SHA256=$SHA"
[ -x /usr/bin/open ] && /usr/bin/open -R "$ZIP" >/dev/null 2>&1 || true
