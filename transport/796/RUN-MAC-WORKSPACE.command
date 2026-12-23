#!/bin/bash
# Transport-only exact test-only workspace proof. DO NOT MERGE.
set -euo pipefail
umask 077
preflight_fail() {
  printf 'VexRelay preflight: %s\nNo task executed; report this prerequisite to the assistant.\n' "$1" >&2
  exit 78
}
[ "$(uname -s)" = Darwin ] && [ "$(uname -m)" = arm64 ] ||
  preflight_fail 'The Product workspace proof requires native Apple silicon macOS.'
# Gradle owns its build toolchain. Use available launcher Java; no mandatory JAVA_HOME
# and no second JDK21 provisioning policy. Prefer an already installed Homebrew JDK if present.
for candidate in /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home "${JAVA_HOME:-}"; do
  if [ -n "$candidate" ] && [ -x "$candidate/bin/java" ] && "$candidate/bin/java" -version >/dev/null 2>&1; then
    export PATH="$candidate/bin:$PATH"
    break
  fi
done
java -version >/dev/null 2>&1 || preflight_fail 'No usable Gradle launcher Java on PATH.'
export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
command -v node >/dev/null 2>&1 || preflight_fail "Node is unavailable."
command -v python3 >/dev/null 2>&1 || preflight_fail "Python 3 is unavailable."
if [ ! -x "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" ] && [ ! -x "/Applications/Chromium.app/Contents/MacOS/Chromium" ] && [ ! -x "/Applications/Brave Browser.app/Contents/MacOS/Brave Browser" ]; then
  preflight_fail "No supported browser found in Applications."
