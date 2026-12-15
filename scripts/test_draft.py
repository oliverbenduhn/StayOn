"""Offline release rehearsal with a disposable repository and fake external tools."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from release import CERT


class Draft(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.repo = self.root / "source"
        self.repo.mkdir()
        self.env = dict(os.environ, ANDROID_HOME=tmp.name, PATH=tmp.name + ":" + os.environ["PATH"])
        self.env.pop("CI", None)
        shutil.copytree(Path(__file__).parent, self.repo / "scripts", ignore=shutil.ignore_patterns("__pycache__"))
        (self.repo / ".gitignore").write_text("__pycache__/\n")
        for args in [["init", "-q"], ["add", "."], ["-c", "user.name=Test", "-c", "user.email=t@example.org",
                                                   "commit", "-qm", "test"], ["tag", "v2.0.0"]]:
            subprocess.run(["git", *args], cwd=self.repo, check=True)
        self.commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=self.repo, text=True).strip()
        self.archive = self.root / "archive"
        self.archive.mkdir()
        self.apk = self.archive / "StayOn-2.0.0.apk"
        self.apk.write_bytes(b"fixture")
        self.digest = hashlib.sha256(self.apk.read_bytes()).hexdigest()
        self.metadata = dict(version="2.0.0", versionCode=7, applicationId="de.obxy.stayon",
                             certificate=CERT, sha256=self.digest, commit=self.commit, buildTools="36.0.0",
                             gradle="private path", mappingSha256=hashlib.sha256(b"mapping").hexdigest())
        (self.archive / "provenance.json").write_text(json.dumps(self.metadata))
        (self.archive / "mapping.txt").write_text("mapping")
        (self.archive / (self.apk.name + ".sha256")).write_text(f"{self.digest}  {self.apk.name}\n")
        tools = self.root / "build-tools/36.0.0"
        tools.mkdir(parents=True)
        for tool, text in [("apksigner", f"Signer #1 certificate SHA-256 digest: {CERT}"),
                           ("aapt2", "package: name='de.obxy.stayon' versionCode='7' versionName='2.0.0'\nminSdkVersion:'33'")]:
            script = tools / tool
            script.write_text(f'#!/bin/sh\necho "{text}"\n')
            script.chmod(0o755)
        fake = self.root / "gh"
        fake.write_text("#!/bin/sh\nexit 88\n")
        fake.chmod(0o755)

    def invoke(self, *args):
        return subprocess.run(["python3", "scripts/draft.py", self.archive, "125", *args],
                              cwd=self.repo, env=self.env, text=True, capture_output=True)

    def test_incomplete_record_is_rejected_before_upload(self):
        result = self.invoke("--draft")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("acceptance.json", result.stderr)
        self.assertNotIn("Traceback", result.stderr)

    def complete(self):
        form = json.loads(subprocess.check_output(
            ["scripts/acceptance.py", "template", self.apk, "2.0.0"], cwd=self.repo))
        form.update(design=9, first_use_seconds=[8, 12])
        for name, check in form["required"].items():
            check.update(status="pass", device="Pixel 7 Pro" if name == "pixel" else "test",
                         android=name[-2:] if name.startswith("emulator-") else "17", evidence="proof.txt")
        metrics = dict(sha256=self.digest, model="Pixel 7 Pro", android="17", build="test",
                       settings={"scale": 1}, cold_ms=[[111]*5], inactive_kib=[100]*3,
                       active_kib=[200]*3, emulator=False, idle_jobs=False, cpu_percent=[0, 0, 0],
                       wake_lock=[False, True, False], alarm_after=False)
        for name in ["recovery.md", "proof.txt", "changes.de.md", "changes.en.md"]:
            (self.archive / name).write_text(name)
        (self.archive / "acceptance.json").write_text(json.dumps(form))
        (self.archive / "measurements.json").write_text(json.dumps(metrics))
        report = subprocess.check_output(["scripts/acceptance.py", "report", self.apk, "2.0.0",
                                          self.archive / "acceptance.json", self.archive / "measurements.json"],
                                         cwd=self.repo)
        (self.archive / "report.md").write_bytes(report)
        self.env["COMMIT"] = self.commit
        (self.root / "gh").write_text("""#!/usr/bin/env python3
import hashlib, json, os, sys
from pathlib import Path
args = sys.argv[1:]
file = Path(__file__).parent / "remote.json"
releases = json.loads(file.read_text()) if file.exists() else []
if args[0] == "api":
    route = args[1].split("/StayOn/")[1]
    if route == "actions/runs/125":
        data = dict(path=".github/workflows/regression.yml", head_sha=os.environ["COMMIT"],
                    name="StayOn regression", head_branch="v2.0.0", event="push", conclusion="success")
    elif route.startswith("actions/runs/125/jobs"):
        data = dict(jobs=[dict(name="Regression result", conclusion=os.getenv("RESULT", "success"))])
    elif route == "git/ref/tags/v2.0.0":
        data = dict(object=dict(type="commit", sha=os.environ["COMMIT"]))
    elif route == "releases/latest":
        if os.getenv("MUTATE"):
            for name in json.loads(os.environ["MUTATE"]):
                (file.parent / "archive" / name).write_bytes(b"private replacement")
        data = dict(tag_name=os.getenv("LATEST", "v1.1.3"))
    elif route.startswith("releases?"):
        data = releases
    else:
        sys.exit("Unexpected route " + route)
    print(json.dumps(data))
