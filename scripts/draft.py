#!/usr/bin/env python3
"""Check an accepted local release and optionally create a GitHub draft. Never publish."""
import argparse
import contextlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

import acceptance
import release

REPO = "oliverbenduhn/StayOn"


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def tagged_commit(tag):
    require(re.fullmatch(r"v\d+\.\d+\.\d+", tag), "Expected vX.Y.Z")
    commit = release.output("git", "rev-parse", "HEAD")
    require(commit == release.output("git", "rev-parse", f"refs/tags/{tag}^{{commit}}")
            and not release.output("git", "status", "--porcelain"), "Use a clean checkout of the tagged commit")
    return commit


def archive_inputs(root, stage_dir):
    require(not os.getenv("CI") and not root.is_relative_to(Path.cwd()), "Use a private local archive")
    meta = json.loads((root / "provenance.json").read_text())
    version = meta["version"]
    require(re.fullmatch(r"\d+\.\d+\.\d+", version), "Invalid version")
    tag = "v" + version
    commit = tagged_commit(tag)
    require(commit == meta["commit"], "Wrong build commit")
    # Freeze public files before validation so the upload cannot pick up later edits.
    def snapshot(name):
        target = stage_dir / name
        target.write_bytes((root / name).read_bytes())
        return target

    apk = snapshot(f"StayOn-{version}.apk")
    identity = release.verify(apk, version)
    require(identity.items() <= meta.items(), "Candidate differs from the signed build")
    checksum = snapshot(apk.name + ".sha256")
    require(checksum.read_text() == f"{identity['sha256']}  {apk.name}\n", "Checksum file differs")
    mapping = root / "mapping.txt"
    require(mapping.stat().st_size and release.sha256(mapping) == meta["mappingSha256"]
            and meta["buildTools"] and meta["gradle"], "Check mapping and build provenance")
    form = root / "acceptance.json"
    measurements = root / "measurements.json"
    for path in [form, measurements, root / "recovery.md"]:
        require(path.read_text().strip(), f"Empty {path.name}")
    changes = [snapshot("changes.de.md"), snapshot("changes.en.md")]
    for path in changes:
        require(path.read_text().strip(), f"Empty {path.name}")
    output = io.StringIO()
    with contextlib.redirect_stdout(output):
        status = acceptance.report(apk, version, form, measurements)
    require(status == 0, "Acceptance blocked. Run scripts/acceptance.py report for details")
    report = snapshot("report.md")
    require(output.getvalue() == report.read_text(), "Report changed. Regenerate and review it first")
    return tag, {**identity, "tag": tag, "commit": commit}, [apk, checksum, report, *changes]


def api(route):
    return json.loads(release.output("gh", "api", f"repos/{REPO}/{route}"))


def check_upgrade(meta):
    latest = api("releases/latest")["tag_name"]
    require(re.fullmatch(r"v\d+\.\d+\.\d+", latest), "Unexpected published version")
    require(tuple(map(int, meta["version"].split("."))) > tuple(map(int, latest[1:].split("."))),
            "Use a new version after " + latest)
    previous_code = 6
    if latest != "v1.1.3":
        previous = json.loads(release.output("gh", "release", "download", latest, "--repo", REPO,
                                             "--pattern", "provenance.json", "--output", "-"))
        require(previous["tag"] == latest and previous["applicationId"] == release.APP,
                "Unexpected previous release provenance")
        previous_code = previous["versionCode"]
    require(meta["versionCode"] > previous_code, "Increase versionCode for the correction")


def check_run(tag, commit, run):
    obj = api(f"git/ref/tags/{tag}")["object"]
    if obj["type"] == "tag":
        obj = api(f"git/tags/{obj['sha']}")["object"]
    require(obj["type"] == "commit" and obj["sha"] == commit, "Remote tag points elsewhere")
    path = f"actions/runs/{run}"
    record = api(path)
    require(record["path"] == ".github/workflows/regression.yml" and record["event"] == "push"
            and record["head_sha"] == commit and record["head_branch"] == tag
            and record["conclusion"] == "success", "Missing successful regression for the exact tag")
    jobs = api(f"{path}/jobs?per_page=100")["jobs"]
    require([job["conclusion"] for job in jobs if job["name"] == "Regression result"] == ["success"],
            "Regression result must have succeeded")


def remote_draft(tag, notes):
    matches = [item for item in api("releases?per_page=100") if item["tag_name"] == tag]
    if not matches:
        return None
    require(len(matches) == 1 and matches[0]["draft"] is True, "Already published. Use a new version")
    draft = matches[0]
    require(draft["body"].strip() == notes.strip(), "Draft notes differ from the reviewed files")
    assets = {item["name"]: item.get("digest") for item in draft["assets"]}
    require(len(assets) == len(draft["assets"]), "Duplicate draft assets")
    return assets


def stage(root, run, upload):
    with tempfile.TemporaryDirectory() as work:
        stage_dir = Path(work)
        tag, meta, staged = archive_inputs(root, stage_dir)
        check_upgrade(meta)
        check_run(tag, meta["commit"], run)
        public = stage_dir / "provenance.json"
        public.write_text(json.dumps({**meta, "regression": f"https://github.com/{REPO}/actions/runs/{run}"},
                                     indent=2) + "\n")
        staged.append(public)
        expected = {path.name: "sha256:" + release.sha256(path) for path in staged}
        notes = (f"StayOn {tag} · `{meta['commit']}`\n\n"
                 f"APK SHA-256 `{meta['sha256']}`\n\n"
                 f"## Deutsch\n\n{staged[3].read_text().strip()}\n\n"
                 f"## English\n\n{staged[4].read_text().strip()}\n\n"
                 "Prüfbericht / Acceptance report — `report.md`")
        print(notes)
        existing = remote_draft(tag, notes)
        if existing is not None:
            require(existing.items() <= expected.items(), "Existing asset changed or unrecognized")
        if not upload:
            print("Local check passed. No changes made to GitHub.")
            return
        if existing is None:
            file = stage_dir / "notes.md"
            file.write_text(notes)
            subprocess.run(["gh", "release", "create", tag, "--repo", REPO, "--draft", "--verify-tag",
                            "--title", f"StayOn {meta['version']}", "--notes-file", file], check=True)
            existing = remote_draft(tag, notes)
            require(existing == {}, "New draft not found or already populated")
        missing = [path for path in staged if path.name not in existing]
        if missing:
            subprocess.run(["gh", "release", "upload", tag, *missing, "--repo", REPO], check=True)
        require(remote_draft(tag, notes) == expected, "Draft files incomplete or SHA-256 mismatch")
        print(f"Draft verified: https://github.com/{REPO}/releases/edit/{tag} · publication remains disabled")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", help="Archive directory or tag with --preflight")
    parser.add_argument("run", type=int)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--preflight", action="store_true", help="Check tagged regression before signing")
    mode.add_argument("--draft", action="store_true", help="Create or resume a draft on GitHub")
    args = parser.parse_args()
    if args.preflight:
        commit = tagged_commit(args.target)
        check_run(args.target, commit, args.run)
        print(f"Verified regression for {args.target} at {commit}")
        return
    stage(Path(args.target).resolve(), args.run, args.draft)


if __name__ == "__main__":
    try:
        main()
    except (OSError, KeyError, TypeError, ValueError, subprocess.CalledProcessError) as error:
        sys.exit(f"Release blocked: {error}")
