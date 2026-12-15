#!/usr/bin/env python3
"""Small, testable policy decisions for the Android workflow."""
import json
import os
import re
import sys
import subprocess
from pathlib import Path
import xml.etree.ElementTree as ET


def plan(event, ref):
    if event in {"schedule", "workflow_dispatch", "watch"} or re.fullmatch(r"refs/tags/v[0-9]+\.[0-9]+\.[0-9]+", ref):
        # sdkmanager --list --channel=0 can include previews, extensions and minor releases.
        platforms = re.findall(r"^\s*platforms;android-(\d+)(?:\.0)?\s+\|", sys.stdin.read(), re.M)
        if not platforms:
            raise SystemExit("No stable Android SDK found")
        latest = max(37, *map(int, platforms))
        scope = "watch" if event == "watch" and latest == 37 else "full"
        apis = list(range(33, latest + 1))
    else:
        scope, apis = "quick", [33, 37]
    print(f"scope={scope}")
    print(f"apis={json.dumps(apis)}")


def run(log, *command):
    transient = re.compile(
        r"connection (reset|timed out)|temporary failure in name resolution|read timed out|"
        r"unknownhostexception|(?:HTTP|received)(?: status code)?[ :]+(?:429|50[0234])\b|"
        r"MavenArtifactFetcher\.java:|cmd: Failure calling service .*: Broken pipe|"
        r"^Error with service '(?:power|alarm|statusbar)' while dumping: DEAD_OBJECT\b|"
        r"^(?:cmd: )?Can't find service: (?:power|alarm|statusbar)\s*$|"
        r"device offline|emulator boot timeout|gradle build daemon disappeared", re.I)
    # An error from the cleanup trap must not turn a failed assertion into a retry.
    assertion = re.compile(r"AssertionError|^FAIL |^FAILURES!|failed assertion", re.I)
    # Hosted Ubuntu runners set ANDROID_HOME but omit the command-line tools from PATH.
    if sdk := os.getenv("ANDROID_HOME"):
        os.environ["PATH"] = os.pathsep.join([f"{sdk}/cmdline-tools/latest/bin",
                                             f"{sdk}/platform-tools", os.environ["PATH"]])
    path = Path(log)
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w") as stream:
        for attempt in (1, 2):
            retry = failed_check = False
            stream.write(f"Attempt {attempt}\n")
            with subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                  text=True, errors="replace") as process:
                for line in process.stdout:
                    print(line, end="", flush=True)
                    stream.write(line)
                    retry |= bool(transient.search(line))
                    if assertion.search(line) and "MavenArtifactFetcher.java:" not in line:
                        failed_check = True
                code = process.wait()
            if code == 0:
                return
            if failed_check or not retry or attempt == 2:
                raise SystemExit(code)
            print("::warning::Technical failure. Retrying once.")


def summary(profile, result, log):
    host = profile == "host"
    version = re.search(r'versionName = .*getOrElse\("([^"]+)"\)', Path("app/build.gradle.kts").read_text())[1]
    device = "Pixel 5 · 720×1600 · 320 dpi" if profile == "37" else "Pixel 6"
    platform = "Ubuntu 24.04 · JVM / Robolectric" if host else f"Android {int(profile)-20} · API {profile} · {device} x86_64"
    print(f"## StayOn {version} · {platform}\n")
    print("| Prüffall | Ergebnis |\n|---|---|")
    status = {"success": "bestanden", "failure": "fehlgeschlagen"}.get(result, "ungeprüft")
    print(f"| {'Build, Lint, Übersetzungen, Tests und APK' if host else 'Emulatorlauf'} | {status} |")
    cases = {}
    if host:
        for report in sorted(Path("app/build/test-results/testDebugUnitTest").glob("TEST-*.xml")):
            for test in ET.parse(report).iter("testcase"):
                name = test.get("classname").split(".")[-1] + "." + test.get("name")
                cases[name] = ("ungeprüft" if test.find("skipped") is not None else
                               "fehlgeschlagen" if test.find("failure") is not None or test.find("error") is not None
                               else "bestanden")
    elif Path(log).exists():
        for line in Path(log).read_text().splitlines():
            if line == "Attempt 2":
                print("| Erster Versuch | Technische Störung, siehe Protokoll |")
                cases.clear()
            elif line.startswith(("RUN ", "PASS ", "FAIL ")):
                event, name = line.split(" ", 1)
                cases[name] = "bestanden" if event == "PASS" else "fehlgeschlagen"
    for name, state in cases.items():
        name = re.sub(r"[^\w .#=()\[\]-]", "", name)
        print(f"| {name} | {state} |")
    print("\nUmfang gemäß docs/regression.md. Fehlende Fälle sind ungeprüft. "
          "Manuelle Pflichtnachweise einschließlich Pixel 7 Pro und signiertem Update bleiben separat offen. "
          "Weitere physische Geräte sind freiwillig.")
    if result == "success" and not cases:
        raise SystemExit("Missing test results")


if __name__ == "__main__":
    {"plan": plan, "run": run, "summary": summary}[sys.argv[1]](*sys.argv[2:])
