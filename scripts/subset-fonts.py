"""Rebuild the bundled Latin fonts with fonttools==4.69.1."""
from pathlib import Path
from xml.etree import ElementTree

from fontTools import subset
from fontTools.ttLib import TTFont

scripts = Path(__file__).resolve().parent
res = scripts.parent / "app/src/main/res"
strings = ElementTree.parse(res / "values/strings.xml")
text = "".join(strings.getroot().itertext()) + "0123456789"
required = {ord(c) for c in text if c.isprintable() or c == "\u00ad"}
# Keep Latin, combining marks, punctuation, currency and all supported decimal digits.
for source, family, name in [
    ("source_sans_3", "Source Sans 3", "StayOn Sans"),
    ("newsreader", "Newsreader", "StayOn Serif"),
    ("ibm_plex_mono", "IBM Plex Mono", "StayOn Mono"),
]:
    font = TTFont(scripts / "fonts" / f"{source}.ttf", recalcTimestamp=False)
    cmap = font.getBestCmap()
    options = subset.Options()
    options.name_IDs = ["*"]
    options.layout_features = ["*"]
    builder = subset.Subsetter(options)
    builder.populate(unicodes=required | {
        c for c in cmap if c <= 0x017F or 0x0300 <= c <= 0x036F or 0x2000 <= c <= 0x206F
        or 0x20A0 <= c <= 0x20CF or chr(c).isdecimal()
    })
    builder.subset(font)
    # Rename family, PostScript names and variable instances, retaining OFL notices.
    for record in font["name"].names:
        if record.nameID in (0, 7, 13, 14):
            continue
        value = record.toUnicode().replace(family, name)
        value = value.replace(family.replace(" ", ""), name.replace(" ", ""))
        if record.nameID in (6, 25) or (record.nameID >= 256 and "StayOn" in value):
            value = value.replace(" ", "")
        record.string = value.encode(record.getEncoding())
    target = res / "font" / (name.lower().replace(" ", "_") + ".ttf")
    font.save(target)
    result = TTFont(target)
    missing = required - result.getBestCmap().keys()
    if missing:
        raise ValueError(f"{target}: missing characters {missing}")