elif args[:2] == ["release", "download"]:
    print(json.dumps(dict(tag=args[2], versionCode=7, applicationId="de.obxy.stayon")))
elif args[:2] == ["release", "create"]:
    assert "--draft" in args and "--verify-tag" in args and not releases
    releases.append(dict(tag_name=args[2], draft=True, assets=[],
                         body=Path(args[args.index("--notes-file")+1]).read_text()))
    file.write_text(json.dumps(releases))
elif args[:2] == ["release", "upload"]:
    assert releases[0]["draft"] and "--clobber" not in args
    for value in args[3:]:
        if value.startswith("--"): break
        item = Path(value)
        if item.name == os.getenv("INTERRUPT"): sys.exit("interrupted")
        releases[0]["assets"].append(dict(name=item.name, digest="sha256:"+hashlib.sha256(item.read_bytes()).hexdigest()))
        file.write_text(json.dumps(releases))
else:
    sys.exit("Unexpected write " + str(args))
""")

    def test_upload_preserves_verified_files_during_network_checks(self):
        self.complete()
        names = ["report.md", self.apk.name + ".sha256", "changes.de.md", "changes.en.md"]
        hashes = {name: "sha256:" + hashlib.sha256((self.archive / name).read_bytes()).hexdigest()
                  for name in names}
        self.env["MUTATE"] = json.dumps(names)
        result = self.invoke("--draft")
        self.assertEqual(result.returncode, 0, result.stderr)
        remote = json.loads((self.root / "remote.json").read_text())[0]
        self.assertNotIn("private replacement", remote["body"])
        uploaded = {item["name"]: item["digest"] for item in remote["assets"]}
        for name, digest in hashes.items():
            self.assertEqual(digest, uploaded[name])

    def test_incomplete_or_failed_workflow_is_rejected(self):
        self.complete()
        self.env["RESULT"] = "skipped"
        result = self.invoke("--draft")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Regression result", result.stderr)
        self.assertFalse((self.root / "remote.json").exists())

    def test_interrupted_upload_resumes_without_replacing_assets_or_publishing(self):
        self.complete()
        remote = self.root / "remote.json"
        result = self.invoke()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertFalse(remote.exists())
        self.env["INTERRUPT"] = "report.md"
        self.assertNotEqual(self.invoke("--draft").returncode, 0)
        self.assertGreater(len(json.loads(remote.read_text())[0]["assets"]), 0)
        del self.env["INTERRUPT"]
        result = self.invoke("--draft")
        self.assertEqual(result.returncode, 0, result.stderr)
        record = json.loads(remote.read_text())[0]
        self.assertTrue(record["draft"])
        self.assertEqual(len(record["assets"]), 6)
        self.assertEqual({asset["name"] for asset in record["assets"]},
                         {self.apk.name, self.apk.name + ".sha256", "changes.de.md", "changes.en.md",
                          "report.md", "provenance.json"})
        record["assets"][0]["digest"] = "wrong"
        remote.write_text(json.dumps([record]))
        self.assertNotEqual(self.invoke("--draft").returncode, 0)
        record["draft"] = False
        remote.write_text(json.dumps([record]))
        self.assertIn("published", self.invoke("--draft").stderr)

    def test_existing_or_newer_release_requires_a_correction_version(self):
        self.complete()
        self.env["LATEST"] = "v2.0.0"
        self.assertIn("new version", self.invoke("--draft").stderr)
        self.assertFalse((self.root / "remote.json").exists())

    def test_newer_name_without_higher_code_does_not_upgrade(self):
        self.complete()
        self.env["LATEST"] = "v1.1.4"
        self.assertIn("Increase versionCode", self.invoke("--draft").stderr)
        self.assertFalse((self.root / "remote.json").exists())

    def test_preflight_validates_the_exact_tag_before_signing(self):
        self.complete()
        cmd = ["python3", "scripts/draft.py", "--preflight", "v2.0.0", "125"]
        result = subprocess.run(cmd, cwd=self.repo, env=self.env, text=True, capture_output=True)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.env["COMMIT"] = "b" * 40
        result = subprocess.run(cmd, cwd=self.repo, env=self.env, text=True, capture_output=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Remote tag", result.stderr)
        self.assertFalse((self.root / "remote.json").exists())

    def test_changed_evidence_requires_a_new_report(self):
        self.complete()
        (self.archive / "proof.txt").write_text("different results")
        self.assertIn("Report changed", self.invoke("--draft").stderr)
        self.assertFalse((self.root / "remote.json").exists())

    def test_changed_archive_is_not_uploaded(self):
        self.complete()
        (self.archive / "mapping.txt").write_text("other build")
        self.assertIn("mapping", self.invoke("--draft").stderr)
        self.assertFalse((self.root / "remote.json").exists())

if __name__ == "__main__":
    unittest.main()
