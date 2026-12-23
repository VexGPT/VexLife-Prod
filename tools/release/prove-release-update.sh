#!/bin/bash
# Read-only, executor-neutral release-relationship proof. Never forms/publishes a release.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd -P)"
cd "$ROOT"
case "${1:-all}" in
  all|jvm)
    if [ "${1:-all}" = all ]; then
      export VEXLIFE_RELEASE_UI_WITNESS=1
      export VEXLIFE_TEST_PRODUCT_SOURCE="$(git rev-parse HEAD)"
    fi
    ./gradlew --no-daemon '-Dorg.gradle.jvmargs=-Xmx4g' '-Dkotlin.daemon.jvm.options=-Xmx4g' \
      jvmTest --tests 'vexlife.release.*' --tests 'vexlife.site.*' \
      --tests 'vexlife.web.VexLifeReleaseAlertsCarrierTest' \
      --tests 'vexlife.web.VexLifeWebP1RuntimeArtifactsTest' \
      --tests 'vexlife.service.VexLifeProdLocalServiceTest.recordedReleaseArrivalRealWorkspaceBrowserWitness' checkVexLifeStrings
    ;;
  browser) ;;
  *) echo "usage: bash tools/release/prove-release-update.sh [all|jvm|browser]" >&2; exit 1 ;;
esac
if [ "${1:-all}" != jvm ]; then
  node tools/release/prove-release-download-route.mjs
  PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tools/release -p 'test_release_publication.py'
fi
