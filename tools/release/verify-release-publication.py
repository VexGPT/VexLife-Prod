#!/usr/bin/env python3
"""Read-only witness: exact provider release record must agree with the proved distribution."""
import argparse
import json
import sys


def verify(release, repository, tag, source, channel, filename, sha256, size):
    def require(ok, reason):
        if not ok:
            raise ValueError(reason)

    require(release.get("tag_name") == tag and release.get("draft") is False,
            "published tag/draft mismatch")
    require(release.get("prerelease") is (channel == "preview"), "release channel mismatch")
    require(release.get("html_url") == f"https://github.com/{repository}/releases/tag/{tag}",
            "canonical release page mismatch")
    body = (release.get("body") or "").splitlines()
    require([line for line in body if line.startswith("source-sha:")] == [f"source-sha: {source}"],
            "published source identity mismatch")
    require([line for line in body if line.startswith(f"sha256 {filename} ")] ==
            [f"sha256 {filename} {sha256}"], "published checksum mismatch")
    assets = release.get("assets", [])
    matches = [asset for asset in assets if asset.get("name") == filename]
    require(len(matches) == 1, "proved Mac DMG absent or ambiguous")
    asset = matches[0]
    require(asset.get("size") == size and size > 0, "published DMG size mismatch")
    require(asset.get("browser_download_url") ==
            f"https://github.com/{repository}/releases/download/{tag}/{filename}",
            "published DMG URL mismatch")
    require(not asset.get("digest") or asset["digest"] == f"sha256:{sha256}",
            "provider-reported DMG digest mismatch")
    require(any(asset.get("name") == filename + ".sha256" for asset in assets),
            "published checksum asset absent")


def main():
    p = argparse.ArgumentParser()
    for name in ("repository", "tag", "source", "channel", "filename", "sha256"):
        p.add_argument(name)
    p.add_argument("size", type=int)
    args = p.parse_args()
    try:
        verify(json.load(sys.stdin), **vars(args))
    except (ValueError, KeyError, TypeError) as error:
        print(f"VEXLIFE_RELEASE_READBACK_HELD\t{error}", file=sys.stderr)
        return 1
    print(f"VEXLIFE_RELEASE_READBACK_PASS\t{args.tag}\t{args.source}\t{args.filename}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