fi
printf "%s\n" "VexRelay preflight PASS: native Mac, Java, Node, Python and browser."
EXPECTED='754d642c2e811e7a8540021eb1c82a62b830c3a887db358b00c6d4b7888fb7b6'
PACKAGE_NAME='Vex-VEXLIFE-PROD-796-MAC-WORKSPACE-PROOF--sha256-754d642c2e811e7a8540021eb1c82a62b830c3a887db358b00c6d4b7888fb7b6.zip'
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
  STAGING="$(/usr/bin/mktemp "$DOWNLOADS/.vex-relay-796.XXXXXX")"
  trap '/bin/rm -f -- "$STAGING"' EXIT
  /usr/bin/base64 -D > "$STAGING" <<'VEX_RELAY_OUTER_ZIP_BASE64'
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
AgAAFQAAAFBBQ0tBR0UtTUFOSUZFU1QuanNvbnsKICAic2NoZW1hVmVyc2lvbiI6ICJ2ZXgucmVs
YXkuaW5wdXQtcGFja2FnZS92MiIsCiAgImNvbnRpbnVpdHkiOiAiW1ZYRyBSZWFsRm9yZXZlcl0i
LAogICJ0YXNrUmVmIjogInRhc2sudmV4bGlmZS1wcm9kLjc5Ni5tYWMtd29ya3NwYWNlLXByb29m
LmlubmVyIiwKICAiYXR0ZW1wdFJlZiI6ICJhdHRlbXB0LnZleGxpZmUtcHJvZC43OTYubWFjLXdv
cmtzcGFjZS1wcm9vZi5iMzFmZjUzYi1jYTA2LTQzMTYtYWM0NC0wNGQ4MjVlNDAxYzYuaW5uZXIi
LAogICJwYWNrYWdlUmVmIjogInBhY2thZ2UudmV4bGlmZS1wcm9kLjc5Ni5tYWMtd29ya3NwYWNl
LXByb29mLmIzMWZmNTNiLWNhMDYtNDMxNi1hYzQ0LTA0ZDgyNWU0MDFjNi5pbm5lciIsCiAgIm1h
bmlmZXN0RGlnZXN0IjogIjBmYmEyMjU1ZDk5NWU3ZjQ5OTFkYWMzZjBlM2YyNzdkYTAxZjliNjQz
ZDFiOWFmNzk1YzZhYjE4MzQ1ZDFmYzYiLAogICJtZW1iZXJDb3VudEV4Y2x1ZGluZ1BhY2thZ2VN
YW5pZmVzdCI6IDEsCiAgImNvbnRlbnRTZXREaWdlc3QiOiAiODhhMzdkYjI4ZmQ5YjUyMzU3ZDhk
YzBlNTdjYTU5NThhZTM3N2NkNzI0OWI1MzJkMDA4ZGFmMzAwMzViOTZjMiIsCiAgIm1lbWJlcnMi
OiBbCiAgICB7CiAgICAgICJwYXRoIjogInRhc2subWFuaWZlc3QuanNvbiIsCiAgICAgICJzaGEy
NTYiOiAiYTQ4YzgwYzNhNjNiNWZmZTM2Y2U2ZTY5YmFmYmI1ZTJmMjAzYzMxNDI1MWI0NzRmMWIx
NjAzNzY2MGFiZmQyMCIsCiAgICAgICJieXRlcyI6IDExMDI5CiAgICB9CiAgXQp9ClBLAwQUAAAI
AADCmJZd2L0aQhUrAAAVKwAAEgAAAHRhc2subWFuaWZlc3QuanNvbnsKICAic2NoZW1hVmVyc2lv
biI6ICJ2ZXgucmVsYXkudGFzay92MiIsCiAgImNvbnRpbnVpdHkiOiAiW1ZYRyBSZWFsRm9yZXZl
cl0iLAogICJ0YXNrUmVmIjogInRhc2sudmV4bGlmZS1wcm9kLjc5Ni5tYWMtd29ya3NwYWNlLXBy
b29mLmlubmVyIiwKICAiYXR0ZW1wdFJlZiI6ICJhdHRlbXB0LnZleGxpZmUtcHJvZC43OTYubWFj
LXdvcmtzcGFjZS1wcm9vZi5iMzFmZjUzYi1jYTA2LTQzMTYtYWM0NC0wNGQ4MjVlNDAxYzYuaW5u
ZXIiLAogICJyZXF1ZXN0UmVmIjogInJlcXVlc3QudmV4bGlmZS1wcm9kLjc5Ni5tYWMtd29ya3Nw
YWNlLXByb29mLmIzMWZmNTNiLWNhMDYtNDMxNi1hYzQ0LTA0ZDgyNWU0MDFjNi5pbm5lciIsCiAg
ImNvcnJlbGF0aW9uUmVmIjogImNvcnJlbGF0aW9uLnZleGxpZmUtcHJvZC43OTYubWFjLXdvcmtz
cGFjZS1wcm9vZi5iMzFmZjUzYi1jYTA2LTQzMTYtYWM0NC0wNGQ4MjVlNDAxYzYuaW5uZXIiLAog
ICJwYWNrYWdlUmVmIjogInBhY2thZ2UudmV4bGlmZS1wcm9kLjc5Ni5tYWMtd29ya3NwYWNlLXBy
b29mLmIzMWZmNTNiLWNhMDYtNDMxNi1hYzQ0LTA0ZDgyNWU0MDFjNi5pbm5lciIsCiAgIm9yaWdp
bmFsIjogewogICAgIm9yaWdpbmFsSW50ZW50IjogIlJlc3RvcmUgYWN0dWFsIFN0YWJsZSAxLjAu
MiB0byAxLjAuMyByZWxlYXNlIG5vdGlmaWNhdGlvbiBhbmQgcHJlc2VydmUgZXhhY3QgY2hhbm5l
bC9kb3dubG9hZCBpbnRlZ3JpdHkuIiwKICAgICJvcmlnaW5hbEdvYWwiOiAiUHJvdmUgdGhlIHZp
c2libGUgcmVsZWFzZSBhcnJpdmFsIGFuZCBWaWV3IGluIHRoZSBleGlzdGluZyBQcm9kdWN0IHRl
c3Qgc2VydmljZSBvbiBhbiBlbGlnaWJsZSBNYWMsIHVzaW5nIHJlY29yZGVkIFN0YWJsZSB3aXJl
IGFuZCBzY3JhdGNoIEhvbWU7IG5vIGFjdHVhbCBpbnN0YWxsYXRpb24gb3IgcHVibGljYXRpb24u
IiwKICAgICJ1c2VyUHJvdGVjdGVkSW50ZW50IjogIk5vIHB1YmxpY2F0aW9uLCBpbnN0YWxsYXRp
b24sIHBlcnNvbmFsIEhvbWUgbXV0YXRpb24sIGFwcHJvdmFsLCBSRUFEWSBvciBtZXJnZS4gU3lu
dGhldGljIHNjcmF0Y2ggZml4dHVyZSBvbmx5OyBwcmVzZXJ2ZSByZWFsIEhvbWUgYW5kIGV4aXN0
aW5nIHJlbGVhc2VzOyBubyBwdWJsaWMgZWZmZWN0LiIsCiAgICAic291cmNlUmVmcyI6IFsKICAg
ICAgImdpdGh1Yi5wdWxsLnZleGxpZmUtcHJvZC43OTYiLAogICAgICAic291cmNlLnZleGxpZmUt
cHJvZC5kb2NzLnJlbGVhc2UuUkVMRUFTRVMiLAogICAgICAic291cmNlLnZleGxpZmUtcHJvZC50
b29scy5yZWxlYXNlLnByb3ZlLXJlbGVhc2UtdXBkYXRlIgogICAgXQogIH0sCiAgImxhbmUiOiB7
CiAgICAiZW50cnlDbGFzcyI6ICJGT1VOREFUSU9OX0RFTFRBIiwKICAgICJzY29wZU1vZGUiOiAi
U1RBR0VfQk9VTkRFRCIsCiAgICAibGFuZVJlZiI6ICJsYW5lLnZleGxpZmUtcHJvZC43OTYiLAog
ICAgInBhcmVudFJvb3RSZWYiOiAiZ2l0aHViLnB1bGwudmV4bGlmZS1wcm9kLjc5NiIsCiAgICAi
d29ya1JlZiI6ICJnaXRodWIucHVsbC52ZXhsaWZlLXByb2QuNzk2IiwKICAgICJjbGFpbVJlZiI6
ICJjbGFpbS52ZXhsaWZlLXByb2QuNzk2LnJlbGVhc2UtdXBkYXRlLWludGVncml0eSIsCiAgICAi
cmV0dXJuUm91dGVSZWYiOiAiZ2l0aHViLnB1bGwudmV4bGlmZS1wcm9kLjc5NiIsCiAgICAib3du
ZXJSZWYiOiAib3duZXIudmV4bGlmZS1wcm9kLnJlbGVhc2UiLAogICAgInJvb3RIdWJSZWYiOiAi
Z2l0aHViLnJlcG9zaXRvcnkudmV4bGlmZS1wcm9kIgogIH0sCiAgInJvbGUiOiB7CiAgICAiYWN0
aXZlUm9sZSI6ICJDT0RFUiIsCiAgICAicm9sZVJlZiI6ICJyb2xlLmNvZGVyLnZleGxpZmUtcHJv
ZC43OTYiLAogICAgImluc3RhbmNlUmVmIjogImluc3RhbmNlLmNoYXRncHQudmV4bGlmZS1wcm9k
Ljc5Ni5iMzFmZjUzYi1jYTA2LTQzMTYtYWM0NC0wNGQ4MjVlNDAxYzYiLAogICAgIm9jY3VwYW5j
eVJlZiI6ICJvY2N1cGFuY3kuY2hhdGdwdC52ZXhsaWZlLXByb2QuNzk2LmIzMWZmNTNiLWNhMDYt
NDMxNi1hYzQ0LTA0ZDgyNWU0MDFjNiIsCiAgICAicHJvdmlkZXJCaW5kaW5nUmVmIjogInByb3Zp
ZGVyLmNoYXRncHQuZ2l0aHViIiwKICAgICJ0aHJlYWRSZWYiOiAidGhyZWFkLnZleGxpZmUtcHJv
ZC43OTYiLAogICAgImF1dGhvcml0eUVudmVsb3BlUmVmIjogInRyYW5zYWN0aW9uLnZleGxpZmUt
cHJvZC43OTYubWFjLXdvcmtzcGFjZS1wcm9vZiIKICB9LAogICJjYXBhYmlsaXRpZXMiOiB7CiAg
ICAicGxhdGZvcm1HaXRIdWJSZWFkIjogIkFWQUlMQUJMRSIsCiAgICAicGxhdGZvcm1HaXRIdWJX
cml0ZSI6ICJVTkFWQUlMQUJMRSIKICB9LAogICJleGVjdXRpb24iOiB7CiAgICAiaG9zdFByb2Zp
bGUiOiAibWFjb3MtdmljdG9yIiwKICAgICJleGVjdXRpb25TdXJmYWNlIjogIk1BQ19aSVBfUlVO
X0NPTU1BTkQiLAogICAgInNpbmdsZVVzZU5vbmNlIjogImIzMWZmNTNiLWNhMDYtNDMxNi1hYzQ0
LTA0ZDgyNWU0MDFjNi5pbm5lciIsCiAgICAiZHVwbGljYXRlQXR0ZW1wdE1hcmtlciI6ICJtYXJr
ZXIudmV4bGlmZS1wcm9kLjc5Ni5iMzFmZjUzYi1jYTA2LTQzMTYtYWM0NC0wNGQ4MjVlNDAxYzYi
LAogICAgImR1cGxpY2F0ZVByb3RlY3Rpb25Nb2RlIjogIk9VVEVSX1JFTEFZX0JPVU5EIiwKICAg
ICJmb3JtZWRBdCI6ICIyMDI2LTEyLTIzVDAzOjA2OjA0LjYwNloiLAogICAgImV4cGlyZXNBdE9y
TnVsbCI6ICIyMDI2LTEyLTI0VDAzOjA2OjA0LjYwNloiCiAgfSwKICAid29ya3NwYWNlIjogewog
ICAgIm1vZGUiOiAiUlVOX1JPT1QiLAogICAgInByb2plY3RSZWYiOiAicHJvamVjdC52ZXhsaWZl
LXByb2QuNzk2Lm1hYy13b3Jrc3BhY2UtcHJvb2YiLAogICAgInByb2plY3RQYXRoIjogInJlbGVh
c2Utd29ya3NwYWNlLXByb29mIiwKICAgICJjcmVhdGVSb290IjogdHJ1ZSwKICAgICJjcmVhdGVQ
cm9qZWN0UGF0aCI6IHRydWUKICB9LAogICJyZXBvc2l0b3JpZXMiOiBbCiAgICB7CiAgICAgICJy
ZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAibW9kZSI6ICJDTE9ORV9JTl9XT1JLU1BB
Q0UiLAogICAgICAibmFtZVdpdGhPd25lciI6ICJWZXhHUFQvVmV4TGlmZS1Qcm9kIiwKICAgICAg
ImxvY2FsUGF0aCI6ICJyZXBvIiwKICAgICAgInJlbW90ZSI6ICJvcmlnaW4iLAogICAgICAiYmFz
ZUJyYW5jaCI6ICJtYWluIiwKICAgICAgImFjY2VwdGVkQmFzZSI6ICJjOGQ3ZmE3MjdkYzJlNmU4
NDY5N2E2MjYyMjAxOWNjZWY3YTFjMjE1IiwKICAgICAgImV4cGVjdGVkSGVhZCI6ICI3NDZmZDZi
MTE5YTYwN2I4MTc5ZTBkN2E1NmRmMzc2ZDY0ZjY4ODk3IiwKICAgICAgImJyYW5jaCI6ICJwcm9v
Zi83OTQtcmVsZWFzZS13b3Jrc3BhY2UtZml4dHVyZSIsCiAgICAgICJleHBlY3RlZFJlbW90ZVVy
bCI6ICJodHRwczovL2dpdGh1Yi5jb20vVmV4R1BUL1ZleExpZmUtUHJvZC5naXQiLAogICAgICAi
Y2xvbmVVcmwiOiAiaHR0cHM6Ly9naXRodWIuY29tL1ZleEdQVC9WZXhMaWZlLVByb2QuZ2l0IiwK
ICAgICAgImNsb25lVHJhbnNwb3J0IjogIkdJVCIsCiAgICAgICJjaGVja291dFJlZiI6ICI3NDZm
ZDZiMTE5YTYwN2I4MTc5ZTBkN2E1NmRmMzc2ZDY0ZjY4ODk3IgogICAgfQogIF0sCiAgImF1dGhv
cml0eSI6IHsKICAgICJhdXRob3JpdHlSZWYiOiAidHJhbnNhY3Rpb24udmV4bGlmZS1wcm9kLjc5
Ni5tYWMtd29ya3NwYWNlLXByb29mIiwKICAgICJhdXRob3JpdHlNb2RlIjogIkVYQUNUX1NUQUdF
X0VGRkVDVFMiLAogICAgImdyYW50ZWRFZmZlY3RzIjogWwogICAgICAiUkVBRF9SRVBPU0lUT1JZ
IiwKICAgICAgIkNIRUNLX1NUQVRFIiwKICAgICAgIlJVTl9MT0NBTF9DT01NQU5EIiwKICAgICAg
IlFVRVJZX1BST1ZJREVSIiwKICAgICAgIkZPUk1fUkVTVUxUIgogICAgXSwKICAgICJjb25kaXRp
b25hbEVmZmVjdHMiOiBbXSwKICAgICJjb25zdW1lZEVmZmVjdHMiOiBbXSwKICAgICJyZW1haW5p
bmdFZmZlY3RzIjogWwogICAgICAiUkVBRF9SRVBPU0lUT1JZIiwKICAgICAgIkNIRUNLX1NUQVRF
IiwKICAgICAgIlJVTl9MT0NBTF9DT01NQU5EIiwKICAgICAgIlFVRVJZX1BST1ZJREVSIiwKICAg
ICAgIkZPUk1fUkVTVUxUIgogICAgXSwKICAgICJoZWxkRWZmZWN0cyI6IFsKICAgICAgIkFQUFJP
VkVfRVhBQ1RfSEVBRCIsCiAgICAgICJNQVJLX1JFQURZIiwKICAgICAgIk9SRElOQVJZX01FUkdF
IgogICAgXSwKICAgICJyZXBvc2l0b3J5TWVtYnJhbmVzIjogWwogICAgICB7CiAgICAgICAgInJl
cG9zaXRvcnlSZWYiOiAicHJpbWFyeSIsCiAgICAgICAgImFsbG93ZWRQYXRocyI6IFsKICAgICAg
ICAgICJzcmMvanZtVGVzdC9rb3RsaW4vdmV4bGlmZS9zZXJ2aWNlL1ZleExpZmVQcm9kTG9jYWxT
ZXJ2aWNlVGVzdC5rdCIsCiAgICAgICAgICAidG9vbHMvam91cm5leS13YWxrZXIvd2Fsa3MvcmVs
ZWFzZS1hbGVydC1maXh0dXJlLm1qcyIsCiAgICAgICAgICAidG9vbHMvcmVsZWFzZS9wcm92ZS1y
ZWxlYXNlLXVwZGF0ZS5zaCIKICAgICAgICBdCiAgICAgIH0KICAgIF0sCiAgICAiYWxsb3dlZEV4
ZWN1dGFibGVzIjogWwogICAgICAiZ2l0IiwKICAgICAgImJhc2giLAogICAgICAiY2F0IiwKICAg
ICAgInNoYXN1bSIKICAgIF0sCiAgICAiYWxsb3dlZEVudmlyb25tZW50IjogW10sCiAgICAicmVt
b3RlT2JzZXJ2YXRpb25Pd25lciI6ICJMb2NhbFJlbGF5IiwKICAgICJhbGxvd011dGF0aW9uTG9v
cCI6IGZhbHNlLAogICAgInN0b3BDb25kaXRpb25zIjogWwogICAgICAiU1RPUF9PTl9VTktOT1dO
IiwKICAgICAgIlNUT1BfT05fUEFUSF9FU0NBUEUiLAogICAgICAiU1RPUF9PTl9BVVRIX0JMT0NL
IiwKICAgICAgIlNUT1BfT05fVEVTVF9GQUlMVVJFIgogICAgXQogIH0sCiAgInNvdXJjZSI6IHsK
ICAgICJzb3VyY2VTZXRSZWYiOiAic291cmNlLXNldC52ZXhsaWZlLXByb2QuNzk2LjY3ZTU2MTY1
NTk1N2VhODljY2NhMDEwYjcxN2FiODFlZTI2MmU4YTIiLAogICAgInNvdXJjZVZlcnNpb25SZWYi
OiAic291cmNlLXZlcnNpb24udmV4bGlmZS1wcm9kLjc5Ni43NDZmZDZiMTE5YTYwN2I4MTc5ZTBk
N2E1NmRmMzc2ZDY0ZjY4ODk3IiwKICAgICJvdmVybGFwRXZpZGVuY2VSZWYiOiAib3ZlcmxhcC52
ZXhsaWZlLXByb2QuNzk2LmV4YWN0LWNhbmRpZGF0ZS1vbmx5IiwKICAgICJhY3RpdmVDb25mbGlj
dFN0YXRlIjogIk5PTkUiLAogICAgImNhbmRpZGF0ZVN0YXRlIjogIkVYQUNUIiwKICAgICJjYW5k
aWRhdGVIZWFkIjogIjc0NmZkNmIxMTlhNjA3YjgxNzllMGQ3YTU2ZGYzNzZkNjRmNjg4OTciLAog
ICAgImNhbmRpZGF0ZVRyZWUiOiAiNjdlNTYxNjU1OTU3ZWE4OWNjY2EwMTBiNzE3YWI4MWVlMjYy
ZThhMiIsCiAgICAiZXhwZWN0ZWRDaGFuZ2VkUGF0aHMiOiBbCiAgICAgIHsKICAgICAgICAicmVw
b3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwKICAgICAgICAicGF0aCI6ICJzcmMvanZtVGVzdC9rb3Rs
aW4vdmV4bGlmZS9zZXJ2aWNlL1ZleExpZmVQcm9kTG9jYWxTZXJ2aWNlVGVzdC5rdCIKICAgICAg
fSwKICAgICAgewogICAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnkiLAogICAgICAgICJw
YXRoIjogInRvb2xzL2pvdXJuZXktd2Fsa2VyL3dhbGtzL3JlbGVhc2UtYWxlcnQtZml4dHVyZS5t
anMiCiAgICAgIH0sCiAgICAgIHsKICAgICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwK
ICAgICAgICAicGF0aCI6ICJ0b29scy9yZWxlYXNlL3Byb3ZlLXJlbGVhc2UtdXBkYXRlLnNoIgog
ICAgICB9CiAgICBdLAogICAgImludGVudGlvbmFsbHlVbmNoYW5nZWRBdXRob3JpemVkUGF0aHMi
OiBbXQogIH0sCiAgInBvbGljeSI6IHsKICAgICJtYXhPdXRlclJldHVybkZpbGVzIjogMTAsCiAg
ICAibWF4U2VsZWN0ZWRTb3VyY2VFbnRyaWVzIjogMTAsCiAgICAibWF4U2VsZWN0ZWRTb3VyY2VC
eXRlcyI6IDI1MDAwMCwKICAgICJtYXhEaWZmQnl0ZXMiOiA1MDAwMDAwLAogICAgInJlcXVpcmVS
YWNlUHJlZmxpZ2h0QmVmb3JlTXV0YXRpb24iOiBmYWxzZSwKICAgICJyZXF1aXJlTG9jYWxWYWxp
ZGF0aW9uQmVmb3JlUHVibGlzaCI6IGZhbHNlLAogICAgInJlcXVpcmVJbnB1dFBhY2thZ2VNYW5p
ZmVzdCI6IHRydWUsCiAgICAic2lnbm9mZkNvbW1pdCI6IHRydWUsCiAgICAiZHJhZnRQdWxsUmVx
dWVzdCI6IHRydWUKICB9LAogICJvcGVyYXRpb25zIjogWwogICAgewogICAgICAicmVmIjogInJl
Y2lwZS5zb3VyY2Utb3duZXIucmVhZC1zdGF0ZSIsCiAgICAgICJvcCI6ICJSRUFEIiwKICAgICAg
ImFjdGlvbiI6ICJSRVBPU0lUT1JZX1NUQVRFIiwKICAgICAgInJlcG9zaXRvcnlSZWYiOiAicHJp
bWFyeSIKICAgIH0sCiAgICB7CiAgICAgICJyZWYiOiAicmVjaXBlLnNvdXJjZS1vd25lci5leHBl
Y3RlZC1oZWFkIiwKICAgICAgIm9wIjogIkNIRUNLIiwKICAgICAgImFjdGlvbiI6ICJFWFBFQ1RF
RF9IRUFEIiwKICAgICAgInJlcG9zaXRvcnlSZWYiOiAicHJpbWFyeSIsCiAgICAgICJleHBlY3Rl
ZCI6ICI3NDZmZDZiMTE5YTYwN2I4MTc5ZTBkN2E1NmRmMzc2ZDY0ZjY4ODk3IgogICAgfSwKICAg
IHsKICAgICAgInJlZiI6ICJyZWNpcGUuc291cmNlLW93bmVyLmV4cGVjdGVkLXRyZWUiLAogICAg
ICAib3AiOiAiQ0hFQ0siLAogICAgICAiYWN0aW9uIjogIkVYUEVDVEVEX1RSRUUiLAogICAgICAi
cmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwKICAgICAgImV4cGVjdGVkIjogIjY3ZTU2MTY1NTk1
N2VhODljY2NhMDEwYjcxN2FiODFlZTI2MmU4YTIiCiAgICB9LAogICAgewogICAgICAicmVmIjog
InJlY2lwZS5zb3VyY2Utb3duZXIucHJvb2YuMSIsCiAgICAgICJvcCI6ICJSVU4iLAogICAgICAi
YWN0aW9uIjogIkNPTU1BTkQiLAogICAgICAicmVwb3NpdG9yeVJlZiI6ICJwcmltYXJ5IiwKICAg
ICAgImNvbW1hbmQiOiAiYmFzaCIsCiAgICAgICJhcmdzIjogWwogICAgICAgICJ0b29scy9yZWxl
YXNlL3Byb3ZlLXJlbGVhc2UtdXBkYXRlLnNoIiwKICAgICAgICAiYWxsIgogICAgICBdLAogICAg
ICAicHJvb2ZDbGFzcyI6ICJURVNUIiwKICAgICAgIm11dGF0aW9uQ2xhc3MiOiAiTk9ORSIsCiAg
ICAgICJjYW5kaWRhdGVFdmlkZW5jZSI6IHRydWUsCiAgICAgICJhY2NlcHRlZEV4aXRDb2RlcyI6
IFsKICAgICAgICAwCiAgICAgIF0sCiAgICAgICJ0aW1lb3V0TXMiOiAxODAwMDAwCiAgICB9LAog
ICAgewogICAgICAicmVmIjogInJlY2lwZS5zb3VyY2Utb3duZXIucHJvb2YuMiIsCiAgICAgICJv
cCI6ICJSVU4iLAogICAgICAiYWN0aW9uIjogIkNPTU1BTkQiLAogICAgICAicmVwb3NpdG9yeVJl
ZiI6ICJwcmltYXJ5IiwKICAgICAgImNvbW1hbmQiOiAiY2F0IiwKICAgICAgImFyZ3MiOiBbCiAg
ICAgICAgImJ1aWxkL3JlbGVhc2UtdXBkYXRlLXdpdG5lc3Mvd29ya3NwYWNlL2Fycml2YWwvcmVz
dWx0Lmpzb24iLAogICAgICAgICJidWlsZC9yZWxlYXNlLXVwZGF0ZS13aXRuZXNzL3dvcmtzcGFj
ZS92aWV3ZWQvcmVzdWx0Lmpzb24iLAogICAgICAgICJidWlsZC9yZWxlYXNlLXVwZGF0ZS13aXRu
ZXNzL3dvcmtzcGFjZS9jdXJyZW50L3Jlc3VsdC5qc29uIgogICAgICBdLAogICAgICAicHJvb2ZD
bGFzcyI6ICJUT09MIiwKICAgICAgIm11dGF0aW9uQ2xhc3MiOiAiTk9ORSIsCiAgICAgICJjYW5k
aWRhdGVFdmlkZW5jZSI6IHRydWUsCiAgICAgICJhY2NlcHRlZEV4aXRDb2RlcyI6IFsKICAgICAg
ICAwCiAgICAgIF0sCiAgICAgICJ0aW1lb3V0TXMiOiAzMDAwMAogICAgfSwKICAgIHsKICAgICAg
InJlZiI6ICJyZWNpcGUuc291cmNlLW93bmVyLnByb29mLjMiLAogICAgICAib3AiOiAiUlVOIiwK
ICAgICAgImFjdGlvbiI6ICJDT01NQU5EIiwKICAgICAgInJlcG9zaXRvcnlSZWYiOiAicHJpbWFy
eSIsCiAgICAgICJjb21tYW5kIjogInNoYXN1bSIsCiAgICAgICJhcmdzIjogWwogICAgICAgICIt
YSIsCiAgICAgICAgIjI1NiIsCiAgICAgICAgImJ1aWxkL3JlbGVhc2UtdXBkYXRlLXdpdG5lc3Mv
d29ya3NwYWNlL2Fycml2YWwvMDEtY3VycmVudC1iZWZvcmUtYXJyaXZhbC5wbmciLAogICAgICAg
ICJidWlsZC9yZWxlYXNlLXVwZGF0ZS13aXRuZXNzL3dvcmtzcGFjZS9hcnJpdmFsLzAyLXVucmVh
ZC1hdHRlbnRpb24ucG5nIiwKICAgICAgICAiYnVpbGQvcmVsZWFzZS11cGRhdGUtd2l0bmVzcy93
b3Jrc3BhY2UvYXJyaXZhbC8wMy12aXNpYmxlLWFsZXJ0LnBuZyIsCiAgICAgICAgImJ1aWxkL3Jl
bGVhc2UtdXBkYXRlLXdpdG5lc3Mvd29ya3NwYWNlL2Fycml2YWwvMDQtdmlldy1hY2tub3dsZWRn
ZWQucG5nIiwKICAgICAgICAiYnVpbGQvcmVsZWFzZS11cGRhdGUtd2l0bmVzcy93b3Jrc3BhY2Uv
dmlld2VkLzA1LXZpZXdlZC1hZnRlci1yZXN0YXJ0LnBuZyIsCiAgICAgICAgImJ1aWxkL3JlbGVh
c2UtdXBkYXRlLXdpdG5lc3Mvd29ya3NwYWNlL2N1cnJlbnQvMDYtYWxlcnQtZ29uZS1hZnRlci1p
ZGVudGl0eS10cmFuc2l0aW9uLnBuZyIKICAgICAgXSwKICAgICAgInByb29mQ2xhc3MiOiAiVE9P
TCIsCiAgICAgICJtdXRhdGlvbkNsYXNzIjogIk5PTkUiLAogICAgICAiY2FuZGlkYXRlRXZpZGVu
Y2UiOiB0cnVlLAogICAgICAiYWNjZXB0ZWRFeGl0Q29kZXMiOiBbCiAgICAgICAgMAogICAgICBd
LAogICAgICAidGltZW91dE1zIjogMzAwMDAKICAgIH0sCiAgICB7CiAgICAgICJyZWYiOiAicmVj
aXBlLnNvdXJjZS1vd25lci5yZXZpZXciLAogICAgICAib3AiOiAiUVVFUlkiLAogICAgICAiYWN0
aW9uIjogIlJFVklFV19TTkFQU0hPVCIsCiAgICAgICJyZXBvc2l0b3J5UmVmIjogInByaW1hcnki
LAogICAgICAiYmFzZSI6ICJjOGQ3ZmE3MjdkYzJlNmU4NDY5N2E2MjYyMjAxOWNjZWY3YTFjMjE1
IiwKICAgICAgImhlYWQiOiAiNzQ2ZmQ2YjExOWE2MDdiODE3OWUwZDdhNTZkZjM3NmQ2NGY2ODg5
NyIsCiAgICAgICJtYXhGaWxlcyI6IDEwCiAgICB9LAogICAgewogICAgICAicmVmIjogInJlY2lw
ZS5zb3VyY2Utb3duZXIucmVzcG9uZCIsCiAgICAgICJvcCI6ICJSRVNQT05EIiwKICAgICAgImFj
dGlvbiI6ICJDQU5PTklDQUxfUkVUVVJOIgogICAgfQogIF0sCiAgImNvbXBsZXRpb25Qb2xpY3ki
OiB7CiAgICAicHJvZ3Jlc3NNb2RlIjogIkVYQUNUX1NUQUdFX0dBVEUiLAogICAgImNvbXBsZXRp
b25UYXJnZXQiOiAiRVhBQ1RfTkFNRURfR0FURSIsCiAgICAic3RhZ2VHYXRlT3JOdWxsIjogIkVY
QUNUX0hFQURfU09VUkNFX09XTkVSX1BST09GIiwKICAgICJhdXRvbWF0aWNDb250aW51YXRpb24i
OiB0cnVlLAogICAgImh1bWFuUm91bmRUcmlwUG9saWN5IjogIklSUkVEVUNJQkxFX09OTFkiLAog
ICAgInN0b3BPbmx5T24iOiBbCiAgICAgICJURVJNSU5BTCIsCiAgICAgICJDQUdFIiwKICAgICAg
IlVTRVJfQUNUSU9OX1JFUVVJUkVEIiwKICAgICAgIkFVVEhPUklUWV9VTkFWQUlMQUJMRSIsCiAg
ICAgICJFVklERU5DRV9SRUpFQ1RFRCIsCiAgICAgICJFWEVDVVRJT05fU1VSRkFDRV9SRVFVSVJF
RCIsCiAgICAgICJQUk9URUNURURfREVDSVNJT05fUkVRVUlSRUQiCiAgICBdCiAgfSwKICAiY29u
dGludWF0aW9uUGxhbiI6IHsKICAgICJzdGF0ZVJlZiI6ICJzdGF0ZS52ZXhyZWxheS43OTYubWFj
LXdvcmtzcGFjZS1wcm9vZi1yZWFkeSIsCiAgICAiY3VycmVudExpZmVjeWNsZVN0YXRlIjogIlNP
VVJDRV9SRUFEWSIsCiAgICAiY3VycmVudEdvYWwiOiAiRXhlcmNpc2UgZXhhY3QgIzc5NiBwcm9v
Zi1vbmx5IHdvcmtzcGFjZSBvbiBhIHF1YWxpZmllZCBNYWM7IGFjdHVhbCBzb3VyY2UgaXMgbWVy
Z2VkICM3OTQgd2l0aCB0aHJlZSB0ZXN0LW9ubHkgcGF0aHMuIiwKICAgICJyZW1haW5pbmdHb2Fs
cyI6IFsKICAgICAgIkNvbnN1bWUgY2Fub25pY2FsIFJFVFVSTiwgdmVyaWZ5IGFjdHVhbCBicm93
c2VyIGNoZWNrcyBhbmQgQ29udmVyc2F0aW9uIGhlYWQgcHJlc2VydmF0aW9uLiIsCiAgICAgICJD
bG9zZSBwcm9vZi1vbmx5IFBSICM3OTYgd2l0aG91dCBtZXJnZSBvbmNlIGV2aWRlbmNlIGNvbnN1
bWVkLiIsCiAgICAgICJBY3R1YWwgaW5zdGFsbGVkIE1hYyByZXBsYWNlbWVudCBhbmQgYXV0aG9y
aXplZCBwdWJsaWMgcmVsZWFzZSByZW1haW4gc2VwYXJhdGUuIgogICAgXSwKICAgICJvblBhc3Mi
OiB7CiAgICAgICJsaWZlY3ljbGVTdGF0ZSI6ICJBU1NVUkFOQ0VfUEVORElORyIsCiAgICAgICJu
ZXh0RnVuY3Rpb24iOiAiRjEzLlJVTl9GUkVTSF9BU1NVUkFOQ0UiLAogICAgICAibmV4dE93bmVy
IjogIk9wZXJhdGlvbnMiLAogICAgICAid2h5VGhpc0lzTmV4dCI6ICJDb25zdW1lIHRoZSBpc29s
YXRlZCByZWFsIHdvcmtzcGFjZSBmaXh0dXJlIHByb29mOyBpdCBkb2VzIG5vdCBlc3RhYmxpc2gg
YWN0dWFsIGluc3RhbGxlZCBNYWMgcmVwbGFjZW1lbnQgb3IgcHVibGljIHJlbGVhc2UuIgogICAg
fSwKICAgICJvbkZhaWx1cmUiOiB7CiAgICAgICJsaWZlY3ljbGVTdGF0ZSI6ICJCTE9DS0VEIiwK
ICAgICAgIm5leHRGdW5jdGlvbiI6ICJGMTEuQ0xBU1NJRllfRURHRV9DQUdFIiwKICAgICAgIm5l
eHRPd25lciI6ICJPcGVyYXRpb25zIiwKICAgICAgIndoeVRoaXNJc05leHQiOiAiVGhlIGJvdW5k
ZWQgcmVjaXBlIHN0b3BwZWQ7IGNsYXNzaWZ5IHRoZSBleGFjdCBmaXJzdCBmYWlsdXJlIHdpdGhv
dXQgd2lkZW5pbmcgc291cmNlIG9yIGxpZmVjeWNsZSBhdXRob3JpdHkuIgogICAgfSwKICAgICJv
blVzZXJBY3Rpb25SZXF1aXJlZCI6IHsKICAgICAgImxpZmVjeWNsZVN0YXRlIjogIkFVVEhFTlRJ
Q0FUSU9OX1JFUVVJUkVEIiwKICAgICAgIm5leHRGdW5jdGlvbiI6ICJGMDguRVhFQ1VURV9PUl9I
QU5ET0ZGIiwKICAgICAgIm5leHRPd25lciI6ICJWaWN0b3IrT3BlcmF0aW9ucyIsCiAgICAgICJ3
aHlUaGlzSXNOZXh0IjogIlRoZSBhY2NlcHRlZCByZWxheSByZXR1cm5lZCBvbmUgdHlwZWQgaXJy
ZWR1Y2libGUgaG9zdCBhY3Rpb247IE9wZXJhdGlvbnMgbXVzdCByZS1ncm91bmQgYmVmb3JlIGFu
eSBjb21wYXRpYmxlIGNvbnRpbnVhdGlvbi4iCiAgICB9CiAgfSwKICAicmVzdWx0IjogewogICAg
ImZpbGVuYW1lIjogIlJFVFVSTi1WRVhMSUZFLVBST0QtNzk2LU1BQy1XT1JLU1BBQ0UtUFJPT0Yu
emlwIgogIH0KfQpQSwECFAMUAAAIAADCmJZdRFgnrvoCAAD6AgAAFQAAAAAAAAAAAAAAAAAAAAAA
UEFDS0FHRS1NQU5JRkVTVC5qc29uUEsBAhQDFAAACAAAwpiWXdi9GkIVKwAAFSsAABIAAAAAAAAA
AAAAAAAALQMAAHRhc2subWFuaWZlc3QuanNvblBLBQYAAAAAAgACAIMAAAByLgAAAABQSwMECgAA
AAAAwpiWXQAAAAAAAAAAAAAAAAoAAABhdXRob3JpdHkvUEsDBBQAAAAIAMKYll0nVat+6AAAAMUB
AAAVAAAAYXV0aG9yaXR5L2VmZmVjdC5qc29ufZDBTsMwDIbvfYqqZxq0CwhuHHgBJnFBHLzUWaIl
TeQ43SrEu+NmkxirxNVfvt+/89W0bQeFbSTH81ZbDPCGpntuuwlPTBhQoTGouWeCMYNmF8f7adPd
LWaW5yM7/TIEl7OQi7t3bMtOpeK9khzvDPaJ4qAenx7O5lXaxbmarBwVQPfHSIecQNdxNKucd6Sl
gmRtKgLv4xGH11pflmQhHwIEnU9a1hB6mBWeUBfGTuhndS36/0SxEDLKgTvvsq1VfimkpNyYWQrc
EBvlP0NhkF1/SUDa384kh+K0egl06AlhmGvd5rv5AVBLAQIeAxQAAAAIAMKYll0mDs6sEQUAAHAM
AAASAAAAAAAAAAEAAACkgQAAAAB0YXNrLW1hbmlmZXN0Lmpzb25QSwECHgMKAAAAAADCmJZdAAAA
AAAAAAAAAAAABwAAAAAAAAAAABAA7UFBBQAAaW5wdXRzL1BLAQIeAxQAAAAIAMKYll3aeRspCwEA
ABQCAAAcAAAAAAAAAAEAAACkgWYFAABpbnB1dHMvdmV4cmVsYXktYmluZGluZy5qc29uUEsBAh4D
CgAAAAAAwpiWXQAAAAAAAAAAAAAAAAgAAAAAAAAAAAAQAO1BqwYAAHBheWxvYWQvUEsBAh4DCgAA
AAAAwpiWXWu6O9ELLwAACy8AABoAAAAAAAAAAAAAAKSB0QYAAHBheWxvYWQvaW5uZXItdmV4cmVs
YXkuemlwUEsBAh4DCgAAAAAAwpiWXQAAAAAAAAAAAAAAAAoAAAAAAAAAAAAQAO1BFDYAAGF1dGhv
cml0eS9QSwECHgMUAAAACADCmJZdJ1WrfugAAADFAQAAFQAAAAAAAAABAAAApIE8NgAAYXV0aG9y
aXR5L2VmZmVjdC5qc29uUEsFBgAAAAAHAAcAuAEAAFc3AAAAAA==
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
printf 'VexRelay: exact workspace-proof package ready: %s\n' "$PACKAGE"
# Accepted SDK-rendered exact-source bootstrap.
/bin/bash -c 'set -euo pipefail
EXPECTED='\''754d642c2e811e7a8540021eb1c82a62b830c3a887db358b00c6d4b7888fb7b6'\''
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
