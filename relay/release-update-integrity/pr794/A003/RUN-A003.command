#!/bin/bash
# Transport-only. Reconstruct the already-formed exact package, then delegate to the
# source-managed VexLocalBridge checkout-free Mac bootstrap. DO NOT MERGE.
set -euo pipefail
umask 077
# Before package materialization/admission: qualify the existing Mac build environment.
# Nothing is installed, no shell settings are persisted, no attempt is consumed on failure.
preflight_fail() {
  printf 'VexRelay preflight: %s\nNo task executed; correct the prerequisite and rerun this same command.\n' "$1" >&2
  exit 78
}
qualify_jdk21() {
  local candidate="${1:-}" properties
  [ -n "$candidate" ] && [ -d "$candidate" ] || return 1
  for tool in java javac jdeps jlink; do
    [ -x "$candidate/bin/$tool" ] || return 1
  done
  properties="$("$candidate/bin/java" -XshowSettings:properties -version 2>&1)" || return 1
  printf '%s\n' "$properties" | /usr/bin/awk -F ' = ' '
    /^[[:space:]]*java.specification.version = / { version=$2 }
    /^[[:space:]]*os.arch = / { arch=$2 }
    END { exit ! (version == "21" && (arch == "aarch64" || arch == "arm64")) }
  '
}
select_jdk21() {
  local registered="" candidate
  if qualify_jdk21 "${JAVA_HOME:-}"; then
    printf '%s\n' "$JAVA_HOME"; return 0
  fi
  if [ -x /usr/libexec/java_home ]; then
    registered="$(/usr/libexec/java_home -v 21 2>/dev/null || true)"
  fi
  for candidate in "$registered" \
    /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
    /opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home \
    "$HOME"/.sdkman/candidates/java/* \
    "$HOME"/.gradle/jdks/*/Contents/Home \
    "$HOME"/.gradle/jdks/* \
    "$HOME"/Library/Java/JavaVirtualMachines/*/Contents/Home \
    /Library/Java/JavaVirtualMachines/*/Contents/Home; do
    if qualify_jdk21 "$candidate"; then
      printf '%s\n' "$candidate"; return 0
    fi
  done
  return 1
}
[ "$(/usr/bin/uname -s)" = Darwin ] && [ "$(/usr/bin/uname -m)" = arm64 ] ||
  preflight_fail 'The Product candidate requires Apple silicon macOS in a native arm64 terminal.'
JAVA_HOME="$(select_jdk21)" ||
  preflight_fail 'No existing Apple silicon JDK 21 with java, javac, jdeps and jlink was found. Supply JAVA_HOME pointing to an installed JDK 21.'
export JAVA_HOME
NODE_DIR=""
for candidate in /opt/homebrew/bin/node /usr/local/bin/node /usr/bin/node; do
  if [ -x "$candidate" ] && "$candidate" --version >/dev/null 2>&1; then
    NODE_DIR="${candidate%/*}"
    break
  fi
done
[ -n "$NODE_DIR" ] || preflight_fail 'The SDK-supported Node executable is unavailable.'
export PATH="$JAVA_HOME/bin:$NODE_DIR:$PATH"
for tool in /usr/bin/git /usr/bin/xcrun /usr/bin/hdiutil /usr/bin/codesign /usr/bin/plutil /usr/bin/xattr; do
  [ -x "$tool" ] || preflight_fail "Required existing tool is unavailable: $tool"
done
/usr/bin/xcrun --sdk macosx --show-sdk-path >/dev/null 2>&1 ||
  preflight_fail 'A selected macOS SDK is unavailable.'
for tool in swiftc clang clang++ SetFile; do
  /usr/bin/xcrun --sdk macosx --find "$tool" >/dev/null 2>&1 ||
    preflight_fail "Required Xcode tool unavailable: $tool"
done
# The launcher and native payload inherit this environment; the existing inner
# RUN explicitly admits JAVA_HOME. Verify the exported binding before admission.
/bin/bash -c 'test -n "$JAVA_HOME" && test -x "$JAVA_HOME/bin/java"' ||
  preflight_fail 'Exported JAVA_HOME did not survive child process launch.'
printf 'VexRelay preflight PASS: Apple silicon JDK 21, Node, macOS SDK and Product build tools (no installation).\n'

EXPECTED='fd603c1ea2565acc7a00af3a929ce9b2378c05b5bd171131e35cf016a753a9ce'
PACKAGE_NAME='Vex-VEXLIFE-PROD-794-MAC-PROOF-A003--sha256-fd603c1ea2565acc7a00af3a929ce9b2378c05b5bd171131e35cf016a753a9ce.zip'
DOWNLOADS="$HOME/Downloads"
[ -d "$DOWNLOADS" ] && [ ! -L "$DOWNLOADS" ] || {
  printf '%s\n' 'VexRelay: Downloads must be an existing non-symlink directory.' >&2
  exit 1
}
PACKAGE="$DOWNLOADS/$PACKAGE_NAME"
check_exact_package() {
  [ -f "$1" ] && [ ! -L "$1" ] && [ "$(/usr/bin/shasum -a 256 "$1" | /usr/bin/cut -d ' ' -f 1)" = "$EXPECTED" ]
}
if [ -e "$PACKAGE" ] || [ -L "$PACKAGE" ]; then
  check_exact_package "$PACKAGE" || {
    printf 'VexRelay: refusing to overwrite mismatched existing package: %s\n' "$PACKAGE" >&2
    exit 1
  }
else
  STAGING="$(/usr/bin/mktemp "$DOWNLOADS/.vex-relay-794.XXXXXX")"
  trap '/bin/rm -f -- "$STAGING"' EXIT
  /usr/bin/base64 -D > "$STAGING" <<'VEX_RELAY_OUTER_ZIP_BASE64'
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
LDhcR5gI++w9wts8uUe7UJelG9G1YGMYbFZrnvVk2DScg7n1hjZzy9oPpF2M6Md4h9Ga/sCzupUE
pVidQzPOyTLdzJXJOekClc5b/qv0hcyROtyl45r+W7pbP/b1QKWQi1e0eaFLXUvFrZS8qUSTc6tq
ro0spOYopJifa8nzikNQWVkBo1RNylIh9OoIiOT8E/nBu/mme8RzWM4dwxmbr803UEsDBAoAAAAA
ALqLll0AAAAAAAAAAAAAAAAIAAAAcGF5bG9hZC9QSwMECgAAAAAAuouWXR+5TJ/5NwAA+TcAABoA
AABwYXlsb2FkL2lubmVyLXZleHJlbGF5LnppcFBLAwQUAAAIAAC5i5ZdiIi9p/ECAADxAgAAFQAA
AFBBQ0tBR0UtTUFOSUZFU1QuanNvbnsKICAic2NoZW1hVmVyc2lvbiI6ICJ2ZXgucmVsYXkuaW5w
dXQtcGFja2FnZS92MiIsCiAgImNvbnRpbnVpdHkiOiAiW1ZYRyBSZWFsRm9yZXZlcl0iLAogICJ0
YXNrUmVmIjogInRhc2sudmV4bGlmZS1wcm9kLjc5NC5tYWMtc291cmNlLXByb29mLmlubmVyIiwK
ICAiYXR0ZW1wdFJlZiI6ICJhdHRlbXB0LnZleGxpZmUtcHJvZC43OTQubWFjLXNvdXJjZS1wcm9v
Zi5kOWY2YWU4OC03MGU5LTQ0YWQtOWJlOS1jMDRhOTFlMzkwZjQuaW5uZXIiLAogICJwYWNrYWdl
UmVmIjogInBhY2thZ2UudmV4bGlmZS1wcm9kLjc5NC5tYWMtc291cmNlLXByb29mLmQ5ZjZhZTg4
LTcwZTktNDRhZC05YmU5LWMwNGE5MWUzOTBmNC5pbm5lciIsCiAgIm1hbmlmZXN0RGlnZXN0Ijog
Ijg2NzhhMTY2M2VmNmI4N2MyNzRmYzg0NWYyZDBkZmNlZjY2NmQxMmUzODMwNTYyMjQyZWM4M2Iw
ZDFiOWUxZTciLAogICJtZW1iZXJDb3VudEV4Y2x1ZGluZ1BhY2thZ2VNYW5pZmVzdCI6IDEsCiAg
ImNvbnRlbnRTZXREaWdlc3QiOiAiN2Y2MmM1NjZkZGExNWFiOWM5NmU4ODEyYmRhYmRlM2EwNWE5
NjI4ZmJiMWViYjliMjg4NGM0ZTM5NGZkOTg1ZSIsCiAgIm1lbWJlcnMiOiBbCiAgICB7CiAgICAg
ICJwYXRoIjogInRhc2subWFuaWZlc3QuanNvbiIsCiAgICAgICJzaGEyNTYiOiAiODZhZjgyZGNm
NTk5NGVlZWE1MGYyZmQzNTlhNTQ4ZDU5OGM0MmM0ZWU4OTRmNmU3MTBmMzMyYzlmMTI1YjdhZiIs
CiAgICAgICJieXRlcyI6IDEzMzI0CiAgICB9CiAgXQp9ClBLAwQUAAAIAAC5i5Zdu3NcRQw0AAAM
NAAAEgAAAHRhc2subWFuaWZlc3QuanNvbnsKICAic2NoZW1hVmVyc2lvbiI6ICJ2ZXgucmVsYXku
dGFzay92MiIsCiAgImNvbnRpbnVpdHkiOiAiW1ZYRyBSZWFsRm9yZXZlcl0iLAogICJ0YXNrUmVm
IjogInRhc2sudmV4bGlmZS1wcm9kLjc5NC5tYWMtc291cmNlLXByb29mLmlubmVyIiwKICAiYXR0
ZW1wdFJlZiI6ICJhdHRlbXB0LnZleGxpZmUtcHJvZC43OTQubWFjLXNvdXJjZS1wcm9vZi5kOWY2
YWU4OC03MGU5LTQ0YWQtOWJlOS1jMDRhOTFlMzkwZjQuaW5uZXIiLAogICJyZXF1ZXN0UmVmIjog
InJlcXVlc3QudmV4bGlmZS1wcm9kLjc5NC5tYWMtc291cmNlLXByb29mLmQ5ZjZhZTg4LTcwZTkt
NDRhZC05YmU5LWMwNGE5MWUzOTBmNC5pbm5lciIsCiAgImNvcnJlbGF0aW9uUmVmIjogImNvcnJl
bGF0aW9uLnZleGxpZmUtcHJvZC43OTQubWFjLXNvdXJjZS1wcm9vZi5kOWY2YWU4OC03MGU5LTQ0
YWQtOWJlOS1jMDRhOTFlMzkwZjQuaW5uZXIiLAogICJwYWNrYWdlUmVmIjogInBhY2thZ2UudmV4
bGlmZS1wcm9kLjc5NC5tYWMtc291cmNlLXByb29mLmQ5ZjZhZTg4LTcwZTktNDRhZC05YmU5LWMw
NGE5MWUzOTBmNC5pbm5lciIsCiAgIm9yaWdpbmFsIjogewogICAgIm9yaWdpbmFsSW50ZW50Ijog
IlJlc3RvcmUgYWN0dWFsIFN0YWJsZSAxLjAuMiB0byAxLjAuMyByZWxlYXNlIG5vdGlmaWNhdGlv
biBhbmQgcHJlc2VydmUgZXhhY3QgY2hhbm5lbC9kb3dubG9hZCBpbnRlZ3JpdHkuIiwKICAgICJv
cmlnaW5hbEdvYWwiOiAiUHJvdmUgdGhlIGV4YWN0IFBSIDc5NCBNYWMgY2FuZGlkYXRlIGFydGlm
YWN0IHVzaW5nIHRoZSBQcm9kdWN0LW93bmVkIHByb29mOyByZXR1cm4gZXZpZGVuY2UgZm9yIGlu
dGVncmF0aW9uIGFuZCBzZXBhcmF0ZSBsaXZlZCBhY2NlcHRhbmNlLiIsCiAgICAidXNlclByb3Rl
Y3RlZEludGVudCI6ICJObyBwdWJsaWNhdGlvbiwgaW5zdGFsbGF0aW9uLCBIb21lIG11dGF0aW9u
LCBhcHByb3ZhbCwgUkVBRFkgb3IgbWVyZ2UuIFByZXNlcnZlIGhpc3RvcmljYWwgcmVsZWFzZXM7
IGRvIG5vdCBwZXJmb3JtIGEgcHVibGljIGVmZmVjdC4iLAogICAgInNvdXJjZVJlZnMiOiBbCiAg
ICAgICJnaXRodWIucHVsbC52ZXhsaWZlLXByb2QuNzk0IiwKICAgICAgInNvdXJjZS52ZXhsaWZl
LXByb2QuZG9jcy5yZWxlYXNlLlJFTEVBU0VTIiwKICAgICAgInNvdXJjZS52ZXhsaWZlLXByb2Qu
dG9vbHMucmVsZWFzZS5wcm92ZS1tYWMtY2FuZGlkYXRlIgogICAgXQogIH0sCiAgImxhbmUiOiB7
CiAgICAiZW50cnlDbGFzcyI6ICJGT1VOREFUSU9OX0RFTFRBIiwKICAgICJzY29wZU1vZGUiOiAi
U1RBR0VfQk9VTkRFRCIsCiAgICAibGFuZVJlZiI6ICJsYW5lLnZleGxpZmUtcHJvZC43OTQiLAog
ICAgInBhcmVudFJvb3RSZWYiOiAiZ2l0aHViLnB1bGwudmV4bGlmZS1wcm9kLjc5NCIsCiAgICAi
d29ya1JlZiI6ICJnaXRodWIucHVsbC52ZXhsaWZlLXByb2QuNzk0IiwKICAgICJjbGFpbVJlZiI6
ICJjbGFpbS52ZXhsaWZlLXByb2QuNzk0LnJlbGVhc2UtdXBkYXRlLWludGVncml0eSIsCiAgICAi
cmV0dXJuUm91dGVSZWYiOiAiZ2l0aHViLnB1bGwudmV4bGlmZS1wcm9kLjc5NCIsCiAgICAib3du
ZXJSZWYiOiAib3duZXIudmV4bGlmZS1wcm9kLnJlbGVhc2UiLAogICAgInJvb3RIdWJSZWYiOiAi
Z2l0aHViLnJlcG9zaXRvcnkudmV4bGlmZS1wcm9kIgogIH0sCiAgInJvbGUiOiB7CiAgICAiYWN0
aXZlUm9sZSI6ICJDT0RFUiIsCiAgICAicm9sZVJlZiI6ICJyb2xlLmNvZGVyLnZleGxpZmUtcHJv
ZC43OTQiLAogICAgImluc3RhbmNlUmVmIjogImluc3RhbmNlLmNoYXRncHQudmV4bGlmZS1wcm9k
Ljc5NC5kOWY2YWU4OC03MGU5LTQ0YWQtOWJlOS1jMDRhOTFlMzkwZjQiLAogICAgIm9jY3VwYW5j
eVJlZiI6ICJvY2N1cGFuY3kuY2hhdGdwdC52ZXhsaWZlLXByb2QuNzk0LmQ5ZjZhZTg4LTcwZTkt
NDRhZC05YmU5LWMwNGE5MWUzOTBmNCIsCiAgICAicHJvdmlkZXJCaW5kaW5nUmVmIjogInByb3Zp
ZGVyLmNoYXRncHQuZ2l0aHViIiwKICAgICJ0aHJlYWRSZWYiOiAidGhyZWFkLnZleGxpZmUtcHJv
ZC43OTQiLAogICAgImF1dGhvcml0eUVudmVsb3BlUmVmIjogInRyYW5zYWN0aW9uLnZleGxpZmUt
cHJvZC43OTQubWFjLXNvdXJjZS1wcm9vZiIKICB9LAogICJjYXBhYmlsaXRpZXMiOiB7CiAgICAi
cGxhdGZvcm1HaXRIdWJSZWFkIjogIkFWQUlMQUJMRSIsCiAgICAicGxhdGZvcm1HaXRIdWJXcml0
ZSI6ICJVTkFWQUlMQUJMRSIKICB9LAogICJleGVjdXRpb24iOiB7CiAgICAiaG9zdFByb2ZpbGUi
OiAibWFjb3MtdmljdG9yIiwKICAgICJleGVjdXRpb25TdXJmYWNlIjogIk1BQ19aSVBfUlVOX0NP
TU1BTkQiLAogICAgInNpbmdsZVVzZU5vbmNlIjogImQ5ZjZhZTg4LTcwZTktNDRhZC05YmU5LWMw
NGE5MWUzOTBmNC5pbm5lciIsCiAgICAiZHVwbGljYXRlQXR0ZW1wdE1hcmtlciI6ICJtYXJrZXIu
dmV4bGlmZS1wcm9kLjc5NC5kOWY2YWU4OC03MGU5LTQ0YWQtOWJlOS1jMDRhOTFlMzkwZjQiLAog
ICAgImR1cGxpY2F0ZVByb3RlY3Rpb25Nb2RlIjogIk9VVEVSX1JFTEFZX0JPVU5EIiwKICAgICJm
b3JtZWRBdCI6ICIyMDI2LTEyLTIzVDAxOjI5OjUxLjIzMFoiLAogICAgImV4cGlyZXNBdE9yTnVs
bCI6ICIyMDI2LTEyLTI0VDAxOjI5OjUxLjIzMFoiCiAgfSwKICAid29ya3NwYWNlIjogewogICAg
Im1vZGUiOiAiUlVOX1JPT1QiLAogICAgInByb2plY3RSZWYiOiAicHJvamVjdC52ZXhsaWZlLXBy
b2QuNzk0Lm1hYy1wcm9vZiIsCiAgICAicHJvamVjdFBhdGgiOiAicmVsZWFzZS11cGRhdGUtaW50
ZWdyaXR5IiwKICAgICJjcmVhdGVSb290IjogdHJ1ZSwKICAgICJjcmVhdGVQcm9qZWN0UGF0aCI6
IHRydWUKICB9LAogICJyZXBvc2l0b3JpZXMiOiBbCiAgICB7CiAgICAgICJyZXBvc2l0b3J5UmVm
IjogInByaW1hcnkiLAogICAgICAibW9kZSI6ICJDTE9ORV9JTl9XT1JLU1BBQ0UiLAogICAgICAi
bmFtZVdpdGhPd25lciI6ICJWZXhHUFQvVmV4TGlmZS1Qcm9kIiwKICAgICAgImxvY2FsUGF0aCI6
ICJyZXBvIiwKICAgICAgInJlbW90ZSI6ICJvcmlnaW4iLAogICAgICAiYmFzZUJyYW5jaCI6ICJt
YWluIiwKICAgICAgImFjY2VwdGVkQmFzZSI6ICJmMmM0MDE3YTJkNWQwNjZhZjg3YmQxNTc1YzNi
NzYwMDJkYWZmOWY1IiwKICAgICAgImV4cGVjdGVkSGVhZCI6ICJhMmU5N2ZmYjNjZjY5M2NlMzQ1
N2RmODdjOGExNmYzZmFlNTZjNmZiIiwKICAgICAgImJyYW5jaCI6ICJmaXgvcmVsZWFzZS11cGRh
dGUtaW50ZWdyaXR5IiwKICAgICAgImV4cGVjdGVkUmVtb3RlVXJsIjogImh0dHBzOi8vZ2l0aHVi
LmNvbS9WZXhHUFQvVmV4TGlmZS1Qcm9kLmdpdCIsCiAgICAgICJjbG9uZVVybCI6ICJodHRwczov
L2dpdGh1Yi5jb20vVmV4R1BUL1ZleExpZmUtUHJvZC5naXQiLAogICAgICAiY2xvbmVUcmFuc3Bv
cnQiOiAiR0lUIiwKICAgICAgImNoZWNrb3V0UmVmIjogImEyZTk3ZmZiM2NmNjkzY2UzNDU3ZGY4
N2M4YTE2ZjNmYWU1NmM2ZmIiCiAgICB9CiAgXSwKICAiYXV0aG9yaXR5IjogewogICAgImF1dGhv
cml0eVJlZiI6ICJ0cmFuc2FjdGlvbi52ZXhsaWZlLXByb2QuNzk0Lm1hYy1zb3VyY2UtcHJvb2Yi
LAogICAgImF1dGhvcml0eU1vZGUiOiAiRVhBQ1RfU1RBR0VfRUZGRUNUUyIsCiAgICAiZ3JhbnRl
ZEVmZmVjdHMiOiBbCiAgICAgICJSRUFEX1JFUE9TSVRPUlkiLAogICAgICAiQ0hFQ0tfU1RBVEUi
LAogICAgICAiUlVOX0xPQ0FMX0NPTU1BTkQiLAogICAgICAiUVVFUllfUFJPVklERVIiLAogICAg
ICAiRk9STV9SRVNVTFQiCiAgICBdLAogICAgImNvbmRpdGlvbmFsRWZmZWN0cyI6IFtdLAogICAg
ImNvbnN1bWVkRWZmZWN0cyI6IFtdLAogICAgInJlbWFpbmluZ0VmZmVjdHMiOiBbCiAgICAgICJS
RUFEX1JFUE9TSVRPUlkiLAogICAgICAiQ0hFQ0tfU1RBVEUiLAogICAgICAiUlVOX0xPQ0FMX0NP
TU1BTkQiLAogICAgICAiUVVFUllfUFJPVklERVIiLAogICAgICAiRk9STV9SRVNVTFQiCiAgICBd
LAogICAgImhlbGRFZmZlY3RzIjogWwogICAgICAiQVBQUk9WRV9FWEFDVF9IRUFEIiwKICAgICAg
Ik1BUktfUkVBRFkiLAogICAgICAiT1JESU5BUllfTUVSR0UiCiAgICBdLAogICAgInJlcG9zaXRv
cnlNZW1icmFuZXMiOiBbCiAgICAgIHsKICAgICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5
IiwKICAgICAgICAiYWxsb3dlZFBhdGhzIjogWwogICAgICAgICAgIi5naXRodWIvd29ya2Zsb3dz
L3JlbGVhc2UtdXBkYXRlLWludGVncml0eS55bWwiLAogICAgICAgICAgIi5naXRodWIvd29ya2Zs
b3dzL3JlbGVhc2UueW1sIiwKICAgICAgICAgICJkb2NzL2ZvdW5kYXRpb24vSU5ERVgubWQiLAog
ICAgICAgICAgImRvY3MvcmVsZWFzZS9SRUxFQVNFUy5tZCIsCiAgICAgICAgICAic2l0ZS9hc3Nl
dHMvc2l0ZS5qcyIsCiAgICAgICAgICAic3JjL2NvbW1vbk1haW4vamF2YXNjcmlwdC92ZXhsaWZl
LXAxLXJ1bnRpbWUvMDcwLXF1aWNrLWFjdGlvbnMuanMiLAogICAgICAgICAgInNyYy9jb21tb25N
YWluL2phdmFzY3JpcHQvdmV4bGlmZS1wMS1ydW50aW1lLzEyMC1yZWxlYXNlLWFsZXJ0cy5qcyIs
CiAgICAgICAgICAic3JjL2NvbW1vbk1haW4vamF2YXNjcmlwdC92ZXhsaWZlLXAxLXJ1bnRpbWUv
NDc1LWxheW91dC13aXJpbmcuanMiLAogICAgICAgICAgInNyYy9jb21tb25NYWluL2tvdGxpbi92
ZXhsaWZlL3JlbGVhc2UvVmV4TGlmZUluc3RhbGxlZFJlbGVhc2VJZGVudGl0eS5rdCIsCiAgICAg
ICAgICAic3JjL2NvbW1vblRlc3Qva290bGluL3ZleGxpZmUvd2ViL1ZleExpZmVSZWxlYXNlQWxl
cnRzQ2FycmllclRlc3Qua3QiLAogICAgICAgICAgInNyYy9qdm1NYWluL2tvdGxpbi92ZXhsaWZl
L3JlbGVhc2UvVmV4TGlmZUdpdEh1YlJlbGVhc2VQcm92aWRlci5rdCIsCiAgICAgICAgICAic3Jj
L2p2bU1haW4va290bGluL3ZleGxpZmUvcmVsZWFzZS9WZXhMaWZlTWFjSW5zdGFsbGVkUmVsZWFz
ZS5rdCIsCiAgICAgICAgICAic3JjL2p2bU1haW4va290bGluL3ZleGxpZmUvcmVsZWFzZS9WZXhM
aWZlUmVsZWFzZVVwZGF0ZXMua3QiLAogICAgICAgICAgInNyYy9qdm1NYWluL2tvdGxpbi92ZXhs
aWZlL3NlcnZpY2UvVmV4TGlmZVByb2RMb2NhbFNlcnZpY2Uua3QiLAogICAgICAgICAgInNyYy9q
dm1UZXN0L2tvdGxpbi92ZXhsaWZlL3JlbGVhc2UvVmV4TGlmZUdpdEh1YlJlbGVhc2VQcm92aWRl
clRlc3Qua3QiLAogICAgICAgICAgInNyYy9qdm1UZXN0L2tvdGxpbi92ZXhsaWZlL3JlbGVhc2Uv
VmV4TGlmZVJlbGVhc2VFeHBlcmllbmNlVGVzdC5rdCIsCiAgICAgICAgICAic3JjL2p2bVRlc3Qv
cmVzb3VyY2VzL3JlbGVhc2UvcHVibGlzaGVkLXN0YWJsZS0xLjAuMi0xLjAuMy5qc29uIiwKICAg
ICAgICAgICJzcmMvanZtVGVzdC9yZXNvdXJjZXMvcmVsZWFzZS9wdWJsaXNoZWQtdmVyc2lvbmVk
LXByZXZpZXcuanNvbiIsCiAgICAgICAgICAidG9vbHMvcmVsZWFzZS9wcm92ZS1tYWMtY2FuZGlk
YXRlLnNoIiwKICAgICAgICAgICJ0b29scy9yZWxlYXNlL3Byb3ZlLXJlbGVhc2UtZG93bmxvYWQt
cm91dGUubWpzIiwKICAgICAgICAgICJ0b29scy9yZWxlYXNlL3Byb3ZlLXJlbGVhc2UtdXBkYXRl
LnNoIiwKICAgICAgICAgICJ0b29scy9yZWxlYXNlL3B1Ymxpc2gtbWFjLXJlbGVhc2Uuc2giLAog
ICAgICAgICAgInRvb2xzL3JlbGVhc2UvdGVzdF9yZWxlYXNlX3B1YmxpY2F0aW9uLnB5IiwKICAg
ICAgICAgICJ0b29scy9yZWxlYXNlL3ZlcmlmeS1yZWxlYXNlLXB1YmxpY2F0aW9uLnB5IgogICAg
ICAgIF0KICAgICAgfQogICAgXSwKICAgICJhbGxvd2VkRXhlY3V0YWJsZXMiOiBbCiAgICAgICJn
aXQiLAogICAgICAiYmFzaCIKICAgIF0sCiAgICAiYWxsb3dlZEVudmlyb25tZW50IjogWwogICAg
ICAiSkFWQV9IT01FIgogICAgXSwKICAgICJyZW1vdGVPYnNlcnZhdGlvbk93bmVyIjogIkxvY2Fs
UmVsYXkiLAogICAgImFsbG93TXV0YXRpb25Mb29wIjogZmFsc2UsCiAgICAic3RvcENvbmRpdGlv
bnMiOiBbCiAgICAgICJTVE9QX09OX1VOS05PV04iLAogICAgICAiU1RPUF9PTl9QQVRIX0VTQ0FQ
RSIsCiAgICAgICJTVE9QX09OX0FVVEhfQkxPQ0siLAogICAgICAiU1RPUF9PTl9URVNUX0ZBSUxV
UkUiCiAgICBdCiAgfSwKICAic291cmNlIjogewogICAgInNvdXJjZVNldFJlZiI6ICJzb3VyY2Ut
c2V0LnZleGxpZmUtcHJvZC43OTQuOGVlNTY5Y2U1NTYwZjQ3YzYyNWM3OGYxYTZiYTM5YTUzMTcw
MzlkMCIsCiAgICAic291cmNlVmVyc2lvblJlZiI6ICJzb3VyY2UtdmVyc2lvbi52ZXhsaWZlLXBy
b2QuNzk0LmEyZTk3ZmZiM2NmNjkzY2UzNDU3ZGY4N2M4YTE2ZjNmYWU1NmM2ZmIiLAogICAgIm92
ZXJsYXBFdmlkZW5jZVJlZiI6ICJvdmVybGFwLnZleGxpZmUtcHJvZC43OTQuZXhhY3QtY2FuZGlk
YXRlLW9ubHkiLAogICAgImFjdGl2ZUNvbmZsaWN0U3RhdGUiOiAiTk9ORSIsCiAgICAiY2FuZGlk
YXRlU3RhdGUiOiAiRVhBQ1QiLAogICAgImNhbmRpZGF0ZUhlYWQiOiAiYTJlOTdmZmIzY2Y2OTNj
ZTM0NTdkZjg3YzhhMTZmM2ZhZTU2YzZmYiIsCiAgICAiY2FuZGlkYXRlVHJlZSI6ICI4ZWU1Njlj
ZTU1NjBmNDdjNjI1Yzc4ZjFhNmJhMzlhNTMxNzAzOWQwIiwKICAgICJleHBlY3RlZENoYW5nZWRQ
YXRocyI6IFsKICAgICAgewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAg
ICAgICJwYXRoIjogIi5naXRodWIvd29ya2Zsb3dzL3JlbGVhc2UtdXBkYXRlLWludGVncml0eS55
bWwiCiAgICAgIH0sCiAgICAgIHsKICAgICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwK
ICAgICAgICAicGF0aCI6ICIuZ2l0aHViL3dvcmtmbG93cy9yZWxlYXNlLnltbCIKICAgICAgfSwK
ICAgICAgewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAgICJwYXRo
IjogImRvY3MvZm91bmRhdGlvbi9JTkRFWC5tZCIKICAgICAgfSwKICAgICAgewogICAgICAgICJy
ZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAgICJwYXRoIjogImRvY3MvcmVsZWFzZS9S
RUxFQVNFUy5tZCIKICAgICAgfSwKICAgICAgewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInBy
aW1hcnkiLAogICAgICAgICJwYXRoIjogInNpdGUvYXNzZXRzL3NpdGUuanMiCiAgICAgIH0sCiAg
ICAgIHsKICAgICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwKICAgICAgICAicGF0aCI6
ICJzcmMvY29tbW9uTWFpbi9qYXZhc2NyaXB0L3ZleGxpZmUtcDEtcnVudGltZS8wNzAtcXVpY2st
YWN0aW9ucy5qcyIKICAgICAgfSwKICAgICAgewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInBy
aW1hcnkiLAogICAgICAgICJwYXRoIjogInNyYy9jb21tb25NYWluL2phdmFzY3JpcHQvdmV4bGlm
ZS1wMS1ydW50aW1lLzEyMC1yZWxlYXNlLWFsZXJ0cy5qcyIKICAgICAgfSwKICAgICAgewogICAg
ICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAgICJwYXRoIjogInNyYy9jb21t
b25NYWluL2phdmFzY3JpcHQvdmV4bGlmZS1wMS1ydW50aW1lLzQ3NS1sYXlvdXQtd2lyaW5nLmpz
IgogICAgICB9LAogICAgICB7CiAgICAgICAgInJlcG9zaXRvcnlSZWYiOiAicHJpbWFyeSIsCiAg
ICAgICAgInBhdGgiOiAic3JjL2NvbW1vbk1haW4va290bGluL3ZleGxpZmUvcmVsZWFzZS9WZXhM
aWZlSW5zdGFsbGVkUmVsZWFzZUlkZW50aXR5Lmt0IgogICAgICB9LAogICAgICB7CiAgICAgICAg
InJlcG9zaXRvcnlSZWYiOiAicHJpbWFyeSIsCiAgICAgICAgInBhdGgiOiAic3JjL2NvbW1vblRl
c3Qva290bGluL3ZleGxpZmUvd2ViL1ZleExpZmVSZWxlYXNlQWxlcnRzQ2FycmllclRlc3Qua3Qi
CiAgICAgIH0sCiAgICAgIHsKICAgICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwKICAg
ICAgICAicGF0aCI6ICJzcmMvanZtTWFpbi9rb3RsaW4vdmV4bGlmZS9yZWxlYXNlL1ZleExpZmVH
aXRIdWJSZWxlYXNlUHJvdmlkZXIua3QiCiAgICAgIH0sCiAgICAgIHsKICAgICAgICAicmVwb3Np
dG9yeVJlZiI6ICJwcmltYXJ5IiwKICAgICAgICAicGF0aCI6ICJzcmMvanZtTWFpbi9rb3RsaW4v
dmV4bGlmZS9yZWxlYXNlL1ZleExpZmVNYWNJbnN0YWxsZWRSZWxlYXNlLmt0IgogICAgICB9LAog
ICAgICB7CiAgICAgICAgInJlcG9zaXRvcnlSZWYiOiAicHJpbWFyeSIsCiAgICAgICAgInBhdGgi
OiAic3JjL2p2bU1haW4va290bGluL3ZleGxpZmUvcmVsZWFzZS9WZXhMaWZlUmVsZWFzZVVwZGF0
ZXMua3QiCiAgICAgIH0sCiAgICAgIHsKICAgICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5
IiwKICAgICAgICAicGF0aCI6ICJzcmMvanZtTWFpbi9rb3RsaW4vdmV4bGlmZS9zZXJ2aWNlL1Zl
eExpZmVQcm9kTG9jYWxTZXJ2aWNlLmt0IgogICAgICB9LAogICAgICB7CiAgICAgICAgInJlcG9z
aXRvcnlSZWYiOiAicHJpbWFyeSIsCiAgICAgICAgInBhdGgiOiAic3JjL2p2bVRlc3Qva290bGlu
L3ZleGxpZmUvcmVsZWFzZS9WZXhMaWZlR2l0SHViUmVsZWFzZVByb3ZpZGVyVGVzdC5rdCIKICAg
ICAgfSwKICAgICAgewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAg
ICJwYXRoIjogInNyYy9qdm1UZXN0L2tvdGxpbi92ZXhsaWZlL3JlbGVhc2UvVmV4TGlmZVJlbGVh
c2VFeHBlcmllbmNlVGVzdC5rdCIKICAgICAgfSwKICAgICAgewogICAgICAgICJyZXBvc2l0b3J5
UmVmIjogInByaW1hcnkiLAogICAgICAgICJwYXRoIjogInNyYy9qdm1UZXN0L3Jlc291cmNlcy9y
ZWxlYXNlL3B1Ymxpc2hlZC1zdGFibGUtMS4wLjItMS4wLjMuanNvbiIKICAgICAgfSwKICAgICAg
ewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAgICJwYXRoIjogInNy
Yy9qdm1UZXN0L3Jlc291cmNlcy9yZWxlYXNlL3B1Ymxpc2hlZC12ZXJzaW9uZWQtcHJldmlldy5q
c29uIgogICAgICB9LAogICAgICB7CiAgICAgICAgInJlcG9zaXRvcnlSZWYiOiAicHJpbWFyeSIs
CiAgICAgICAgInBhdGgiOiAidG9vbHMvcmVsZWFzZS9wcm92ZS1tYWMtY2FuZGlkYXRlLnNoIgog
ICAgICB9LAogICAgICB7CiAgICAgICAgInJlcG9zaXRvcnlSZWYiOiAicHJpbWFyeSIsCiAgICAg
ICAgInBhdGgiOiAidG9vbHMvcmVsZWFzZS9wcm92ZS1yZWxlYXNlLWRvd25sb2FkLXJvdXRlLm1q
cyIKICAgICAgfSwKICAgICAgewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAog
ICAgICAgICJwYXRoIjogInRvb2xzL3JlbGVhc2UvcHJvdmUtcmVsZWFzZS11cGRhdGUuc2giCiAg
ICAgIH0sCiAgICAgIHsKICAgICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwKICAgICAg
ICAicGF0aCI6ICJ0b29scy9yZWxlYXNlL3B1Ymxpc2gtbWFjLXJlbGVhc2Uuc2giCiAgICAgIH0s
CiAgICAgIHsKICAgICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwKICAgICAgICAicGF0
aCI6ICJ0b29scy9yZWxlYXNlL3Rlc3RfcmVsZWFzZV9wdWJsaWNhdGlvbi5weSIKICAgICAgfSwK
ICAgICAgewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAgICJwYXRo
IjogInRvb2xzL3JlbGVhc2UvdmVyaWZ5LXJlbGVhc2UtcHVibGljYXRpb24ucHkiCiAgICAgIH0K
ICAgIF0sCiAgICAiaW50ZW50aW9uYWxseVVuY2hhbmdlZEF1dGhvcml6ZWRQYXRocyI6IFtdCiAg
fSwKICAicG9saWN5IjogewogICAgIm1heE91dGVyUmV0dXJuRmlsZXMiOiAxMCwKICAgICJtYXhT
ZWxlY3RlZFNvdXJjZUVudHJpZXMiOiAxMCwKICAgICJtYXhTZWxlY3RlZFNvdXJjZUJ5dGVzIjog
MjUwMDAwLAogICAgIm1heERpZmZCeXRlcyI6IDUwMDAwMDAsCiAgICAicmVxdWlyZVJhY2VQcmVm
bGlnaHRCZWZvcmVNdXRhdGlvbiI6IGZhbHNlLAogICAgInJlcXVpcmVMb2NhbFZhbGlkYXRpb25C
ZWZvcmVQdWJsaXNoIjogZmFsc2UsCiAgICAicmVxdWlyZUlucHV0UGFja2FnZU1hbmlmZXN0Ijog
dHJ1ZSwKICAgICJzaWdub2ZmQ29tbWl0IjogdHJ1ZSwKICAgICJkcmFmdFB1bGxSZXF1ZXN0Ijog
dHJ1ZQogIH0sCiAgIm9wZXJhdGlvbnMiOiBbCiAgICB7CiAgICAgICJyZWYiOiAicmVjaXBlLnNv
dXJjZS1vd25lci5yZWFkLXN0YXRlIiwKICAgICAgIm9wIjogIlJFQUQiLAogICAgICAiYWN0aW9u
IjogIlJFUE9TSVRPUllfU1RBVEUiLAogICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5Igog
ICAgfSwKICAgIHsKICAgICAgInJlZiI6ICJyZWNpcGUuc291cmNlLW93bmVyLmV4cGVjdGVkLWhl
YWQiLAogICAgICAib3AiOiAiQ0hFQ0siLAogICAgICAiYWN0aW9uIjogIkVYUEVDVEVEX0hFQUQi
LAogICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwKICAgICAgImV4cGVjdGVkIjogImEy
ZTk3ZmZiM2NmNjkzY2UzNDU3ZGY4N2M4YTE2ZjNmYWU1NmM2ZmIiCiAgICB9LAogICAgewogICAg
ICAicmVmIjogInJlY2lwZS5zb3VyY2Utb3duZXIuZXhwZWN0ZWQtdHJlZSIsCiAgICAgICJvcCI6
ICJDSEVDSyIsCiAgICAgICJhY3Rpb24iOiAiRVhQRUNURURfVFJFRSIsCiAgICAgICJyZXBvc2l0
b3J5UmVmIjogInByaW1hcnkiLAogICAgICAiZXhwZWN0ZWQiOiAiOGVlNTY5Y2U1NTYwZjQ3YzYy
NWM3OGYxYTZiYTM5YTUzMTcwMzlkMCIKICAgIH0sCiAgICB7CiAgICAgICJyZWYiOiAicmVjaXBl
LnNvdXJjZS1vd25lci5wcm9vZi4xIiwKICAgICAgIm9wIjogIlJVTiIsCiAgICAgICJhY3Rpb24i
OiAiQ09NTUFORCIsCiAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAiY29t
bWFuZCI6ICJiYXNoIiwKICAgICAgImFyZ3MiOiBbCiAgICAgICAgInRvb2xzL3JlbGVhc2UvcHJv
dmUtbWFjLWNhbmRpZGF0ZS5zaCIKICAgICAgXSwKICAgICAgInByb29mQ2xhc3MiOiAiVEVTVCIs
CiAgICAgICJtdXRhdGlvbkNsYXNzIjogIk5PTkUiLAogICAgICAiY2FuZGlkYXRlRXZpZGVuY2Ui
OiB0cnVlLAogICAgICAiYWNjZXB0ZWRFeGl0Q29kZXMiOiBbCiAgICAgICAgMAogICAgICBdLAog
ICAgICAidGltZW91dE1zIjogMzYwMDAwMCwKICAgICAgImluaGVyaXRFbnZLZXlzIjogWwogICAg
ICAgICJKQVZBX0hPTUUiCiAgICAgIF0KICAgIH0sCiAgICB7CiAgICAgICJyZWYiOiAicmVjaXBl
LnNvdXJjZS1vd25lci5yZXZpZXciLAogICAgICAib3AiOiAiUVVFUlkiLAogICAgICAiYWN0aW9u
IjogIlJFVklFV19TTkFQU0hPVCIsCiAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAog
ICAgICAiYmFzZSI6ICJmMmM0MDE3YTJkNWQwNjZhZjg3YmQxNTc1YzNiNzYwMDJkYWZmOWY1IiwK
ICAgICAgImhlYWQiOiAiYTJlOTdmZmIzY2Y2OTNjZTM0NTdkZjg3YzhhMTZmM2ZhZTU2YzZmYiIs
CiAgICAgICJtYXhGaWxlcyI6IDEwCiAgICB9LAogICAgewogICAgICAicmVmIjogInJlY2lwZS5z
b3VyY2Utb3duZXIucmVzcG9uZCIsCiAgICAgICJvcCI6ICJSRVNQT05EIiwKICAgICAgImFjdGlv
biI6ICJDQU5PTklDQUxfUkVUVVJOIgogICAgfQogIF0sCiAgImNvbXBsZXRpb25Qb2xpY3kiOiB7
CiAgICAicHJvZ3Jlc3NNb2RlIjogIkVYQUNUX1NUQUdFX0dBVEUiLAogICAgImNvbXBsZXRpb25U
YXJnZXQiOiAiRVhBQ1RfTkFNRURfR0FURSIsCiAgICAic3RhZ2VHYXRlT3JOdWxsIjogIkVYQUNU
X0hFQURfU09VUkNFX09XTkVSX1BST09GIiwKICAgICJhdXRvbWF0aWNDb250aW51YXRpb24iOiB0
cnVlLAogICAgImh1bWFuUm91bmRUcmlwUG9saWN5IjogIklSUkVEVUNJQkxFX09OTFkiLAogICAg
InN0b3BPbmx5T24iOiBbCiAgICAgICJURVJNSU5BTCIsCiAgICAgICJDQUdFIiwKICAgICAgIlVT
RVJfQUNUSU9OX1JFUVVJUkVEIiwKICAgICAgIkFVVEhPUklUWV9VTkFWQUlMQUJMRSIsCiAgICAg
ICJFVklERU5DRV9SRUpFQ1RFRCIsCiAgICAgICJFWEVDVVRJT05fU1VSRkFDRV9SRVFVSVJFRCIs
CiAgICAgICJQUk9URUNURURfREVDSVNJT05fUkVRVUlSRUQiCiAgICBdCiAgfSwKICAiY29udGlu
dWF0aW9uUGxhbiI6IHsKICAgICJzdGF0ZVJlZiI6ICJzdGF0ZS52ZXhyZWxheS5mZmJmYjQ3YmVl
ZGZiYTcyZDFiYmJkODAiLAogICAgImN1cnJlbnRMaWZlY3ljbGVTdGF0ZSI6ICJTT1VSQ0VfUkVB
RFkiLAogICAgImN1cnJlbnRHb2FsIjogIlByb3ZlIGV4YWN0IFBSIDc5NCBjYW5vbmljYWwgc3Rh
Z2VkIGFuZCBtb3VudGVkIE1hYyBjYW5kaWRhdGUuIiwKICAgICJyZW1haW5pbmdHb2FscyI6IFsK
ICAgICAgIkNvbnN1bWUgY2Fub25pY2FsIFJFVFVSTiB3aXRob3V0IGluZmVycmluZyBsaXZlZCBh
Y2NlcHRhbmNlLiIsCiAgICAgICJWZXJpZnkgZnVsbCBjdXJyZW50LWhlYWQgc291cmNlIENJIGFu
ZCBjdXJyZW50LW1haW4gY29tcG9zaXRpb24uIiwKICAgICAgIkZyZXNoIGFzc3VyYW5jZSBhbmQg
b3duZXIgaW50ZWdyYXRpb24gZGlzcG9zaXRpb247IGxpdmVkIHVwZGF0ZSBwYXRoIHJlbWFpbnMg
c2VwYXJhdGVseSBoZWxkLiIKICAgIF0sCiAgICAib25QYXNzIjogewogICAgICAibGlmZWN5Y2xl
U3RhdGUiOiAiQVNTVVJBTkNFX1BFTkRJTkciLAogICAgICAibmV4dEZ1bmN0aW9uIjogIkYxMy5S
VU5fRlJFU0hfQVNTVVJBTkNFIiwKICAgICAgIm5leHRPd25lciI6ICJPcGVyYXRpb25zIiwKICAg
ICAgIndoeVRoaXNJc05leHQiOiAiRXhhY3QgTWFjIHNvdXJjZS1vd25lciBhcnRpZmFjdCBwcm9v
ZiBpcyBhIHByZXJlcXVpc2l0ZSwgbm90IGxpdmVkIGFjY2VwdGFuY2Ugb3IgYXBwcm92YWwuIgog
ICAgfSwKICAgICJvbkZhaWx1cmUiOiB7CiAgICAgICJsaWZlY3ljbGVTdGF0ZSI6ICJCTE9DS0VE
IiwKICAgICAgIm5leHRGdW5jdGlvbiI6ICJGMTEuQ0xBU1NJRllfRURHRV9DQUdFIiwKICAgICAg
Im5leHRPd25lciI6ICJPcGVyYXRpb25zIiwKICAgICAgIndoeVRoaXNJc05leHQiOiAiVGhlIGJv
dW5kZWQgcmVjaXBlIHN0b3BwZWQ7IGNsYXNzaWZ5IHRoZSBleGFjdCBmaXJzdCBmYWlsdXJlIHdp
dGhvdXQgd2lkZW5pbmcgc291cmNlIG9yIGxpZmVjeWNsZSBhdXRob3JpdHkuIgogICAgfSwKICAg
ICJvblVzZXJBY3Rpb25SZXF1aXJlZCI6IHsKICAgICAgImxpZmVjeWNsZVN0YXRlIjogIkFVVEhF
TlRJQ0FUSU9OX1JFUVVJUkVEIiwKICAgICAgIm5leHRGdW5jdGlvbiI6ICJGMDguRVhFQ1VURV9P
Ul9IQU5ET0ZGIiwKICAgICAgIm5leHRPd25lciI6ICJWaWN0b3IrT3BlcmF0aW9ucyIsCiAgICAg
ICJ3aHlUaGlzSXNOZXh0IjogIlRoZSBhY2NlcHRlZCByZWxheSByZXR1cm5lZCBvbmUgdHlwZWQg
aXJyZWR1Y2libGUgaG9zdCBhY3Rpb247IE9wZXJhdGlvbnMgbXVzdCByZS1ncm91bmQgYmVmb3Jl
IGFueSBjb21wYXRpYmxlIGNvbnRpbnVhdGlvbi4iCiAgICB9CiAgfSwKICAicmVzdWx0Ijogewog
ICAgImZpbGVuYW1lIjogIlJFVFVSTi1WRVhMSUZFLVBST0QtNzk0LU1BQy1TT1VSQ0UtUFJPT0Yu
emlwIgogIH0KfQpQSwECFAMUAAAIAAC5i5ZdiIi9p/ECAADxAgAAFQAAAAAAAAAAAAAAAAAAAAAA
UEFDS0FHRS1NQU5JRkVTVC5qc29uUEsBAhQDFAAACAAAuYuWXbtzXEUMNAAADDQAABIAAAAAAAAA
AAAAAAAAJAMAAHRhc2subWFuaWZlc3QuanNvblBLBQYAAAAAAgACAIMAAABgNwAAAABQSwMECgAA
AAAAuouWXQAAAAAAAAAAAAAAAAoAAABhdXRob3JpdHkvUEsDBBQAAAAIALqLll3lUON55gAAAMIB
AAAVAAAAYXV0aG9yaXR5L2VmZmVjdC5qc29ufZDBTsMwDIbvfYoqZxo0aRKCGwdegElc0A5e6iwR
SVM5TlmFeHfcbBJjlbj6y/f/dr6atlVQ2CXyPO+MwwivaNVTqyY8MWFEjdai4Y4JhgyGfRrup426
W8wszwf25rmPPmchF/fo2ZWDHksIWnKCt9iNlHr98Lg9m1dpF+dqsnJ0BNPlVMjUWbKrkDekpV+C
NhVBCOkT+5e6uzRkIe8CBJ3vWToIA8waT2gKoxK6r67D8J8oFkJGue4QfHZ1lV8K46j9kFkWuCEu
yWfGwiBdf0lEOt7OJIfStHoJ9NERQj/XdZvv5gdQSwECHgMUAAAACAC6i5ZdO4ShrCoGAAAnEQAA
EgAAAAAAAAABAAAApIEAAAAAdGFzay1tYW5pZmVzdC5qc29uUEsBAh4DCgAAAAAAuouWXQAAAAAA
AAAAAAAAAAcAAAAAAAAAAAAQAO1BWgYAAGlucHV0cy9QSwECHgMUAAAACAC6i5Zd7jqiKAkBAAAL
AgAAHAAAAAAAAAABAAAApIF/BgAAaW5wdXRzL3ZleHJlbGF5LWJpbmRpbmcuanNvblBLAQIeAwoA
AAAAALqLll0AAAAAAAAAAAAAAAAIAAAAAAAAAAAAEADtQcIHAABwYXlsb2FkL1BLAQIeAwoAAAAA
ALqLll0fuUyf+TcAAPk3AAAaAAAAAAAAAAAAAACkgegHAABwYXlsb2FkL2lubmVyLXZleHJlbGF5
LnppcFBLAQIeAwoAAAAAALqLll0AAAAAAAAAAAAAAAAKAAAAAAAAAAAAEADtQRlAAABhdXRob3Jp
dHkvUEsBAh4DFAAAAAgAuouWXeVQ43nmAAAAwgEAABUAAAAAAAAAAQAAAKSBQUAAAGF1dGhvcml0
eS9lZmZlY3QuanNvblBLBQYAAAAABwAHALgBAABaQQAAAAA=
VEX_RELAY_OUTER_ZIP_BASE64
  check_exact_package "$STAGING" || {
    printf '%s\n' 'VexRelay: reconstructed ZIP digest mismatch; nothing executed.' >&2
    exit 1
  }
  # Atomic no-overwrite placement, within Downloads.
  /bin/ln "$STAGING" "$PACKAGE"
  /bin/rm -f -- "$STAGING"
  trap - EXIT
fi
check_exact_package "$PACKAGE" || exit 1
printf 'VexRelay: exact A003 package ready: %s\n' "$PACKAGE"
# Begin source-managed bootstrap rendered by the accepted SDK source.
/bin/bash -c 'set -euo pipefail
EXPECTED='\''fd603c1ea2565acc7a00af3a929ce9b2378c05b5bd171131e35cf016a753a9ce'\''
SDK_HEAD='\''140f64ae9085eb56832c212c1790cfa31c2eab0a'\''
SDK_TREE='\''1a612ce4e00e4fc09585ab05d6cab0adf2889f44'\''
REPOSITORY='\''vgong24/Vextreme-SDK'\''
BASH_CANDIDATES=('\''/bin/bash'\'')
GIT_CANDIDATES=('\''/usr/bin/git'\'')
GH_CANDIDATES=('\''/opt/homebrew/bin/gh'\'' '\''/usr/local/bin/gh'\'')
NODE_CANDIDATES=('\''/opt/homebrew/bin/node'\'' '\''/usr/local/bin/node'\'' '\''/usr/bin/node'\'')
SHASUM_CANDIDATES=('\''/usr/bin/shasum'\'')
CUT_CANDIDATES=('\''/usr/bin/cut'\'')
MKTEMP_CANDIDATES=('\''/usr/bin/mktemp'\'')
DIRNAME_CANDIDATES=('\''/usr/bin/dirname'\'')
RM_CANDIDATES=('\''/bin/rm'\'' '\''/usr/bin/rm'\'')
resolve_exec() {
  local candidate
  for candidate in "$@"; do
    if [ -x "$candidate" ] && [ -f "$candidate" ]; then
      printf "%s" "$candidate"
      return 0
    fi
  done
  return 1
}
BASH_BIN="$(resolve_exec "${BASH_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified Bash unavailable." >&2; exit 10; }
GIT_BIN="$(resolve_exec "${GIT_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified Git unavailable." >&2; exit 11; }
GH_BIN="$(resolve_exec "${GH_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified GitHub CLI unavailable." >&2; exit 12; }
NODE_BIN="$(resolve_exec "${NODE_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified Node unavailable." >&2; exit 13; }
SHASUM_BIN="$(resolve_exec "${SHASUM_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified shasum unavailable." >&2; exit 14; }
CUT_BIN="$(resolve_exec "${CUT_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified cut unavailable." >&2; exit 15; }
MKTEMP_BIN="$(resolve_exec "${MKTEMP_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified mktemp unavailable." >&2; exit 16; }
DIRNAME_BIN="$(resolve_exec "${DIRNAME_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified dirname unavailable." >&2; exit 17; }
RM_BIN="$(resolve_exec "${RM_CANDIDATES[@]}")" || { printf "%s\n" "VexLocalBridge: qualified rm unavailable." >&2; exit 18; }
printf "%s\n" "VexLocalBridge: locating exact package bytes..."
PACKAGE=""
shopt -s nullglob
for candidate in "$HOME"/Downloads/*.zip; do
  [ -f "$candidate" ] || continue
  [ ! -L "$candidate" ] || continue
  observed="$("$SHASUM_BIN" -a 256 "$candidate" | "$CUT_BIN" -d " " -f 1)"
  if [ "$observed" = "$EXPECTED" ]; then
    PACKAGE="$candidate"
    break
  fi
done
[ -n "$PACKAGE" ] || { printf "%s\n" "VexLocalBridge: exact package bytes not found in Downloads." >&2; exit 20; }
PACKAGE_PARENT="$("$DIRNAME_BIN" "$PACKAGE")"
PACKAGE_PARENT="$(cd "$PACKAGE_PARENT" && pwd -P)"
printf "VexLocalBridge: selected package %s\n" "$PACKAGE"
"$GH_BIN" auth status --hostname github.com >/dev/null 2>&1 || { printf "%s\n" "VexLocalBridge: GitHub authentication unavailable." >&2; exit 21; }
BOOT_ROOT="$("$MKTEMP_BIN" -d "$PACKAGE_PARENT/.vlb-sdk-${EXPECTED:0:16}.XXXXXX")"
[ -n "$BOOT_ROOT" ] && [ -d "$BOOT_ROOT" ] || { printf "%s\n" "VexLocalBridge: bootstrap root unavailable." >&2; exit 22; }
case "$BOOT_ROOT" in
  "$PACKAGE_PARENT"/.vlb-sdk-*) ;;
  *) printf "%s\n" "VexLocalBridge: bootstrap root escaped package parent." >&2; exit 22 ;;
esac
cleanup() {
  case "$BOOT_ROOT" in
    "$PACKAGE_PARENT"/.vlb-sdk-*) "$RM_BIN" -rf -- "$BOOT_ROOT" ;;
    *) return 1 ;;
  esac
}
trap cleanup EXIT HUP INT TERM
SOURCE_ROOT="$BOOT_ROOT/Vextreme-SDK"
"$GH_BIN" repo clone "$REPOSITORY" "$SOURCE_ROOT" -- --no-checkout >/dev/null
"$GIT_BIN" -C "$SOURCE_ROOT" checkout --detach "$SDK_HEAD" >/dev/null
OBSERVED_HEAD="$("$GIT_BIN" -C "$SOURCE_ROOT" rev-parse HEAD)"
OBSERVED_TREE="$("$GIT_BIN" -C "$SOURCE_ROOT" rev-parse "HEAD^{tree}")"
[ "$OBSERVED_HEAD" = "$SDK_HEAD" ] || { printf "%s\n" "VexLocalBridge: acquired SDK head mismatch." >&2; exit 23; }
[ "$OBSERVED_TREE" = "$SDK_TREE" ] || { printf "%s\n" "VexLocalBridge: acquired SDK tree mismatch." >&2; exit 24; }
SOURCE_STATUS="$("$GIT_BIN" -C "$SOURCE_ROOT" status --porcelain=v1 -uall)"
[ -z "$SOURCE_STATUS" ] || { printf "%s\n" "VexLocalBridge: acquired SDK source is dirty." >&2; exit 25; }
REQUIRED_MEMBERS=('\''docs/private-continuity/vexrelay/current-contract.json'\'' '\''docs/private-continuity/vexrelay/source-inventory.json'\'' '\''lib/vexlocalbridge/cli.js'\'' '\''lib/vexlocalbridge/pre-admission-carriage.js'\'' '\''lib/vexlocalbridge/runner-core.js'\'' '\''lib/vexlocalbridge/mac-runner.js'\'' '\''lib/vexlocalbridge/vexrelay-task-archive.js'\'' '\''lib/vexlocalbridge/templates/RUN-VEX-TASK.command'\'')
for member in "${REQUIRED_MEMBERS[@]}"; do
  [ -f "$SOURCE_ROOT/$member" ] || { printf "VexLocalBridge: required source member missing: %s\n" "$member" >&2; exit 26; }
done
"$NODE_BIN" -e '\''const fs=require('\''\'\'''\''node:fs'\''\'\'''\'');const p=process.argv[1];const x=JSON.parse(fs.readFileSync(p,'\''\'\'''\''utf8'\''\'\'''\''));if(x.contractRef!=="source.vexrelay.current-contract/v1")process.exit(27);'\'' "$SOURCE_ROOT/docs/private-continuity/vexrelay/current-contract.json"
BEFORE_DIGEST="$EXPECTED"
set +e
VEX_EXPECTED_PACKAGE_SHA256="$EXPECTED" "$BASH_BIN" "$SOURCE_ROOT/lib/vexlocalbridge/templates/RUN-VEX-TASK.command" "$PACKAGE"
LAUNCH_STATUS=$?
set -e
AFTER_DIGEST="$("$SHASUM_BIN" -a 256 "$PACKAGE" | "$CUT_BIN" -d " " -f 1)"
[ "$AFTER_DIGEST" = "$BEFORE_DIGEST" ] || { printf "%s\n" "VexLocalBridge: package bytes changed during execution." >&2; exit 28; }
exit "$LAUNCH_STATUS"'
