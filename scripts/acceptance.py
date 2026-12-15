#!/usr/bin/env python3
"""Generate and evaluate a candidate-specific acceptance record. See docs/acceptance.md."""
import argparse
import hashlib
import json
from pathlib import Path
import statistics
import sys

POINTS = {"Design": 20, "Bedienkomfort": 15, "Zuverlässigkeit": 20, "Erster Eindruck": 10,
          "Leistung und Energie": 10, "Barrierefreiheit": 5, "Internationalisierung": 5,
          "Gerätekompatibilität": 5, "Qualitätssicherung": 5, "Veröffentlichung und Dokumentation": 5}
REQUIRED = (
    "build jvm lint apk signature offline translations de en regression screenshots layout "
    "emulator-13 emulator-14 emulator-15 emulator-16 emulator-17 install update-1.1.3 "
    "pixel tile double-tap timeout lock timer delayed-alarm notification permission "
    "battery-saver process-death reboot cleanup idle-jobs cpu response memory "
    "haptics animation talkback keyboard switch-access reduced-feedback "
    "first-use owner-design license privacy documentation release-files"
).split()
OPTIONAL = ["physical-13", "SM-X200", "Xiaomi", "OnePlus", "Motorola", "Sony"]


def template(apk, version):
    empty = dict(status="open", device="", android="", evidence="", limitations="")
    return dict(version=version, sha256=hashlib.sha256(apk.read_bytes()).hexdigest(),
                design=None, first_use_seconds=[], findings=[],
                required={name: empty.copy() for name in REQUIRED},
                optional={name: empty.copy() for name in OPTIONAL})


def evidence(root, item):
    path = (root / item["evidence"]).resolve()
    if not (path.is_relative_to(root) and path.is_file() and path.stat().st_size):
        raise ValueError("Nachweis fehlt")
    return hashlib.sha256(path.read_bytes()).hexdigest()


def checks(root, form, errors):
    design = form.get("design")
    print(f"Persönliche Designnote {design if design is not None else 'offen'}/10")
    if type(design) not in (int, float) or not 9 <= design <= 10:
        errors.append("Persönliche Designnote fehlt oder liegt außerhalb von 9–10")
    times = form.get("first_use_seconds")
    deferred_first_use = form.get("version") == "2.0.0" and times == []
    if deferred_first_use:
        print("\nErstversuche mit Freiwilligen folgen nach der Veröffentlichung von 2.0.0.")
    elif not isinstance(times, list) or not times or not all(positive(t) for t in times):
        errors.append("Erstversuche fehlen")
    else:
        print(f"\nErstversuche in Sekunden {times} · Ziel ≤ 15 s")
        if max(times) > 15:
            print("Ziel verfehlt. Ursachen im Erstversuchsprotokoll prüfen.")
    for key, names, title in [("required", REQUIRED, "Pflichtprüfungen"),
                              ("optional", OPTIONAL, "Freiwillige Geräte und Lücken")]:
        print(f"\n## {title}\n")
        records = form.get(key, {})
        for name in dict.fromkeys(names + list(records)):
            item = records.get(name, {})
            status = item.get("status", "open")
            proof = "offen"
            device, android = item.get("device", "").strip(), item.get("android", "").strip()
            if key == "required" and name == "first-use" and status == "open" and deferred_first_use:
                print("- first-use · nach der Veröffentlichung vorgesehen")
                continue
            if key == "required" and status != "pass":
                errors.append(f"{name} · {status}")
            if status in ("pass", "fail"):
                try:
                    proof = evidence(root, item)
                except (KeyError, OSError, ValueError):
                    errors.append(f"{name} · Nachweis fehlt")
                if not device or not android:
                    errors.append(f"{name} · Geräteangaben fehlen")
                if name.startswith("emulator-") and android != name.split("-")[1]:
                    errors.append(f"{name} · Android-Version falsch")
                if name == "pixel" and (device, android) != ("Pixel 7 Pro", "17"):
                    errors.append("pixel · Pixel 7 Pro mit Android 17 erforderlich")
            elif status != "open":
                errors.append(f"{name} · ungültiges Ergebnis")
            print(f"- {name} · {status} · {device} {android} · {item.get('limitations', '')} · {proof}")
    print()


def positive(value):
    return type(value) in (float, int) and 0 < value < float("inf")


def score(root, findings, errors):
    points = POINTS.copy()
    seen = set()
    print("## Befunde und Bewertung (vorläufig bis zur vollständigen Abnahme)\n")
    for item in findings:
        key = item["id"].strip()
        if not key or key in seen:
            errors.append("Befund-ID fehlt oder ist doppelt")
            continue
        seen.add(key)
        area, severity = item["area"], item["severity"]
        if severity == "critical":
            errors.append(f"Kritischer Befund {key}")
        deduction = {"minor": 1, "major": 2, "critical": 0}[severity]
        if not item["reason"].strip():
            raise ValueError("Begründung fehlt")
        points[area] = max(0, points[area] - deduction)
        print(f"- {key} · {area} (−{deduction}) · {item['reason']} · {evidence(root, item)}")
    for area, value in points.items():
        print(f"- {area} {value}/{POINTS[area]}")
    total = sum(points.values())
    print(f"\n**{total}/100**")
    if total < 95:
        errors.append("Weniger als 95 Punkte")


