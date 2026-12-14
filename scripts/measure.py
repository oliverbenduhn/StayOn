#!/usr/bin/env python3
"""Measure a pre-installed candidate without resetting app data. See docs/acceptance.md."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import time

APP = "de.obxy.stayon"
ACTIVITY = APP + "/.SettingsActivity"
TILE = APP + "/.StayOnTileService"


def match(pattern, data):
    found = re.search(pattern, data)
    if not found:
        raise SystemExit(f"Missing Android output for {pattern}")
    return found[1]


def wait(probe, reason):
    for _ in range(20):
        if probe():
            return
        time.sleep(0.3)
    raise SystemExit(reason)


def measure(serial, apk):
    def shell(*args):
        return subprocess.check_output(["adb", "-s", serial, "shell", *args],
                                       timeout=40, text=True).strip()

    def installed():
        base = match(r"^package:(/data/app/[^\s]+\.apk)$", shell("pm", "path", APP))
        if shell("sha256sum", base).split()[0] != digest:
            raise SystemExit("Installed APK differs from candidate")

    def held():
        power = shell("dumpsys", "power")
        match(r"Wake Locks: size=(\d+)", power)
        return bool(re.search(r"SCREEN_\w+\s+'StayOn:Display'", power))

    def toggle(active):
        shell("cmd", "statusbar", "expand-settings")
        try:
            def bound():
                dump = shell("dumpsys", "activity", "services", TILE)
                return TILE in dump and "received=true hasBound=true" in dump
            wait(bound, "Tile not bound. Check Quick Settings.")
            if held() == active:
                raise SystemExit("Session state changed during measurement")
            shell("cmd", "statusbar", "click-tile", TILE)
            wait(lambda: held() == active, "Tile toggle failed. Check StayOn manually.")
        finally:
            shell("cmd", "statusbar", "collapse")
            time.sleep(0.6)

    def launch():
        out = shell("am", "start", "-S", "-W", "-n", ACTIVITY)
        if "LaunchState: COLD" not in out or "Status: ok" not in out:
            raise SystemExit("Cold start not confirmed")
        return int(match(r"TotalTime:\s*(\d+)", out))

    def pss(active):
        samples = []
        for _ in range(3):
            time.sleep(0.6)
            if held() != active or not re.search(r"Resumed.*" + re.escape(ACTIVITY),
                                                 shell("dumpsys", "activity", "activities")):
                raise SystemExit("Expected visible settings with correct session state")
            samples.append(int(match(r"TOTAL PSS:\s*(\d+)", shell("dumpsys", "meminfo", APP))))
        return samples

    def cpu():
        shell("input", "keyevent", "HOME")
        time.sleep(1)
        pid = str(int(shell("pidof", APP)))
        hz = int(shell("getconf", "CLK_TCK"))

        def ticks():
            stat = shell("cat", f"/proc/{pid}/stat").split()
            return int(stat[13]) + int(stat[14])

        samples = []
        start, prev = time.monotonic(), ticks()
        for _ in range(3):
            time.sleep(2)
            current, now = ticks(), time.monotonic()
            samples.append(round(100 * (current - prev) / hz / (now - start), 2))
            start, prev = now, current
        return samples

    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    installed()
    if held():
        raise SystemExit("End the existing session first")
    result = dict(sha256=digest, model=shell("getprop", "ro.product.model"),
                  android=shell("getprop", "ro.build.version.release"),
                  emulator=shell("getprop", "ro.kernel.qemu") == "1",
                  build=shell("getprop", "ro.build.id"),
                  settings={key: shell("settings", "get", table, key) for table, key in [
                      ("system", "font_scale"), ("system", "screen_off_timeout"),
                      ("system", "screen_brightness_mode"), ("system", "screen_brightness"),
                      ("system", "haptic_feedback_enabled"), ("global", "low_power")]})
    result["settings"]["stay_on"] = match(r"mStayOn=(\w+)", shell("dumpsys", "power"))
    result["warmup_ms"] = launch()
    runs = [[launch() for _ in range(5)]]
    if max(runs[0]) >= 250:
        runs.append([launch() for _ in range(5)])
    result["cold_ms"] = runs
    result["inactive_kib"] = pss(False)
    locks = [held()]
    try:
        toggle(True)
        locks.append(held())
        result["active_kib"] = pss(True)
        result["cpu_percent"] = cpu()
    finally:
        if held():
            toggle(False)
    locks.append(held())
    result["wake_lock"] = locks
    alarms = shell("dumpsys", "alarm")
    match(r"(Alarm\{)", alarms)
    result["alarm_after"] = bool(re.search(r"Alarm\{[^}\n]* " + re.escape(APP) + r"\}", alarms))
    jobs = shell("dumpsys", "jobscheduler", APP)
    registered = match(r"Registered \d+ jobs:([\s\S]*?)\n\s*\n", jobs)
    result["idle_jobs"] = "None." not in registered
    installed()
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("apk", type=Path)
    args = parser.parse_args()
    print(json.dumps(measure(args.serial, args.apk), indent=2))
