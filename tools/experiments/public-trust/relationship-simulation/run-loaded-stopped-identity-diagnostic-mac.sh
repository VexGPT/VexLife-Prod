#!/bin/bash
set -euo pipefail

# [VXG RealForever]
# A036 read-only identity witness for receiptless LoadedStopped VexLife launchd coordinate.
PRODUCT_HEAD="01707390df6d85d908fcd42e2b4833f8ac105cbe"
LABEL="com.vexlife.prod.service"
OUT_DIR="$HOME/Downloads"
RUN_ROOT="$(/usr/bin/mktemp -d "$OUT_DIR/.vexlife-pr742-loaded-stopped-a036.XXXXXX")"
cleanup(){ case "$RUN_ROOT" in "$OUT_DIR"/.vexlife-pr742-loaded-stopped-a036.*) /bin/rm -rf -- "$RUN_ROOT" ;; esac; }
trap cleanup EXIT HUP INT TERM

NODE=""
for C in /opt/homebrew/bin/node /usr/local/bin/node /usr/bin/node; do
  if [ -x "$C" ]; then NODE="$C"; break; fi
done
[ -n "$NODE" ] || { echo "A036: Node unavailable." >&2; exit 2; }
SHASUM="/usr/bin/shasum"
DITTO="/usr/bin/ditto"
LAUNCHCTL="/bin/launchctl"
CURL="/usr/bin/curl"
[ -x "$SHASUM" ] && [ -x "$DITTO" ] && [ -x "$LAUNCHCTL" ] && [ -x "$CURL" ] || { echo "A036: required macOS tool unavailable." >&2; exit 3; }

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
MACHINE_ROOT="$HOME/Library/Application Support/VexLife/ProductService"
MACHINE_RECEIPT="$MACHINE_ROOT/service-lifetime.json"
if [ -f "$MACHINE_RECEIPT" ] && [ ! -L "$MACHINE_RECEIPT" ]; then
  HOME_PATH="$(json_get "$MACHINE_RECEIPT" "homeBinding.homePath" 2>/dev/null || true)"
