#!/bin/bash
set -euo pipefail

IMAGE_ROOT="${1:-}"
SOURCE_SHA="${2:-}"
OUTPUT="${3:-}"

fail() {
  printf 'VEXLIFE_THIRD_PARTY_NOTICES_FAILED\t%s\n' "$1" >&2
  exit 1
}

[ -d "$IMAGE_ROOT" ] || fail "PRIVATE_SERVICE_IMAGE_MISSING"
[[ "$SOURCE_SHA" =~ ^[0-9a-f]{40}$ ]] || fail "SOURCE_SHA_INVALID"
[ -n "$OUTPUT" ] || fail "OUTPUT_MISSING"

ROOT="$(cd "$(dirname "$0")/../.." && pwd -P)"
[ -s "$ROOT/LICENSE" ] || fail "VEXLIFE_LICENSE_MISSING"
command -v /usr/bin/unzip >/dev/null 2>&1 || fail "UNZIP_MISSING"

TMP="$(/usr/bin/mktemp "${TMPDIR:-/tmp}/vexlife-third-party-notices.XXXXXX")"
cleanup() { /bin/rm -f -- "$TMP"; }
trap cleanup EXIT HUP INT TERM

emit_path() {
  local path="$1"
  local label="$2"
  [ -f "$path" ] && [ ! -L "$path" ] || return 0
  {
    printf '\n===============================================================================\n'
    printf '%s\n' "$label"
    printf 'sha256: '
    /usr/bin/shasum -a 256 "$path" | /usr/bin/awk '{print $1}'
    printf '%s\n' '-------------------------------------------------------------------------------'
    /bin/cat "$path"
    printf '\n'
  } >> "$TMP"
}

{
  printf 'VexLife Third-Party Notices\n'
  printf 'Generated from the exact official-candidate payload.\n'
  printf 'product-source-sha: %s\n' "$SOURCE_SHA"
  printf '\nThis file is derived from license/notice material carried by the candidate.\n'
  printf 'It is not a hand-maintained dependency inventory or a legal certification.\n'
} > "$TMP"

emit_path "$ROOT/LICENSE" "VexLife-Prod source license (MIT)"

if [ -f "$IMAGE_ROOT/runtime/release" ] && [ ! -L "$IMAGE_ROOT/runtime/release" ]; then
  emit_path "$IMAGE_ROOT/runtime/release" "Packaged Java runtime identity"
fi

# jlink carries the JDK distribution's per-module legal material here. Keep every regular file,
# including ASSEMBLY_EXCEPTION and ADDITIONAL_LICENSE_INFO, not only names beginning with LICENSE.
if [ -d "$IMAGE_ROOT/runtime/legal" ]; then
  while IFS= read -r path; do
    relative="${path#"$IMAGE_ROOT"/}"
    emit_path "$path" "Packaged Java legal material: $relative"
  done < <(
    /usr/bin/find "$IMAGE_ROOT/runtime/legal" -type f -print |
      LC_ALL=C /usr/bin/sort
  )
fi

# Other packaged providers/components may carry conventional legal files outside the Java runtime.
while IFS= read -r path; do
  relative="${path#"$IMAGE_ROOT"/}"
  emit_path "$path" "Packaged notice: $relative"
done < <(
  /usr/bin/find "$IMAGE_ROOT" -type f \
    ! -path "$IMAGE_ROOT/runtime/legal/*" \
    \( -iname 'LICENSE*' -o -iname 'NOTICE*' -o -iname 'COPYING*' -o -iname 'COPYRIGHT*' \) \
    -print |
    LC_ALL=C /usr/bin/sort
)

# Runtime dependency JARs may carry their own notice/license material under META-INF.
if [ -d "$IMAGE_ROOT/lib" ]; then
  while IFS= read -r jar; do
    [ -f "$jar" ] && [ ! -L "$jar" ] || continue
    while IFS= read -r entry; do
      [ -n "$entry" ] || continue
      {
        printf '\n===============================================================================\n'
        printf 'Packaged JAR notice: %s!/%s\n' "$(basename "$jar")" "$entry"
        printf 'jar-sha256: '
        /usr/bin/shasum -a 256 "$jar" | /usr/bin/awk '{print $1}'
        printf '%s\n' '-------------------------------------------------------------------------------'
        /usr/bin/unzip -p "$jar" "$entry" ||
          fail "JAR_NOTICE_READ_FAILED:$(basename "$jar"):$entry"
        printf '\n'
      } >> "$TMP"
    done < <(
      /usr/bin/unzip -Z1 "$jar" |
        /usr/bin/grep -E '^META-INF/(.*/)?(LICENSE|NOTICE|COPYING|COPYRIGHT)([-_.].*)?$' |
        LC_ALL=C /usr/bin/sort -u || true
    )
  done < <(
    /usr/bin/find "$IMAGE_ROOT/lib" -maxdepth 1 -type f -name '*.jar' -print |
      LC_ALL=C /usr/bin/sort
  )
fi

[ -s "$TMP" ] || fail "NOTICES_EMPTY"
/bin/mkdir -p "$(dirname "$OUTPUT")"
/bin/mv "$TMP" "$OUTPUT"
trap - EXIT HUP INT TERM

printf 'VEXLIFE_THIRD_PARTY_NOTICES_FORMED\t%s\t%s\n' "$SOURCE_SHA" "$OUTPUT"
