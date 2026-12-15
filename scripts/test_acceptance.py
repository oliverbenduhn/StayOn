"""Public CLI contract for the StayOn release report."""
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest


class Acceptance(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.apk = self.root / "candidate.apk"
        self.apk.write_bytes(b"test")
        self.form = json.loads(subprocess.check_output(
            ["scripts/acceptance.py", "template", self.apk, "2.0.0"]))

    def test_new_template_has_no_assumed_passes(self):
        self.assertEqual(self.form["sha256"], hashlib.sha256(b"test").hexdigest())
        self.assertIsNone(self.form["design"])
        self.assertIn("pixel", self.form["required"])
        self.assertIn("emulator-13", self.form["required"])
        for check in self.form["required"].values():
            self.assertEqual(check["status"], "open")


    def completed(self):
        (self.root / "private.txt").write_text("private evidence")
        self.form.update(design=9, first_use_seconds=[8, 15])
        for name, check in self.form["required"].items():
            emulator = name.startswith("emulator-")
            check.update(status="pass", device="AVD" if emulator else "Pixel 7 Pro",
                         android=name[-2:] if emulator else "17", evidence="private.txt")
        self.metrics = dict(sha256=self.form["sha256"], model="Pixel 7 Pro", android="17",
                            build="CP4A.261205.008.B2", settings={"font_scale": "1.15"},
                            cold_ms=[[151, 150, 157, 146, 140]],
                            inactive_kib=[80630, 80450, 80415], active_kib=[80795, 80670, 80662],
                            emulator=False, idle_jobs=False, cpu_percent=[0, 0, 0],
                            wake_lock=[False, True, False], alarm_after=False)

    def report(self, passed=False):
        form, metrics = self.root / "form.json", self.root / "metrics.json"
        form.write_text(json.dumps(self.form))
        metrics.write_text(json.dumps(self.metrics))
        result = subprocess.run(["scripts/acceptance.py", "report", self.apk, "2.0.0", form, metrics],
                                capture_output=True, text=True)
        self.assertEqual(result.returncode, 0 if passed else 1, result.stderr + result.stdout)
        self.assertIn("Freigabefähig" if passed else "Freigabe gesperrt", result.stdout)
        self.assertNotIn("private", result.stdout)
        return result.stdout

    def test_exact_threshold_optional_gaps_and_single_deductions(self):
        self.completed()
        self.form["findings"] = [
            dict(id=str(i), area="Design", severity=severity, reason="Kanten", evidence="private.txt")
            for i, severity in enumerate(["minor", "major", "major"])]
        self.assertIn("95/100", self.report(True))
        self.form["findings"][0]["severity"] = "major"
        self.assertIn("94/100", self.report())
        self.form["findings"][0]["id"] = "1"
        self.assertIn("doppelt", self.report())

    def test_incomplete_or_wrong_candidate_never_passes(self):
        self.completed()
        self.form["design"] = 8.99
        self.assertIn("Designnote", self.report())
        self.form["design"] = 10
        self.form["required"]["pixel"]["android"] = "16"
        self.assertIn("pixel", self.report())
        del self.form["required"]["pixel"]
        self.assertIn("pixel", self.report())
        self.completed()
        self.metrics["sha256"] = "other"
        self.assertIn("SHA-256", self.report())
        self.completed()
        (self.root / "private.txt").unlink()
        self.assertIn("Nachweis", self.report())

    def test_critical_voluntary_finding_blocks(self):
        self.completed()
        self.form["findings"].append(dict(id="samsung", area="Zuverlässigkeit",
            severity="critical", reason="Absturz", evidence="private.txt"))
        self.assertIn("Kritischer Befund", self.report())

    def test_volunteer_trials_can_follow_version_2_0_0(self):
        self.completed()
        self.form["first_use_seconds"] = []
        self.form["required"]["first-use"]["status"] = "open"
        self.assertIn("nach der Veröffentlichung", self.report(True))
        self.form["required"]["first-use"]["status"] = "fail"
        self.assertIn("first-use", self.report())

    def test_performance_targets_are_separate_from_limits(self):
        self.apk.write_bytes(b"x" * 1000000)
        self.form["sha256"] = hashlib.sha256(self.apk.read_bytes()).hexdigest()
        self.completed()
        self.form["first_use_seconds"] = [19, 13]
        self.metrics["cold_ms"] = [[499] * 5, [499] * 5]
        self.metrics["active_kib"] = [102400] * 3
        self.assertIn("Ursache", self.report(True))
        self.metrics["cold_ms"][0] = [500] * 5
        self.assertIn("500 ms", self.report())
        self.metrics["cold_ms"] = [[250] * 5]
        self.assertIn("Wiederholung", self.report())
        self.metrics["cold_ms"] = [[249] * 5]
        self.apk.write_bytes(b"x" * 2000000)
        self.metrics["sha256"] = self.form["sha256"] = hashlib.sha256(self.apk.read_bytes()).hexdigest()
        self.assertIn("2 MB", self.report())

    def test_energy_and_incomplete_measurements(self):
        self.completed()
        self.metrics["wake_lock"][-1] = True
        self.metrics["alarm_after"] = True
        self.assertIn("WakeLock", self.report())
        self.completed()
        self.metrics["inactive_kib"].pop()
        self.assertIn("PSS", self.report())

    def test_missing_pixel_file_keeps_incomplete_report_readable(self):
        self.completed()
        self.metrics = {}
        output = self.report()
        self.assertIn("Design 20/20", output)
        self.assertIn("Messdaten", output)

if __name__ == "__main__":
    unittest.main()
