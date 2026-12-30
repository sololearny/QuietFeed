import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

import quietfeed as q


class BuildTests(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.dest = self.root / "apk"
        self.dest.mkdir()

    def archive(self, extra=None):
        path = self.root / "export.zip"
        with ZipFile(path, "w") as archive:
            for name in ["base.apk", "split_config.arm64_v8a.apk", *(extra or [])]:
                archive.writestr(name, b"example")
        return path

    def test_extract_flat(self):
        q.unpack(self.archive(["split_config.ru.apk"]), self.dest)
        self.assertEqual(len(list(self.dest.iterdir())), 3)

    def test_bad_path_before_any_writes(self):
        for bad in ["../outside.apk", "/base.apk", "split_config.a/../b.apk", "settings.json"]:
            with self.assertRaises(ValueError):
                q.unpack(self.archive([bad]), self.dest)
            self.assertFalse(list(self.dest.iterdir()))

    def test_size_cap(self):
        with patch.object(q, "LIMIT", 4), self.assertRaises(ValueError):
            q.unpack(self.archive(), self.dest)

    def test_tampered_tool(self):
        path = self.root / "editor.jar"
        path.write_bytes(b"modified")
        with self.assertRaises(ValueError):
            q.check_tool(path)

    def test_rotated_google_signer(self):
        cert = sorted(q.GOOGLE)[0]
        text = ("Number of signers: 1\nVerified using v3 scheme (APK Signature Scheme v3): true\n"
                "Signer (minSdkVersion=33, maxSdkVersion=2147483647) certificate SHA-256 digest: ")
        with patch.object(q, "run", return_value=text+cert):
            self.assertEqual(q.signature(Path("base.apk"), q.GOOGLE), [cert])
            with self.assertRaises(ValueError):
                q.signature(Path("base.apk"), q.MICROG)

    def test_reject_mixed_lineage(self):
        q.unpack(self.archive(), self.dest)
        with patch.object(q, "signature", side_effect=[["one"], ["two"]]), patch.object(
                q, "meta", return_value=dict(name=q.YT, versionCode=q.CODE, versionName=q.VERSION)):
            with self.assertRaisesRegex(ValueError, "Mismatched"):
                q.check_input(self.dest)

    def test_unexpected_release(self):
        q.unpack(self.archive(), self.dest)
        with patch.object(q, "signature", return_value=["a"]), patch.object(
                q, "meta", return_value=dict(name=q.YT, versionCode="0")):
            with self.assertRaisesRegex(ValueError, "Only YouTube"):
                q.check_input(self.dest)

    def test_permissions(self):
        output = "uses-permission: name='android.permission.INTERNET'\nuses-permission: name='app.private'"
        with patch.object(q, "run", return_value=output):
            self.assertEqual(q.permissions("file"), {"android.permission.INTERNET"})

    def test_policy(self):
        q.run("javac", "-d", self.root, q.ROOT / "experimental/YouTubePolicy.java",
              q.ROOT / "tests/PolicyTest.java")
        q.run("java", "-cp", self.root, "org.microg.gms.auth.PolicyTest")

    def test_mobile_preset(self):
        import json
        preset = json.loads((q.ROOT / "quietfeed.json").read_text())
        self.assertEqual(len(preset), 17)
        self.assertEqual(preset.pop("shorts_player_type"), "regular_player")
        self.assertIs(preset.pop("microg_remote_auth"), False)
        self.assertTrue(all(v is True for v in preset.values()))
        self.assertIn("hide_community_posts_subscriptions", preset)
        self.assertIn("hide_shorts_button", preset)
