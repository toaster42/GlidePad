import json
from pathlib import Path
import subprocess
import tempfile
import unittest

from tools import release_preflight as release


def git(root, *args):
    return subprocess.check_output(["git", "-C", str(root), *args], text=True).strip()


class ReleaseHistoryTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        git(self.root, "init", "-q")
        git(self.root, "config", "user.email", "test@example.invalid")
        git(self.root, "config", "user.name", "Fixture")
        self.file("app/build.gradle.kts", 'defaultConfig {\n  applicationId = "example.fixture"\n'
                  '  versionCode = 7\n  versionName = "6.0"\n}\n')
        self.base = self.commit("Initial release")
        git(self.root, "tag", "v0.2.0")

    def file(self, name, content):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def commit(self, subject):
        git(self.root, "add", ".")
        git(self.root, "commit", "-qm", subject)
        return git(self.root, "rev-parse", "HEAD")

    def test_release_notes_are_reproducible_and_deduplicate_prs(self):
        self.file("factory/specs/SPEC-900-fixture.md", "fixture")
        self.commit("Improve release checks (#42)")
        self.file("README.md", "guide")
        self.commit("Document the preview")
        self.file("other.txt", "other")
        head = self.commit("Duplicate reference (#42)")
        notes = release.release_notes(self.root, "v0.2.0", head)
        self.assertEqual(notes, release.release_notes(self.root, "v0.2.0", head))
        self.assertEqual(1, notes.count("/pull/42"))
        self.assertIn("SPEC-900", notes)
        self.assertIn("Document the preview", notes)
        self.assertIn(self.base, notes)
        self.assertIn(head, notes)
        self.assertIn("Version name: `6.0`", notes)
        self.assertIn("Version code: `7`", notes)

    def test_empty_invalid_and_unrelated_ranges(self):
        self.assertIn("No commits", release.release_notes(self.root, "v0.2.0", self.base))
        git(self.root, "tag", "v0x2y0")
        with self.assertRaisesRegex(release.ReleaseError, "Base must be a version tag"):
            release.release_notes(self.root, "v0x2y0", self.base)
        with self.assertRaises(release.ReleaseError):
            release.release_notes(self.root, "missing", self.base)
        with self.assertRaises(release.ReleaseError):
            release.release_notes(self.root, "v0.2.0", "HEAD")
        git(self.root, "checkout", "--orphan", "unrelated")
        head = self.commit("Unrelated candidate")
        with self.assertRaises(release.ReleaseError):
            release.release_notes(self.root, "v0.2.0", head)


class ApkPreflightTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.apk = self.root / "app-release.apk"
        self.apk.write_bytes(b"apk fixture")
        self.head = "f" * 40
        self.signer = "a" * 64
        self.baseline = release.Baseline("v0.2.0", "example.fixture", 6, self.signer)
        self.candidate = release.AndroidVersion("example.fixture", 7, "6.0")
        self.verify_output = f"Signer #1 certificate SHA-256 digest: {self.signer}"
        self.badging = "package: name='example.fixture' versionCode='7' versionName='6.0'\n"

    def inspect(self):
        def run(args):
            return self.verify_output if args[0] == "apksigner" else self.badging
        return release.inspect_apk(self.apk, "apksigner", "aapt2", run=run)

    def test_sdk_identity_and_digest_match_a_verified_upgrade(self):
        evidence = self.inspect()
        self.assertEqual(self.signer, evidence.signer_sha256)
        self.assertEqual(release.file_sha256(self.apk), evidence.apk_sha256)
        release.check_upgrade(evidence, self.baseline, self.candidate)
        self.apk.write_bytes(b"changed apk")
        self.assertNotEqual(evidence.apk_sha256, self.inspect().apk_sha256)

    def test_invalid_signature_and_multiple_signers_are_rejected(self):
        def invalid(args):
            raise release.ReleaseError("Android SDK command failed")
        with self.assertRaises(release.ReleaseError):
            release.inspect_apk(self.apk, "apksigner", "aapt2", run=invalid)
        self.verify_output += "\nSigner #2 certificate SHA-256 digest: " + "b" * 64
        with self.assertRaises(release.ReleaseError):
            self.inspect()

    def test_mismatched_package_version_and_signer_block_upgrade(self):
        scenarios = [
            (self.badging, "b" * 64, "signer"),
            (self.badging.replace("example.fixture", "other.app"), self.signer, "package"),
            (self.badging.replace("'7'", "'6'"), self.signer, "version code"),
            (self.badging.replace("'6.0'", "'7.0'"), self.signer, "candidate"),
        ]
        for badging, signer, reason in scenarios:
            with self.subTest(reason=reason):
                original = self.badging
                self.badging = badging
                self.verify_output = f"Signer #1 certificate SHA-256 digest: {signer}"
                with self.assertRaisesRegex(release.ReleaseError, reason):
                    release.check_upgrade(self.inspect(), self.baseline, self.candidate)
                self.badging = original

    def test_missing_baseline_missing_signing_and_stale_bundle_block_publish(self):
        path = self.root / "baseline.json"
        path.write_text(json.dumps({"tag": "v0.2.0", "package": "example.fixture", "version_code": 6}))
        with self.assertRaises(release.ReleaseError):
            release.read_baseline(path)
        with self.assertRaisesRegex(release.ReleaseError, "KEYSTORE_BASE64"):
            release.require_signing({})
        notes = self.root / "notes.md"
        notes.write_text(f"Candidate commit: `{self.head}`\n", encoding="utf-8")
        manifest = self.root / "evidence.json"
        release.write_evidence(manifest, self.head, self.baseline.tag, notes, self.inspect())
        release.check_bundle(manifest, self.head, notes, self.apk)
        with self.assertRaisesRegex(release.ReleaseError, "candidate"):
            release.check_bundle(manifest, "0" * 40, notes, self.apk)
        notes.write_text("Other notes", encoding="utf-8")
        with self.assertRaisesRegex(release.ReleaseError, "notes"):
            release.check_bundle(manifest, self.head, notes, self.apk)


if __name__ == "__main__":
    unittest.main()
