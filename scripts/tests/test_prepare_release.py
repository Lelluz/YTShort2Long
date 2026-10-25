import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from scripts.prepare_release import stage_release


class PrepareReleaseTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.metadata_path = self.root / "output-metadata.json"
        self.destination = self.root / "assets"
        self.apk_bytes = b"APK fixture; signature is verified by apksigner in CI"
        (self.root / "app-release.apk").write_bytes(self.apk_bytes)
        self.metadata = {
            "variantName": "release",
            "elements": [{
                "versionName": "1.0.4", "versionCode": 5,
                "outputFile": "app-release.apk",
            }],
        }

    def stage(self, tag="v1.0.4"):
        self.metadata_path.write_text(json.dumps(self.metadata), encoding="utf-8")
        stage_release(self.metadata_path, tag, self.destination)

    def test_stages_apk_and_matching_checksum(self):
        self.stage()
        self.assertEqual(self.apk_bytes, (self.destination / "YTShort2Long.apk").read_bytes())
        self.assertEqual(
            f"{hashlib.sha256(self.apk_bytes).hexdigest()}  YTShort2Long.apk\n",
            (self.destination / "YTShort2Long.apk.sha256").read_text(),
        )

    def test_accepts_matching_prerelease(self):
        self.metadata["elements"][0]["versionName"] = "1.0.4-beta.1"
        self.stage("v1.0.4-beta.1")

    def test_rejects_version_mismatch_before_staging(self):
        with self.assertRaisesRegex(ValueError, "versionName"):
            self.stage("v1.0.5")
        self.assertFalse(self.destination.exists())

    def test_rejects_nonversion_tags(self):
        for tag in ("main", "1.0.4", "v01.0.4", "v1.0.4/other", "v1.0.4;echo"):
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                self.stage(tag)

    def test_rejects_debug_and_split_builds(self):
        self.metadata["variantName"] = "debug"
        with self.assertRaisesRegex(ValueError, "release variant"):
            self.stage()
        self.metadata["variantName"] = "release"
        self.metadata["elements"] *= 2
        with self.assertRaisesRegex(ValueError, "universal"):
            self.stage()

    def test_rejects_unsigned_or_unexpected_filenames(self):
        for filename in ("app-release-unsigned.apk", "../app-release.apk"):
            self.metadata["elements"][0]["outputFile"] = filename
            with self.subTest(filename=filename), self.assertRaises(ValueError):
                self.stage()

    def test_rejects_missing_or_empty_apk(self):
        apk = self.root / "app-release.apk"
        apk.write_bytes(b"")
        with self.assertRaisesRegex(ValueError, "missing or empty"):
            self.stage()
        apk.unlink()
        with self.assertRaisesRegex(ValueError, "missing or empty"):
            self.stage()

    def test_rejects_invalid_version_code(self):
        for code in (0, -1, "5", True):
            self.metadata["elements"][0]["versionCode"] = code
            with self.subTest(code=code), self.assertRaisesRegex(ValueError, "versionCode"):
                self.stage()


if __name__ == "__main__":
    unittest.main()
