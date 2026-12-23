#!/bin/bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd -P)"
CHANNEL="${1:-}"
VERSION="${2:-}"
SOURCE_CUTOFF="${3:-}"
REPOSITORY="${VEXLIFE_REPOSITORY:-VexGPT/VexLife-Prod}"

command -v gh >/dev/null || { echo "GitHub CLI (gh) is required." >&2; exit 1; }
gh auth status -h github.com >/dev/null 2>&1 || {
  echo "GitHub CLI is not authenticated for github.com." >&2
  exit 1
}

[ "$(uname -s)" = "Darwin" ] || {
  echo "VexLife Mac release publication must run on macOS." >&2
  exit 1
}
case "$(uname -m)" in
  arm64|aarch64) ;;
  *) echo "VexLife Mac release publication requires Apple silicon." >&2; exit 1 ;;
esac

STATUS="$(git -C "$ROOT" status --porcelain=v1 --untracked-files=all)"
[ -z "$STATUS" ] || {
  echo "VexLife release publication requires a clean source checkout:" >&2
  printf '%s\n' "$STATUS" >&2
  exit 1
}

git -C "$ROOT" fetch --quiet origin main
SOURCE_SHA="$(git -C "$ROOT" rev-parse HEAD)"
REMOTE_MAIN="$(git -C "$ROOT" rev-parse refs/remotes/origin/main)"

if [ -n "$SOURCE_CUTOFF" ]; then
  [ "$CHANNEL" = "preview" ] || {
    echo "An explicit source cutoff is only admitted for Preview publication." >&2
    exit 1
  }
  [[ "$SOURCE_CUTOFF" =~ ^[0-9a-f]{40}$ ]] || {
    echo "Preview source cutoff must be one exact 40-character Git commit." >&2
    exit 1
  }
  [ "$SOURCE_SHA" = "$SOURCE_CUTOFF" ] || {
    echo "Preview source cutoff does not match the checked-out source." >&2
    echo "HEAD=$SOURCE_SHA" >&2
    echo "cutoff=$SOURCE_CUTOFF" >&2
    exit 1
  }
  git -C "$ROOT" merge-base --is-ancestor "$SOURCE_SHA" "$REMOTE_MAIN" || {
    echo "Preview source cutoff is not an ancestor of current origin/main." >&2
    echo "cutoff=$SOURCE_SHA" >&2
    echo "origin/main=$REMOTE_MAIN" >&2
    exit 1
  }
else
  [ "$SOURCE_SHA" = "$REMOTE_MAIN" ] || {
    echo "Public releases are cut from exact current origin/main." >&2
    echo "HEAD=$SOURCE_SHA" >&2
    echo "origin/main=$REMOTE_MAIN" >&2
    exit 1
  }
fi

