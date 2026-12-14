"""Run without signing credentials using the public 1.1.3 APK and the debug APK."""
import subprocess
import sys
import unittest

BASELINE, DEBUG = sys.argv[1:]
del sys.argv[1:]


class ReleaseContract(unittest.TestCase):
    def rejected(self, apk, version, reason):
        result = subprocess.run(["scripts/release.py", "verify", apk, version],
                                capture_output=True, text=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(reason, result.stderr)

    def test_different_commit_cannot_be_signed(self):
        result = subprocess.run(["scripts/release.py", "build", "0" * 40, "2.0.0", "ignored"],
                                capture_output=True, text=True)
        self.assertIn("commit", result.stderr)
        self.assertNotEqual(result.returncode, 0)

    def test_real_device_is_refused_before_any_adb_operation(self):
        result = subprocess.run(["scripts/release.py", "update", BASELINE, DEBUG, "2.0.0", "pixel"],
                                capture_output=True, text=True)
        self.assertIn("dedicated emulator", result.stderr)
        self.assertNotEqual(result.returncode, 0)

    def test_existing_version_is_not_an_upgrade(self):
        self.rejected(BASELINE, "1.1.3", "versionCode")

    def test_debug_identity_is_not_the_release_identity(self):
        self.rejected(DEBUG, "2.0.0", "certificate")


if __name__ == "__main__":
    unittest.main()
