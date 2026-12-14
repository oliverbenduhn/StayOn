#!/usr/bin/env python3
"""Check shipped and staged translations, including plurals not covered by lint."""
from collections import Counter
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def messages(directory):
    entries = {}
    for file in directory.glob("*.xml"):
        for node in ET.parse(file).getroot():
            if node.tag not in ("string", "plurals") or node.get("translatable") == "false":
                continue
            key = node.tag, node.attrib["name"]
            forms = node if node.tag == "plurals" else [node]
            entries[key] = {form.get("quantity"): "".join(form.itertext()).strip() for form in forms}
    return entries


def placeholders(text):
    return Counter(re.findall(r"%(?:\d+\$)?[a-zA-Z]", text.replace("%%", "")))


def check():
    source = messages(RES / "values")
    languages = {node.attrib[ANDROID + "name"] for node in ET.parse(RES / "xml/locales_config.xml").getroot()}
    for missing in {"en", "de"} - languages:
        yield f"{missing}: required language not offered"
    pending = {"es", "fr", "it", "pt-BR"} - languages
    drafts = ROOT / "translations"
    for language in languages | pending:
        directory = "values" if language == "en" else "values-" + language.replace("-", "-r")
        if language in pending and (RES / directory).exists():
            yield f"{language}: unapproved translation in app resources"
        if language in languages and (drafts / directory).exists():
            yield f"{language}: offered while still in review"
        translated = messages((drafts if language in pending else RES) / directory)
        for key in translated.keys() ^ source.keys():
            yield f"{language}: inconsistent keys {key}"
        for key in translated.keys() & source.keys():
            forms = translated[key]
            if key[0] == "plurals" and not {"one", "other"} <= forms.keys():
                yield f"{language}: missing plural form for {key}"
            for quantity, text in forms.items():
                reference = source[key].get(quantity) or source[key].get("other", "")
                if not text or placeholders(text) != placeholders(reference):
                    yield f"{language}: empty translation or incorrect placeholders for {key} {quantity}"


if __name__ == "__main__":
    errors = sorted(check())
    if errors:
        sys.exit("\n".join(errors))
