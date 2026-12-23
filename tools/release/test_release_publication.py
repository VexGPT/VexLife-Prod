"""Regression fixture is a reduction of actually published GitHub release records."""
import copy
import importlib.util
import json
from pathlib import Path
import unittest

HERE = Path(__file__).resolve().parent
SPEC = importlib.util.spec_from_file_location("publication", HERE / "verify-release-publication.py")
PUBLICATION = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(PUBLICATION)
FIXTURES = HERE.parents[1] / "src/jvmTest/resources/release"


class PublicationTest(unittest.TestCase):
    def test_actual_stable_and_preview_and_negative_readback(self):
        for filename in ["published-stable-1.0.2-1.0.3.json", "published-versioned-preview.json"]:
            for release in json.loads((FIXTURES / filename).read_text()):
                with self.subTest(tag=release["tag_name"]):
                    lines = release["body"].splitlines()
                    dmg = next(a for a in release["assets"] if a["name"].endswith(".dmg"))
                    source = next(l.split()[-1] for l in lines if l.startswith("source-sha:"))
                    digest = next(l.split()[-1] for l in lines if l.startswith("sha256 " + dmg["name"] + " "))
                    args = ("VexGPT/VexLife-Prod", release["tag_name"], source,
                            "preview" if release["prerelease"] else "stable", dmg["name"], digest, dmg["size"])
                    PUBLICATION.verify(release, *args)
                    for field, value in [("tag_name", "v9.9.9"), ("draft", True), ("body", ""), ("assets", [])]:
                        bad = copy.deepcopy(release)
                        bad[field] = value
                        with self.assertRaises(ValueError):
                            PUBLICATION.verify(bad, *args)
