#!/usr/bin/env python3
"""Render GitHub Pages from the same privacy notices used by Android."""
import html
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
output = root / "docs/privacy"
output.mkdir(parents=True, exist_ok=True)
for lang, suffix, filename, other, label in [
    ("en", "", "index.html", "de.html", "Deutsch"),
    ("de", "-de", "de.html", "index.html", "English"),
]:
    strings = ET.parse(root / f"app/src/main/res/values{suffix}/privacy.xml")
    title = html.escape(strings.findtext('string[@name="privacy"]'))
    notice = strings.findtext('string[@name="privacy_notice"]')
    contact = "github.com/oliverbenduhn/StayOn/issues"
    body = "\n".join(f"<p>{html.escape(paragraph)}</p>" for paragraph in notice.split(r"\n\n"))
    body = body.replace(contact, f'<a href="https://{contact}">{contact}</a>')
    (output / filename).write_text(f"""<!doctype html>
<html lang="{lang}">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>StayOn · {title}</title>
<style>
  body {{ margin: 3rem auto; padding: 0 1.25rem; max-width: 38rem; font: 1.1rem/1.6 system-ui;
         color: #0c214e; background: #edf3ff; overflow-wrap: anywhere }}
  a {{ color: #154aea }}
  @media (prefers-color-scheme: dark) {{
    body {{ background: #0d1528; color: #edf3ff }}
    a {{ color: #92baff }}
  }}
</style>
<main>
<a href="{other}">{label}</a>
<h1>StayOn · {title}</h1>
{body}
</main>
</html>
""", encoding="utf-8")
