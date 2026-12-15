"""Read-only weekly check. Dependabot prepares the monthly grouped changes."""
from pathlib import Path
import re
from urllib.request import urlopen
import xml.etree.ElementTree as ET


def version(value):
    return tuple(map(int, value.split(".")))


def latest(group, artifact):
    host = "https://dl.google.com/dl/android/maven2" if group.startswith(("androidx.", "com.android.")) else "https://repo.maven.apache.org/maven2"
    url = f"{host}/{group.replace('.', '/')}/{artifact}/maven-metadata.xml"
    with urlopen(url, timeout=20) as response:
        metadata = ET.parse(response)
    releases = metadata.findall(".//versions/version")
    return max((v.text for v in releases if re.fullmatch(r"[0-9]+(?:\.[0-9]+)*", v.text)), key=version)


build = Path("app/build.gradle.kts").read_text()
dependencies = set(re.findall(r'"([\w.]+):([\w.-]+):([\d.]+)"', build))
agp = re.search(r'id\("com.android.application"\) version "([\d.]+)"', build)
if not dependencies or not agp:
    raise SystemExit("Check the module dependency declarations")
dependencies.add(("com.android.tools.build", "gradle", agp[1]))
print("## Android dependencies\n")
for group, artifact, current in sorted(dependencies):
    available = latest(group, artifact)
    result = f"update to {available} available" if version(current) < version(available) else "current"
    print(f"- `{group}:{artifact}` {current} — {result}")