fi
if [ -z "$HOME_PATH" ] && [ -d "$HOME/.vexlife" ] && [ ! -L "$HOME/.vexlife" ]; then HOME_PATH="$HOME/.vexlife"; fi
case "$HOME_PATH" in /*) ;; *) echo "A036: existing Vex Home not discoverable." >&2; exit 4 ;; esac

E="$RUN_ROOT/evidence"
mkdir -p "$E"
UID_VALUE="$(/usr/bin/id -u)"
TARGET="gui/$UID_VALUE/$LABEL"

echo "[1/4] capture stable launchd coordinate"
set +e
"$LAUNCHCTL" print "$TARGET" > "$E/launchctl-print.txt" 2> "$E/launchctl-print.stderr.txt"
LAUNCH_STATUS=$?
set -e
printf "%s\n" "$LAUNCH_STATUS" > "$E/launchctl-print.status.txt"
[ "$LAUNCH_STATUS" -eq 0 ] || { echo "A036: launchd coordinate no longer present/readable."; }

echo "[2/4] capture receipt + plist coordinates without mutation"
LEGACY_RECEIPT="$HOME_PATH/runtime/product-service/service-lifetime.json"
HOME_PLIST="$HOME_PATH/runtime/product-service/launchd/$LABEL.plist"
for item in "$MACHINE_RECEIPT" "$LEGACY_RECEIPT" "$HOME_PLIST"; do
  name="$(printf "%s" "$item" | /usr/bin/shasum -a 256 | /usr/bin/awk '{print $1}')"
  {
    printf "path=%s\n" "$item"
    if [ -L "$item" ]; then
      printf "kind=symlink\n"
      /bin/ls -l "$item"
    elif [ -f "$item" ]; then
      printf "kind=file\n"
      printf "sha256=%s\n" "$("$SHASUM" -a 256 "$item" | /usr/bin/awk '{print $1}')"
      printf "bytes=%s\n" "$(/usr/bin/stat -f %z "$item")"
    elif [ -e "$item" ]; then
      printf "kind=other\n"
      /bin/ls -ld "$item"
    else
      printf "kind=absent\n"
    fi
  } > "$E/coordinate-$name.txt"
  if [ -f "$item" ] && [ ! -L "$item" ]; then
    case "$item" in
      *.json) /bin/cp "$item" "$E/$(/usr/bin/basename "$item").$name.json" ;;
      *.plist) /bin/cp "$item" "$E/$(/usr/bin/basename "$item").$name.plist" ;;
    esac
  fi
done

echo "[3/4] capture exact installed Product image + endpoint presence"
IMAGE="$HOME_PATH/runtime/product-service/images/$PRODUCT_HEAD"
MANIFEST="$IMAGE/service-image.json"
{
  printf "home=%s\n" "$HOME_PATH"
  printf "image=%s\n" "$IMAGE"
  if [ -f "$MANIFEST" ] && [ ! -L "$MANIFEST" ]; then
    printf "manifest=present\n"
    printf "manifestSourceSha=%s\n" "$(json_get "$MANIFEST" "sourceSha" 2>/dev/null || true)"
    printf "manifestSha256=%s\n" "$("$SHASUM" -a 256 "$MANIFEST" | /usr/bin/awk '{print $1}')"
  else
    printf "manifest=absent_or_nonregular\n"
  fi
} > "$E/installed-image.txt"
set +e
"$CURL" -fsS --max-time 2 "http://127.0.0.1:18210/api/v1/source-currentness" > "$E/source-currentness.json" 2> "$E/source-currentness.stderr.txt"
ENDPOINT_STATUS=$?
set -e
printf "%s\n" "$ENDPOINT_STATUS" > "$E/source-currentness.status.txt"

echo "[4/4] form summary + digest-bound return"
A036_LAUNCH_STATUS="$LAUNCH_STATUS" A036_ENDPOINT_STATUS="$ENDPOINT_STATUS" A036_HOME="$HOME_PATH" A036_TARGET="$TARGET" A036_E="$E" "$NODE" -e '
  const fs=require("node:fs");
  const path=require("node:path");
  const e=process.env.A036_E;
  const read=(name)=>{ try{return fs.readFileSync(path.join(e,name),"utf8")}catch{return null} };
  const launch=read("launchctl-print.txt")||"";
  const program=(launch.match(/^\s*program\s*=\s*(.+)$/m)||[])[1]||null;
  const argsBlock=(launch.match(/^\s*arguments\s*=\s*\{([\s\S]*?)^\s*\}/m)||[])[1]||"";
  const args=argsBlock ? argsBlock.split(/\r?\n/).map(x=>x.trim()).filter(Boolean).map(x=>x.replace(/^"|"$/g,"")) : [];
  const value={
    schemaVersion:"vexlife.public-trust.loaded-stopped-identity-diagnostic/v1",
    continuity:"[VXG RealForever]",
    productHead:"01707390df6d85d908fcd42e2b4833f8ac105cbe",
    homePath:process.env.A036_HOME,
    launchdTarget:process.env.A036_TARGET,
    launchctlPrintStatus:Number(process.env.A036_LAUNCH_STATUS),
    parsedProgram:program ? program.trim().replace(/^"|"$/g,"") : null,
    parsedArguments:args,
    endpointStatus:Number(process.env.A036_ENDPOINT_STATUS),
    effectsPerformed:false
  };
  fs.writeFileSync(path.join(e,"SUMMARY.json"),JSON.stringify(value,null,2)+"\n");
'
TMP="$OUT_DIR/.VEXLIFE-PR742-LOADED-STOPPED-A036.forming.zip"
rm -f "$TMP"
(
  cd "$E"
  "$DITTO" -c -k --sequesterRsrc . "$TMP"
)
SHA="$("$SHASUM" -a 256 "$TMP" | /usr/bin/awk '{print $1}')"
ZIP="$OUT_DIR/VEXLIFE-PR742-LOADED-STOPPED-A036--sha256-$SHA.zip"
[ ! -e "$ZIP" ] || { echo "A036: output already exists; refusing overwrite." >&2; exit 8; }
mv "$TMP" "$ZIP"
echo "A036_RETURN=$ZIP"
echo "A036_RETURN_SHA256=$SHA"
[ -x /usr/bin/open ] && /usr/bin/open -R "$ZIP" >/dev/null 2>&1 || true
