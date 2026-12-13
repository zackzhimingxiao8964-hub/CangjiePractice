"""Pinned CJ3/5 inputs for both a complete build and in-place schema upgrades.

The raw tables retain the upstream ordering and line endings. Input methods can
assign quite different keys to a compatibility form and its unified equivalent.
Do not NFC/NFKC-normalize the keys or derive CJ3 codes from CJ5.
"""
from collections import defaultdict
from functools import lru_cache
import hashlib
import json
from pathlib import Path
import re

import cangjie_aliases

DATA = Path(__file__).resolve().parents[1] / "third_party/data/cangjie"
CODE = re.compile("[a-z]{1,6}")
# Retain the prior tutorial's answer where a new, equally short regional variant
# would otherwise reorder it. 𡬯 has HXDI [TJ], HLDI [G]. Both are accepted.
PREFERRED_5 = {"𡬯": "hxdi", "𮩎": "osmgk"}
# Only CJ5 explicitly lists U+2B81E. Preserve the legacy CJ3 extension as such.
LOCAL_3 = {chr(0x2B81E): "ano"}


def read_table(name):
    raw = (DATA / name).read_bytes()
    if hashlib.sha256(raw).hexdigest() != json.loads((DATA / "manifest.json").read_bytes())[name]["sha256"]:
        raise ValueError(f"Unexpected code table digest for {name}")
    return raw.decode("utf-8-sig").splitlines()


def ordered(entries, preferred=None):
    """Prefer an official marker, a shape code, then a shorter code."""
    if preferred and preferred not in entries:
        raise ValueError(f"Retired preferred code {preferred}")
    return sorted(entries, key=lambda c: (
        c != preferred, "O" not in entries[c], c.startswith("x") and len(c) > 1, len(c), c
    ))


@lru_cache(maxsize=1)
def load():
    three, five = defaultdict(dict), defaultdict(dict)
    for filename in ("cj3.txt", "cj3_supplement.txt"):
        for line in read_table(filename):
            fields = line.split()
            if len(fields) >= 2 and CODE.fullmatch(fields[0]) and len(fields[1]) == 1:
                three[fields[1]][fields[0]] = ""
    for char, code in LOCAL_3.items():
        if not three.get(char):
            three[char][code] = ""
    for line in read_table("Cangjie5.txt"):
        fields = line.split("\t")
        if len(fields) >= 2 and len(fields[0]) == 1 and CODE.fullmatch(fields[1]):
            five[fields[0]].setdefault(fields[1], fields[2] if len(fields) > 2 else "")
    special = {tuple(line.split()) for line in read_table("cj3-special.txt")}
    for char, primary, alias in cangjie_aliases.ALIASES:
        if primary not in three[char] or (alias, char) not in special:
            raise ValueError(f"Unverified compatibility code for {char}")
    return {3: {char: tuple(ordered(cs)) for char, cs in three.items()},
            5: {char: tuple(ordered(cs, PREFERRED_5.get(char))) for char, cs in five.items()}}


def codes_for(cp, gen):
    char = chr(cp)
    codes = load()[gen].get(char, ())
    if gen == 3 and char in ("捏", "撐"):
        return codes + tuple(alias for c, _, alias in cangjie_aliases.ALIASES if c == char and alias not in codes)
    return codes


def synchronize(db):
    """Replace changed code lists and rebuild their reverse rows in one transaction."""
    tables = load()
    current = db.execute("SELECT cp,cj3,cj5,p3,p5 FROM chars ORDER BY cp").fetchall()
    present = {chr(row[0]) for row in current}
    missing = (tables[3].keys() | tables[5].keys()) - present
    if missing:
        raise ValueError(f"{len(missing)} new code points require a full metadata rebuild")
    changes = {3: [], 5: []}
    for cp, old3, old5, p3, p5 in current:
        for gen, old, primary in ((3, old3, p3), (5, old5, p5)):
            codes = codes_for(cp, gen)
            new = " ".join(codes)
            if new == old and (codes[0] if codes else "") == primary:
                continue
            if primary and (not codes or primary != codes[0]):
                raise ValueError(f"Primary code changed at U+{cp:X}, regenerate and review splits")
            changes[gen].append({"cp": f"U+{cp:04X}", "char": chr(cp), "before": old, "after": new})
            db.execute(f"UPDATE chars SET cj{gen}=?,p{gen}=? WHERE cp=?", (new, codes[0] if codes else "", cp))
    if any(changes.values()):
        # No (gen, cp) index. A single deterministic pass avoids 1,400 table scans.
        db.execute("DELETE FROM codes")
        db.executemany("INSERT INTO codes(gen,code,cp,pri) VALUES(?,?,?,?)", (
            (gen, code, cp, int(i == 0)) for cp, *_ in current for gen in (3, 5)
            for i, code in enumerate(codes_for(cp, gen))))
    cangjie_aliases.apply(db)
    metadata = {
        "src_cj3": "Arthurmcarthur/Cangjie3-Plus@26a3e71 (cj3 + cj3_supplement)",
        "src_cj5": "Jackchows/Cangjie5@c9b64e7",
        "cj3_local": "U+2B81E ANO (legacy extension, not in upstream CJ3)",
        "cj3_chars": str(len(tables[3])), "cj5_chars": str(len(tables[5])),
    }
    db.executemany(
        "INSERT INTO meta VALUES(?,?) ON CONFLICT(k) DO UPDATE SET v=excluded.v WHERE meta.v<>excluded.v",
        sorted(metadata.items()))
    return {str(gen): {"changed_characters": len(items),
                       "added_codes": sum(len(set(i["after"].split()) - set(i["before"].split())) for i in items),
                       "removed_codes": sum(len(set(i["before"].split()) - set(i["after"].split())) for i in items),
                       "rows": items if gen == 5 else []}
            for gen, items in changes.items()}
