#!/usr/bin/env python3
"""Local release steps. Run at the repository root, never on a hosted runner."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET

APP = "de.obxy.stayon"
CERT = "65c992138383e49662f04ff0104147bb91bbd6dea8c727d756403388d0d0005e"
BASELINE = "95d74d1776738b007fa9bfc1b2b248b8b94113111de33e6c1d419ab1bf79fcde"
TOOLS = Path(os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"]) / "build-tools/36.0.0"


def output(*args):
    return subprocess.check_output(args, text=True).strip()


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def verify(apk, version):
    subprocess.run(["scripts/check-apk.sh", apk], check=True)
    certificates = output(TOOLS / "apksigner", "verify", "--print-certs", apk)
    if re.findall(r"Signer #\d+ certificate SHA-256 digest: (\w+)", certificates) != [CERT]:
        raise SystemExit("Unexpected signing certificate")
    metadata = output(TOOLS / "aapt2", "dump", "badging", apk)
    identity = re.match(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", metadata)
    if not identity or identity[1] != APP:
        raise SystemExit("Unexpected application ID")
    code = int(identity[2])
    if code <= 6:
        raise SystemExit("versionCode must exceed the published 1.1.3 code (6)")
    if identity[3] != version or not re.fullmatch(r"\d+\.\d+\.\d+", version):
        raise SystemExit("Unexpected versionName")
    digest = sha256(apk)
    print(f"{digest}  {apk.name}")
    return {"version": version, "versionCode": code, "applicationId": APP,
            "sha256": digest, "certificate": CERT}


def build(commit, version, destination):
    if commit != output("git", "rev-parse", "HEAD") or output("git", "status", "--porcelain"):
        raise SystemExit("Expected a clean checkout of the reviewed commit")
    if os.getenv("CI") or not re.fullmatch(r"\d+\.\d+\.\d+", version):
        raise SystemExit("Local builds only, with an explicit X.Y.Z version")
    if destination.exists():
        raise SystemExit("Use a new archive directory")
    keys = Path(os.environ.get("STAYON_SIGNING_DIR", "~/.local/share/stayon-signing")).expanduser()
    if keys.resolve().is_relative_to(Path.cwd()):
        raise SystemExit("Keep the signing credentials outside the checkout")
    with tempfile.TemporaryDirectory() as work:
        source = Path(work) / "source"
        # Exclude ignored files and previous build outputs.
        subprocess.run(["git", "clone", "--quiet", "--no-checkout", ".", source], check=True)
        subprocess.run(["git", "checkout", "--quiet", "--detach", commit], cwd=source, check=True)
        subprocess.run(["./gradlew", "--max-workers=2", ":app:assembleRelease"], cwd=source, check=True)
        outputs = source / "app/build/outputs"
        unsigned = outputs / "apk/release/app-release-unsigned.apk"
        subprocess.run([TOOLS / "zipalign", "-c", "4", unsigned], check=True)
        apk = Path(work) / f"StayOn-{version}.apk"
        subprocess.run([TOOLS / "apksigner", "sign", "--ks", keys / "release.p12",
                        "--ks-pass", f"file:{keys / 'password'}", "--out", apk, unsigned], check=True)
        metadata = verify(apk, version)
        destination.mkdir(mode=0o700, parents=True)
        shutil.copyfile(apk, destination / apk.name)
        shutil.copyfile(outputs / "mapping/release/mapping.txt", destination / "mapping.txt")
        (destination / (apk.name + ".sha256")).write_text(f"{metadata['sha256']}  {apk.name}\n")
        metadata.update(commit=commit, mappingSha256=sha256(destination / "mapping.txt"),
                        buildTools=TOOLS.name, gradle=output("./gradlew", "--version"))
        (destination / "provenance.json").write_text(json.dumps(metadata, indent=2) + "\n")


def update(baseline, apk, version, serial):
    if not re.fullmatch(r"emulator-\d+", serial):
        raise SystemExit("Use a dedicated emulator")
    metadata = verify(apk, version)
    if sha256(baseline) != BASELINE:
        raise SystemExit("Expected the public StayOn 1.1.3 APK")

    def adb(*args):
        return output("adb", "-s", serial, *args)

    def shell(*args):
        return adb("shell", *args)

    if shell("getprop", "ro.kernel.qemu") != "1" or shell("pm", "list", "packages", "-u", APP):
        raise SystemExit("Use an empty dedicated emulator without any StayOn installation")

    def launch():
        shell("input", "keyevent", "WAKEUP")
        shell("wm", "dismiss-keyguard")
        shell("am", "start", "-W", "-f", "0x10008000", "-n", APP + "/.SettingsActivity")

    def tree():
        shell("uiautomator", "dump", "/data/local/tmp/stayon-ui.xml")
        return ET.fromstring(shell("cat", "/data/local/tmp/stayon-ui.xml"))

    def check(control, checked, tap=False):
        for _ in range(10):
            root = tree()
            for node in root.iter("node"):
                if node.get("package") != APP:
                    continue
                if control == "duration":
                    if node.get("class") != "android.widget.RadioButton":
                        continue
                    label = node.get("text", "")
                    if not (label.startswith("30 ") if tap or checked else label in ("Unlimited", "Unbegrenzt")):
                        continue
                elif node.get("resource-id") != APP + ":id/" + control:
                    continue
                if node.get("checked") != str(checked if control != "duration" else not tap).lower():
                    raise SystemExit(f"Unexpected selection for {control}")
                x, y, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                if tap:
                    shell("input", "tap", str((x + right) // 2), str((y + bottom) // 2))
                return
            scroll = root.find(f".//node[@resource-id='{APP}:id/settings_content']")
            if scroll is None:
                raise SystemExit("StayOn settings not visible")
            left, top, right, bottom = map(int, re.findall(r"\d+", scroll.get("bounds")))
            x = str((left + right) // 2)
            step = (bottom - top) // 4
            shell("input", "swipe", x, str(bottom - step), x, str(top + step), "500")
        raise SystemExit(f"Missing control {control}")

    def check_preferences(changed=False, tap=False):
        launch()
        check("duration", changed, tap)
        check("stop_on_screen_off", not changed, tap)
        check("notification_action", not changed, tap)

    def await_session(active):
        for _ in range(30):
            locks = shell("dumpsys", "power")
            if bool(re.search(r"SCREEN_\w+\s+'StayOn:Display'", locks)) == active:
                return
            time.sleep(0.3)
        raise SystemExit(f"Expected StayOn WakeLock held={active}")

    tile = APP + "/.StayOnTileService"

    def toggle_tile(active):
        # Android rebinds the tile when Quick Settings open after the package update.
        shell("cmd", "statusbar", "expand-settings")
        try:
            for _ in range(30):
                state = shell("dumpsys", "activity", "services", tile)
                if tile in state and "received=true hasBound=true" in state:
                    break
                time.sleep(0.3)
            else:
                raise SystemExit("Quick Settings did not bind the StayOn tile")
            shell("cmd", "statusbar", "click-tile", tile)
            await_session(active)
        finally:
            shell("cmd", "statusbar", "collapse")

    print(adb("install", apk))
    check_preferences()
    await_session(False)
    print(adb("uninstall", APP))
    print(adb("install", baseline))
    check_preferences(tap=True)
    check_preferences(changed=True)
    shell("cmd", "statusbar", "add-tile", tile)
    toggle_tile(True)
    print(adb("install", "-r", apk))
    if f"versionCode={metadata['versionCode']} " not in shell("dumpsys", "package", APP):
        raise SystemExit("Wrong version after upgrade")
    check_preferences(changed=True)
    await_session(False)
    toggle_tile(True)
    toggle_tile(False)
    shell("rm", "-f", "/data/local/tmp/stayon-ui.xml")
    print(f"PASS fresh install, 1.1.3 upgrade, preferences, tile and WakeLock on {serial} {metadata['sha256']}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(required=True)
    command = commands.add_parser("verify")
    command.add_argument("apk", type=Path)
    command.add_argument("version")
    command.set_defaults(run=verify)
    command = commands.add_parser("build")
    command.add_argument("commit")
    command.add_argument("version")
    command.add_argument("destination", type=Path)
    command.set_defaults(run=build)
    command = commands.add_parser("update")
    command.add_argument("baseline", type=Path)
    command.add_argument("apk", type=Path)
    command.add_argument("version")
    command.add_argument("serial")
    command.set_defaults(run=update)
    options = vars(parser.parse_args())
    options.pop("run")(**options)
