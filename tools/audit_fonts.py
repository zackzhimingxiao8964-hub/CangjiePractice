"""Offline OpenType coverage and regional shaping check for the bundled fonts.

Install the optional dependency from requirements-font-audit.txt. This check
measures font outlines and shaping. It cannot judge calligraphic correctness.
"""
import argparse
from collections import Counter
from contextlib import closing
import hashlib
import json
from pathlib import Path
import sqlite3
import tempfile

import uharfbuzz as hb

from blocks import HAN_RANGES, is_han
from commercial_data import BUNDLE, unpack

ROOT = Path(__file__).resolve().parents[1]
FONTS = ("NotoSansCJKhk-Regular.otf", "plangothic_p1.ttf", "plangothic_p2.ttf")
SAMPLES = [ord(ch) for ch in "倉頡練習骨直花龍㗎𠮷𨋢"] + [
    0x4DBF, 0x9FFF, 0xFAD9, 0x20000, 0x2B81E, 0x2EE5D, 0x2FA1D, 0x30000, 0x31350, 0x323B0, 0x33479,
]


def face(cp):
    """Mirrors HanFace.forCodePoint, also tested against the packaged JVM resources."""
    if (0x4DB6 <= cp <= 0x4DBF or 0x9FF0 <= cp <= 0x9FFF or 0xFA70 <= cp <= 0xFAD9
            or 0x2FFC <= cp <= 0x2FFF or cp in (0x31E4, 0x31E5, 0x31EF) or 0x20000 <= cp <= 0x2FA1D):
        return 1
    if 0x30000 <= cp <= 0x33479 or 0x1D372 <= cp <= 0x1D376:
        return 2
    return 0


def shape(font, cp, language):
    buf = hb.Buffer()
    buf.add_str(chr(cp))
    buf.guess_segment_properties()
    buf.language = language
    hb.shape(font, buf)
    return [entry.codepoint for entry in buf.glyph_infos]


def visible(font, glyph):
    bounds = font.get_glyph_extents(glyph) if glyph else None
    return bool(bounds and bounds.width and bounds.height)


def audit():
    manifest = dict(line.split("=", 1) for line in (ROOT / "gradle/assets.properties").read_text().splitlines()
                    if "=" in line and not line.startswith("#"))
    fonts = []
    for name in FONTS:
        raw = (BUNDLE.parent / "fonts" / name).read_bytes()
        if hashlib.sha256(raw).hexdigest() != manifest["fonts/" + name]:
            raise ValueError("Unrecognized font " + name)
        fonts.append(hb.Font(hb.Face(raw)))

    counts = Counter()
    for first, last in HAN_RANGES:
        for cp in range(first, last + 1):
            idx = face(cp)
            font = fonts[idx]
            if not visible(font, font.get_nominal_glyph(cp)):
                raise ValueError(f"Missing or empty glyph U+{cp:04X} in {FONTS[idx]}")
            counts[FONTS[idx]] += 1
    sample = {}
    for cp in SAMPLES:
        font = fonts[face(cp)]
        regional = {tag: shape(font, cp, tag) for tag in ["zh-Hant-HK", "zh-Hant-TW"]}
        if not all(len(gids) == 1 and visible(font, gids[0]) for gids in regional.values()):
            raise ValueError(f"Failed shaping U+{cp:04X}")
        if chr(cp) in "骨直花龍" and len({ids[0] for ids in regional.values()}) != 2:
            raise ValueError(f"Missing regional alternate U+{cp:04X}")
        sample[f"U+{cp:04X}"] = {"character": chr(cp), "font": FONTS[face(cp)], "glyph_ids": regional}

    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / "data.db"
        unpack(BUNDLE, path)
        with closing(sqlite3.connect(path)) as conn:
            symbols = [cp for cp, in conn.execute("SELECT cp FROM chars ORDER BY cp") if not is_han(cp)]
    fallback = [f"U+{cp:04X}" for cp in symbols if not fonts[face(cp)].get_nominal_glyph(cp)]
    return {"unicode_version": "18.0.0", "uharfbuzz": hb.__version__, "nonempty_han": sum(counts.values()),
            "by_font": counts, "other_symbols": len(symbols), "system_fallback_symbols": fallback,
            "sample_shapes": sample}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    report = json.dumps(audit(), ensure_ascii=False, indent=2) + "\n"
    if args.report:
        args.report.write_text(report, encoding="utf-8", newline="\n")
    else:
        print(report, end="")