def performance(size, metrics, errors):
    print("## Vergleich mit 1.1.3 auf dem Pixel 7 Pro\n")
    if metrics["model"] != "Pixel 7 Pro" or metrics["android"] != "17" or metrics["emulator"] is not False:
        errors.append("Physisches Pixel 7 Pro mit Android 17 fehlt")
    if not metrics["build"] or not metrics["settings"]:
        errors.append("Build oder Einstellungen fehlen")
    print(f"- Android {metrics['android']} · {metrics['model']} · {metrics['build']} (Basis CP4A.261205.008.B2)")
    print(f"- APK {size} Byte (Basis 412055 Byte) · Ziel < 1 MB", "verfehlt" if size >= 1000000 else "erreicht")
    if not 0 < size < 2000000:
        errors.append("APK leer oder mindestens 2 MB")
    runs = metrics["cold_ms"]
    if not 1 <= len(runs) <= 2:
        errors.append("Kaltstartreihe fehlt oder zu viele Reihen")
    for run in runs:
        if len(run) != 5 or not all(positive(t) for t in run):
            errors.append("Fünf bestätigte Kaltstarts pro Reihe erforderlich")
            continue
        median = statistics.median(run)
        print(f"- Kaltstart {run} · Median {median} ms (Basis 150 ms) · Ziel < 250 ms",
              "verfehlt" if median >= 250 else "erreicht")
        if max(run) >= 250 and len(runs) < 2:
            errors.append("Wiederholung der auffälligen Kaltstarts fehlt")
        if median >= 500:
            errors.append("Kaltstart mindestens 500 ms")
    for key, label, base in [("inactive_kib", "ohne", 80450), ("active_kib", "mit", 80670)]:
        samples = metrics[key]
        if len(samples) != 3 or not all(positive(x) for x in samples):
            errors.append("PSS-Stichproben fehlen")
            continue
        median = statistics.median(samples)
        print(f"- PSS {label} Sitzung · Median {median} KiB (Basis {base} KiB) · Ziel < 90 MiB",
              "verfehlt" if median >= 90 * 1024 else "erreicht")
        if max(samples) >= 90 * 1024:
            print("  Ursache untersuchen" if max(samples) >= 100 * 1024 else "  Einzelwerte nachprüfen")
    if (metrics["wake_lock"] != [False, True, False] or
            not all(type(value) is bool for value in metrics["wake_lock"]) or
            metrics["alarm_after"] is not False or metrics["idle_jobs"] is not False):
        errors.append("WakeLock, Alarm oder Hintergrundaufgaben prüfen")
    samples = metrics["cpu_percent"]
    if len(samples) < 3 or not all(type(x) in (float, int) and 0 <= x < float("inf") for x in samples):
        errors.append("CPU-Stichproben fehlen")
    print(f"- CPU im Hintergrund während der Sitzung (% eines Kerns) {samples}")
    print("- Kein Verbrauchswert für App oder Display. Sichtbare Reaktion < 100 ms technisch offen. "
          "Bediengefühl mit 1.1.3 (gut) qualitativ vergleichen.\n")


def report(apk, version, form_path, metrics_path):
    errors = []
    try:
        form = json.loads(form_path.read_text())
        root = form_path.resolve().parent
        print(f"# StayOn {version}\n")
        digest = hashlib.sha256(apk.read_bytes()).hexdigest()
        print(f"APK SHA-256 `{digest}`\n")
        checks(root, form, errors)
        score(root, form["findings"], errors)
        metrics = json.loads(metrics_path.read_text())
        if form["version"] != version or digest != form["sha256"] or digest != metrics["sha256"]:
            errors.append("Version oder SHA-256 stimmt nicht überein")
        performance(apk.stat().st_size, metrics, errors)
    except (OSError, KeyError, TypeError, ValueError, AttributeError) as problem:
        errors.append("Formular oder Messdaten unvollständig oder ungültig")
        print(problem, file=sys.stderr)
    print("\n## " + ("Freigabe gesperrt" if errors else "Freigabefähig"))
    for error in dict.fromkeys(errors):
        print(f"- {error}")
    return int(bool(errors))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=["template", "report"])
    parser.add_argument("apk", type=Path)
    parser.add_argument("version")
    parser.add_argument("form", nargs="?", type=Path)
    parser.add_argument("metrics", nargs="?", type=Path)
    args = parser.parse_args()
    if args.command == "template":
        print(json.dumps(template(args.apk, args.version), indent=2))
    else:
        raise SystemExit(report(args.apk, args.version, args.form, args.metrics))
