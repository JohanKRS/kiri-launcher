"""Exercise the package checks with isolated test archives, without release keys."""
import contextlib
import io
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

from check_packages import PLAY_EXCLUSIONS, check


class PackagesTest(unittest.TestCase):
    def setUp(self):
        folder = TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.directory = Path(folder.name)

    def inspect(self, name="app-play.aab", *, marker=b"", manifest=b"", profile=b"pro\0", dex=True):
        bundle = name.endswith(".aab")
        package = self.directory / name
        with ZipFile(package, "w") as archive:
            archive.writestr("base/manifest/AndroidManifest.xml" if bundle else "AndroidManifest.xml",
                             b"io.github.johankrs.kiri\0" + manifest)
            if dex:
                prefix = "base/dex/" if bundle else ""
                archive.writestr(prefix + "classes.dex", b"app")
                archive.writestr(prefix + "classes2.dex", b"ui" + marker)
            if name != "app-debug.apk":
                root = "BUNDLE-METADATA/com.android.tools.build.profiles" if bundle else "assets/dexopt"
                archive.writestr(root + "/baseline.prof", profile + 16 * b"p")
                archive.writestr(root + "/baseline.profm", b"prm\0" + 16 * b"m")
        with contextlib.redirect_stdout(io.StringIO()):
            check(package)

    def test_three_build_types(self):
        self.inspect("app-debug.apk")
        self.inspect("app-optimized.apk", manifest=b"profileable")
        self.inspect()

    def test_permissions_removed_from_play(self):
        for name in PLAY_EXCLUSIONS:
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, name):
                self.inspect(manifest=name.encode("ascii"))

    def test_forbidden_code_in_secondary_dex(self):
        for name in ("app-debug.apk", "app-play.aab"):
            for code in (b"kiri/personal", b"kiri/benchmark"):
                with self.subTest(name=name, code=code), self.assertRaisesRegex(ValueError, "reference"):
                    self.inspect(name, marker=code)

    def test_profileable_limited_to_optimized(self):
        with self.assertRaisesRegex(ValueError, "profileable"):
            self.inspect(manifest=b"profileable")
        with self.assertRaisesRegex(ValueError, "profileable"):
            self.inspect("app-optimized.apk")

    def test_missing_code_and_wrong_profile_header(self):
        with self.assertRaisesRegex(ValueError, "no executable"):
            self.inspect(dex=False)
        with self.assertRaisesRegex(ValueError, "invalid baseline"):
            self.inspect(profile=b"bad\0")


if __name__ == "__main__":
    unittest.main()