case "$CHANNEL" in
  preview)
    [ -z "$VERSION" ] || {
      echo "Preview does not take a semantic version; leave version empty." >&2
      exit 1
    }
    APP_VERSION="0.0.0"
    ;;
  stable)
    [[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || {
      echo "Stable version must look like 0.1.0 (got '$VERSION')." >&2
      exit 1
    }
    if gh release view "v$VERSION" --repo "$REPOSITORY" >/dev/null 2>&1; then
      echo "v$VERSION already exists; stable versions are never rebuilt or moved." >&2
      exit 1
    fi
    APP_VERSION="$VERSION"
    ;;
  *)
    echo "usage: bash tools/release/publish-mac-release.sh preview ['' <main-source-sha>] | stable <major.minor.patch>" >&2
    exit 1
    ;;
esac

cd "$ROOT"
# Browser consequence of release communication is a separate deterministic witness.
# This is before any public effects; Mac candidate proof below already runs the JVM suite.
bash "$ROOT/tools/release/prove-release-update.sh" browser
bash "$ROOT/tools/release/prove-mac-candidate.sh" "$APP_VERSION" "$CHANNEL"

SERVICE_DIR="$ROOT/build/vexlife-prod-service-image/archives/$SOURCE_SHA"
APP_DIR="$ROOT/build/vexlife-prod-mac-application/$SOURCE_SHA"
SOURCE_SHORT="${SOURCE_SHA:0:7}"
if [ "$CHANNEL" = "preview" ]; then
  DMG_NAME="VexLife-Preview-$SOURCE_SHORT-macOS-AppleSilicon.dmg"
else
  DMG_NAME="VexLife-$VERSION-macOS-AppleSilicon.dmg"
fi
DMG="$APP_DIR/$DMG_NAME"
DMG_SUM="$DMG.sha256"
RECEIPT="$APP_DIR/VexLife-macOS-AppleSilicon.receipt.json"
THIRD_PARTY_NOTICES="$APP_DIR/THIRD-PARTY-NOTICES.txt"
for path in "$DMG" "$DMG_SUM" "$RECEIPT" "$THIRD_PARTY_NOTICES"; do
  [ -f "$path" ] && [ ! -L "$path" ] || {
    echo "proved Mac release artifact is absent or symlinked: $path" >&2
    exit 1
  }
done

if [ "$CHANNEL" = "preview" ]; then
  TAG="private-service-image-$SOURCE_SHA"
  NOTES="$(mktemp "${TMPDIR:-/tmp}/vexlife-preview-notes.XXXXXX")"
  trap 'rm -f -- "$NOTES"' EXIT HUP INT TERM
  {
    echo "Preview of $SOURCE_SHA for Mac (Apple silicon)."
    echo
    echo "Preferred download: $DMG_NAME."
    echo
    echo "**Trust:** this open-source build is ad-hoc signed but is not Apple Developer ID signed or notarized. macOS may require explicit approval before first launch and may separately ask to open the bundled Java runtime."
    echo
    echo "Third-party license and runtime notices are published as THIRD-PARTY-NOTICES.txt beside this release."
    echo
    echo "source-sha: $SOURCE_SHA"
    for file in "$DMG" "$SERVICE_DIR"/*.command; do
      echo "sha256 $(basename "$file") $(shasum -a 256 "$file" | awk '{print $1}')"
    done
  } > "$NOTES"

  if gh release view "$TAG" --repo "$REPOSITORY" >/dev/null 2>&1; then
    gh release upload "$TAG" "$SERVICE_DIR"/* "$DMG" "$DMG_SUM" "$RECEIPT" "$THIRD_PARTY_NOTICES" --clobber --repo "$REPOSITORY"
    gh release edit "$TAG" --title "Preview ${SOURCE_SHA:0:7}" --notes-file "$NOTES" --repo "$REPOSITORY"
  else
    gh release create "$TAG" "$SERVICE_DIR"/* "$DMG" "$DMG_SUM" "$RECEIPT" "$THIRD_PARTY_NOTICES"       --repo "$REPOSITORY" --target "$SOURCE_SHA" --prerelease       --title "Preview ${SOURCE_SHA:0:7}" --notes-file "$NOTES"
  fi
else
  TAG="v$VERSION"
  NOTES="$(mktemp "${TMPDIR:-/tmp}/vexlife-stable-notes.XXXXXX")"
  trap 'rm -f -- "$NOTES"' EXIT HUP INT TERM
  {
    echo "VexLife $VERSION for Mac (Apple silicon), cut from main at $SOURCE_SHA."
    echo
    echo "This stable version records a feature threshold that was lived and accepted."
    echo
    echo "Preferred download: $DMG_NAME."
    echo
    echo "**Trust:** this open-source build is ad-hoc signed but is not Apple Developer ID signed or notarized. macOS may require explicit approval before first launch and may separately ask to open the bundled Java runtime."
    echo
    echo "Third-party license and runtime notices are published as THIRD-PARTY-NOTICES.txt beside this release."
    echo
    echo "source-sha: $SOURCE_SHA"
    for file in "$DMG" "$SERVICE_DIR"/*.command; do
      echo "sha256 $(basename "$file") $(shasum -a 256 "$file" | awk '{print $1}')"
    done
  } > "$NOTES"

  gh release create "v$VERSION"     "$DMG" "$DMG_SUM" "$RECEIPT" "$THIRD_PARTY_NOTICES"     "$SERVICE_DIR"/*.command "$SERVICE_DIR"/*.sha256     --repo "$REPOSITORY" --target "$SOURCE_SHA" --title "VexLife $VERSION"     --notes-file "$NOTES" --latest
fi

# A successful publication command is not a readback. If provider currentness is held, do not
# replay, clobber or rebuild the already-created public release to manufacture completion.
DMG_DIGEST="$(shasum -a 256 "$DMG" | awk '{print $1}')"
DMG_SIZE="$(wc -c < "$DMG" | tr -d '[:space:]')"
readback_passed=false
for attempt in 1 2 3; do
  if gh api "repos/$REPOSITORY/releases/tags/$TAG" |
    python3 "$ROOT/tools/release/verify-release-publication.py" \
      "$REPOSITORY" "$TAG" "$SOURCE_SHA" "$CHANNEL" "$DMG_NAME" "$DMG_DIGEST" "$DMG_SIZE"; then
    readback_passed=true
    break
  fi
  sleep 2
done
if [ "$readback_passed" != true ]; then
  printf 'VEXLIFE_RELEASE_PUBLICATION_READBACK_HELD\t%s\t%s\n' "$TAG" "$SOURCE_SHA" >&2
  exit 1
fi

# Release existence and the public download catalog are one human-facing publication outcome.
# A manually selected current-main release owns both effects here. An automatic per-main-commit
# Preview may finish after a newer main commit exists, so its caller refreshes Pages from current
# main after this exact immutable release has been accepted.
if [ -z "$SOURCE_CUTOFF" ]; then
  VEXLIFE_REPOSITORY="$REPOSITORY" bash "$ROOT/tools/site/publish-gh-pages.sh"
else
  printf 'VEXLIFE_RELEASE_CATALOG_REFRESH_DEFERRED\t%s\t%s\n' "$SOURCE_SHA" "$REMOTE_MAIN"
fi

printf 'VEXLIFE_RELEASE_PUBLISHED\t%s\t%s\t%s\t%s\n' "$CHANNEL" "$SOURCE_SHA" "${VERSION:-preview}" "$DMG_NAME"
