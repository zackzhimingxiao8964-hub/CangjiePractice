#!/usr/bin/env python3
"""Check the 3rd/5th-generation vector table, optionally against local Wikibooks and Commons copies."""
from __future__ import annotations

import argparse
import hashlib
import json
import re
from pathlib import Path
from xml.etree import ElementTree

from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.recordingPen import RecordingPen
from fontTools.svgLib.path import parse_path

ROOT = Path(__file__).resolve().parents[1]
SOURCES = ROOT / "third_party/data/radicals"
DATA = ROOT / "shared/src/jvmCommonMain/kotlin/com/cangjie/practice/data"
EXTRA = {"e9": "Cjr5m-e1", "s11": "Cjr5m-s1"}
WIKI = "https://zh.wikibooks.org/zh-hant/倉頡輸入法/輔助字形"
VIEWBOX = (45, -33.8, 150, 150)


def check(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def name(glyph: str) -> str:
    return EXTRA.get(glyph, "Cjrm-" + glyph) + ".svg"


def wikibook_groups(page: Path) -> list[list[str]]:
    """Use only shape cells in rows with example images, excluding prose and footnotes."""
    groups = []
    for row in re.findall(r"<tr[^>]*>(.*?)</tr>", page.read_text(encoding="utf-8"), re.S):
        if "Cjem-" not in row:
            continue
        for cell in re.findall(r"<td\b[^>]*>(.*?)</td>", row, re.S):
            files = re.findall(r"/wiki/File:(Cjr5?m-[a-z]\d+\.svg)", cell)
            if files:
                groups.append(files)
                break
    return groups


def outline(data: str) -> tuple:
    pen = RecordingPen()
    parse_path(data, pen)
    return tuple(pen.value)


def source_outline(file: Path) -> tuple:
    svg = ElementTree.parse(file).getroot()
    check(tuple(map(float, svg.attrib["viewBox"].split())) == VIEWBOX, f"{file.name}: viewBox")
    check(all("transform" not in n.attrib for n in svg.iter()), f"{file.name}: unsupported transform")
    paths = [n.attrib["d"] for n in svg.iter() if n.tag.endswith("}path")]
    check(bool(paths), f"{file.name}: no paths")
    return outline(" ".join(paths))


def audit(page: Path | None, vectors: Path | None, complete: bool) -> dict:
    raw = (DATA / "AuxGlyphs.kt").read_text(encoding="utf-8")
    table = (DATA / "CangjieRadicals.kt").read_text(encoding="utf-8")
    items = re.findall(r'"([a-z]\d+)\|([^"]+)"', raw)
    paths = dict(items)
    groups = []
    fifth = set()
    for row in table.splitlines():
        if "AuxShape(listOf(" not in row:
            continue
        ids = re.findall(r'"([a-z]\d+)"', row.split("),", 1)[0])
        check(bool(ids), f"Group has no image: {row[:60]}")
        if "fifthOnly = true" in row:
            fifth.update(ids)
        groups.append(ids)
    ids = [g for group in groups for g in group]
    check(len(items) == len(paths) == len(ids) == len(set(ids)) == 217, "Missing or duplicate vector entry")
    check(set(ids) == set(paths) and len(groups) == 101 and fifth == set(EXTRA), "Wrong groups or generation")
    refs = set(re.findall(r"\{([a-z]\d+)\}", table))
    check(refs <= paths.keys(), f"Missing references: {sorted(refs - paths.keys())}")
    ordered = [[name(g) for g in group] for group in groups]
    manifest = None
    if vectors is not None and (vectors / "manifest.json").is_file():
        manifest = json.loads((vectors / "manifest.json").read_text(encoding="utf-8"))
        check(manifest["groups"] == ordered, "Archived Wikibooks group membership or order differs")
        check(set(manifest["files"]) == {name(g) for g in ids}, "Unexpected vector source list")
        check((manifest["author"], manifest["license"]) == ("Cangjie6", "CC0-1.0"), "Check author and license")
    if complete:
        check((page is not None or manifest is not None) and vectors is not None,
              "Complete comparison needs a grouping reference and vector sources")
    if page is not None:
        check(wikibook_groups(page) == ordered, "Wikibooks group membership or order differs")
    seen = {}
    missing = []
    matching = []
    for glyph in ids:
        data = paths[glyph]
        pen = BoundsPen(None)
        parse_path(data, pen)
        check(pen.bounds is not None, f"{glyph}: empty path")
        left, top, right, bottom = pen.bounds
        check(45 <= left < right <= 195 and -33.8 <= top < bottom <= 116.2, f"{glyph}: {pen.bounds}")
        drawing = outline(data)
        check(drawing not in seen, f"{glyph} duplicates {seen.get(drawing)}")
        seen[drawing] = glyph
        if vectors is None:
            continue
        source = vectors / name(glyph)
        if not source.exists():
            source = vectors / (glyph + ".svg")
        if not source.exists():
            missing.append(name(glyph))
            continue
        if manifest is not None:
            record = manifest["files"][name(glyph)]
            original = source.read_bytes()
            check(record["glyph"] == glyph, f"{glyph}: file mapping differs")
            check(hashlib.sha256(original).hexdigest() == record["sha256"], f"{glyph}: local hash differs")
            check(hashlib.sha1(original, usedforsecurity=False).hexdigest() == record["commons_sha1"],
                  f"{glyph}: Commons revision hash differs")
        check(source_outline(source) == drawing, f"{glyph}: source geometry differs")
        matching.append(name(glyph))
    if complete:
        check(not missing, f"Missing sources: {missing}")
    return {
        "third": {"groups": sum(not fifth.intersection(group) for group in groups), "vectors": len(ids) - len(fifth)},
        "fifth": {"groups": len(groups), "vectors": len(ids), "added": EXTRA},
        "distinct_nonempty_in_bounds": len(seen),
        "description_references_resolved": len(refs),
        "data_sha256": hashlib.sha256(raw.encode()).hexdigest(),
        "grouping_sha256": hashlib.sha256(table.encode()).hexdigest(),
        "wikibooks": WIKI, "wikibooks_group_order_checked": page is not None or manifest is not None,
        "wikibooks_reference": manifest["group_source"] if manifest else None,
        "commons_revision_hashes_checked": len(matching) if manifest else 0,
        "source_methods": {key: sum(f["method"] == key for f in manifest["files"].values())
                           for key in ("download", "reserialized")} if manifest else None,
        "commons": "https://commons.wikimedia.org/wiki/File:",
        "commons_matches": len(matching),
        "unchecked": missing if vectors is not None else "Source outlines not requested",
        "note": "Checks shape grouping and vector geometry, not an expert review of every written example."
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--wikibook", type=Path, help="Saved traditional Chinese Wikibooks HTML")
    parser.add_argument("--vectors", type=Path, default=SOURCES, help="Folder of Cjrm-*.svg / Cjr5m-*.svg")
    parser.add_argument("--require-complete", action="store_true")
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    result = json.dumps(audit(args.wikibook, args.vectors, args.require_complete), indent=2, ensure_ascii=False) + "\n"
    if args.report:
        args.report.write_text(result, encoding="utf-8", newline="\n")
    else:
        print(result, end="")
