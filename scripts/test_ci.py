"""Regression workflow contracts, independent of GitHub and an Android device."""
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest


class Workflow(unittest.TestCase):
    def plan(self, event, ref, packages=""):
        rows = subprocess.check_output(["scripts/ci.py", "plan", event, ref],
                                       text=True, input=packages).splitlines()
        values = dict(row.split("=", 1) for row in rows)
        return values["scope"], json.loads(values["apis"])

    def test_pull_requests_cover_both_service_branches(self):
        self.assertEqual(self.plan("pull_request", "refs/pull/42/merge"), ("quick", [33, 37]))

    def test_non_version_tags_do_not_trigger_release_checks(self):
        self.assertEqual(self.plan("push", "refs/tags/variant-F"), ("quick", [33, 37]))

    def test_tag_covers_all_supported_majors_including_new_stable_images(self):
        packages = """
        platforms;android-37.2 | 2 | SDK
        platforms;android-38.0 | 1 | SDK
        platforms;android-39.0-beta1 | 1 | SDK
        """
        self.assertEqual(self.plan("push", "refs/tags/v2.0.0", packages),
                         ("full", [33, 34, 35, 36, 37, 38]))


    def test_host_and_device_commands_find_android_tools_outside_path(self):
        with tempfile.TemporaryDirectory() as work:
            sdk = Path(work) / "Android SDK"
            for tool in ("cmdline-tools/latest/bin/sdkmanager", "cmdline-tools/latest/bin/avdmanager",
                         "platform-tools/adb"):
                binary = sdk / tool
                binary.parent.mkdir(parents=True, exist_ok=True)
                binary.write_text('#!/bin/sh\necho "$0"\n')
                binary.chmod(0o755)
            env = dict(os.environ, ANDROID_HOME=str(sdk), PATH="/usr/bin:/bin")
            for command in [["sdkmanager"], ["sh", "-ec", "avdmanager && adb"]]:
                result = subprocess.check_output(["scripts/ci.py", "run", str(sdk / "log"), *command],
                                                 text=True, env=env)
                self.assertIn(str(sdk), result)

    def test_device_provisioning_uses_an_explicit_writable_avd_home(self):
        with tempfile.TemporaryDirectory() as work:
            home = Path(work)
            commands = {
                "sdkmanager": "exit 0",
                "avdmanager": """
                    mkdir "$ANDROID_AVD_HOME/stayon-ci.avd"
                    echo "$@" > "$ANDROID_AVD_HOME/stayon-ci.ini"
                    echo hw.lcd.width=1080 > "$ANDROID_AVD_HOME/stayon-ci.avd/config.ini"
                """,
                "adb": "exit 42",  # Stop before starting any emulator.
            }
            for name, body in commands.items():
                binary = home / name
                binary.write_text("#!/bin/sh -eu\n" + body + "\n")
                binary.chmod(0o755)
            env = dict(HOME=work, GITHUB_ACTIONS="true", PATH=f"{work}:/usr/bin:/bin")
            result = subprocess.run(["scripts/ci-emulator.sh", "37", "quick"], env=env)
            self.assertEqual(result.returncode, 42)
            avd = home / ".android/avd"
            self.assertIn("--device pixel_5", (avd / "stayon-ci.ini").read_text())
            config = (avd / "stayon-ci.avd/config.ini").read_text().splitlines()
            self.assertNotIn("hw.lcd.width=1080", config)
            for entry in ("hw.lcd.height=1600", "hw.lcd.width=720", "hw.lcd.density=320", "hw.keyboard=yes"):
                self.assertIn(entry, config)
            summary = subprocess.check_output(["scripts/ci.py", "summary", "37", "failure", str(home / "log")],
                                              text=True)
            self.assertIn("Pixel 5", summary)
            self.assertIn("720×1600", summary)
            self.assertIn("320 dpi", summary)

    def test_boot_waits_for_stable_android_services(self):
        with tempfile.TemporaryDirectory() as work:
            home = Path(work)
            (home / "build").mkdir()
            commands = {
                "sdkmanager": "exit 0",
                "avdmanager": 'touch "$ANDROID_AVD_HOME/stayon-ci.ini"',
                "emulator/emulator": "exec /bin/sleep 60",
                "sleep": "exit 0",
                "adb": """
                    case "$*" in
                        "shell getprop sys.boot_completed") echo 1 ;;
                        "shell getprop ro.build.version.sdk") echo 33 ;;
                        "shell service check alarm")
                            if [ ! -f sampled ]; then touch sampled; echo "Service alarm: not found"; exit; fi
                            echo ready >> ready
                            echo "Service alarm: found" ;;
                        "shell service check "*) echo "Service $4: found" ;;
                    esac
                """,
                "scripts/device-regression.sh": 'test "$(wc -l < ready)" -ge 2',
            }
            for name, body in commands.items():
                binary = home / name
                binary.parent.mkdir(exist_ok=True)
                binary.write_text("#!/bin/sh -eu\n" + body + "\n")
                binary.chmod(0o755)
            env = dict(HOME=work, ANDROID_HOME=work, GITHUB_ACTIONS="true", PATH=f"{work}:/usr/bin:/bin")
            subprocess.run([Path("scripts/ci-emulator.sh").resolve(), "33", "quick"],
                           cwd=work, env=env, check=True, timeout=5)

    def test_only_transient_failures_are_retried_once(self):
        for message, count in (
            ("Connection reset", 2),
            ("Received status code 429 from server: Too Many Requests", 2),
            ("Received status code 403 from server: Forbidden", 1),
            ("java.lang.AssertionError at MavenArtifactFetcher.java:130", 2),
            ("cmd: Failure calling service activity: Broken pipe (32)", 2),
            ("Error with service 'power' while dumping: DEAD_OBJECT", 2),
            ("Can't find service: alarm", 2),
            ("cmd: Can't find service: statusbar", 2),
            ("Can't find service: custom", 1),
            ("java.lang.AssertionError: DEAD_OBJECT", 1),
            ("java.lang.AssertionError: device offline", 1),
            ("FAIL expected yes, WakeLock=no, alarm=no\ncmd: Can't find service: statusbar", 1),
            ("java.lang.AssertionError: wrong value\nError with service 'power' while dumping: DEAD_OBJECT", 1),
            ("failed assertion", 1),
        ):
            with tempfile.TemporaryDirectory() as work:
                log = Path(work) / "attempts"
                result = subprocess.run(["scripts/ci.py", "run", str(log), "sh", "-c",
                                         'printf "%s\n" "$1"; exit 1', "test", message])
                self.assertNotEqual(result.returncode, 0)
                self.assertEqual(log.read_text().count(message), count)


    def test_device_summary_does_not_count_an_incomplete_test_as_passed(self):
        with tempfile.TemporaryDirectory() as work:
            log = Path(work) / "device.log"
            log.write_text("RUN Example#works\nPASS Example#works\nRUN Example#broken\n")
            summary = subprocess.check_output(["scripts/ci.py", "summary", "33", "failure", str(log)],
                                              text=True)
            self.assertIn("Example#works | bestanden", summary)
            self.assertIn("Example#broken | fehlgeschlagen", summary)
            self.assertIn("Android 13", summary)


if __name__ == "__main__":
    unittest.main()
