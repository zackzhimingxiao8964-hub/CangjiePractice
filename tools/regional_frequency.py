"""Rebuild the offline HK/TW practice lists. Python 3.11+, standard library only.

Fetch the four pinned inputs with --fetch, or provide local copies in tools/data.
Neither the external workbooks nor this step is needed for the normal app build.
Source and method notes: docs/REGIONAL-FREQUENCY.md.
"""
from __future__ import annotations

import argparse
from collections import Counter
import gzip
import hashlib
from pathlib import Path
import sqlite3
import sys
from urllib.request import urlopen
from xml.etree import ElementTree as ET
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "tools/data"
TARGET = ROOT / "shared/src/jvmCommonMain/kotlin/com/cangjie/practice/data/RegionalFrequency.kt"
INPUTS = {
    "frequency-hk.csv": (
        "https://words.hk/faiman/analysis/existingwordcount.csv",
        "77eeab14d4cd2f0c09c681f66874bedfd231e17e44dde4501d159f0dc07ba7dc",
    ),
    "frequency-coct.xlsx": (
        "https://coct.naer.edu.tw/file/files/%E9%80%9A%E7%94%A8%E8%A9%9E%E9%A0%BB%E8%A1%A8"
        "%20-%20%E5%AE%9A%E7%A8%BF1141208.xlsx?download=true",
        "bfd3b73938e115ae39a44c5e11c97135c09939cf598157cb2fe0b33c4302de75",
    ),
    "frequency-moe.zip": (
        "https://language.moe.gov.tw/001/Upload/files/SITE_CONTENT/M0001/PRIMARY/download/shrest1.zip",
        "54859747504dacd60a51f1e4b8a6aaf5bc6c7f256545327a9367d413f4bfe1e7",
    ),
    "frequency-4808.ods": (
        "https://language.moe.gov.tw/uploads/files/17694982751710.ods",
        "e97e29ed2aa222bbfc12c18a6d96f0270440b1d73f64366d9ad22d7fe9012408",
    ),
}


def verify_inputs(fetch: bool) -> None:
    for name, (url, digest) in INPUTS.items():
        path = DATA / name
        if not path.exists() and fetch:
            with urlopen(url, timeout=90) as response:
                data = response.read()
            if hashlib.sha256(data).hexdigest() != digest:
                raise ValueError(f"{url} has changed. Review the new edition before updating its pin.")
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError(f"Expected {path} with SHA-256 {digest}. See --fetch and {url}")


def eligible() -> set[str]:
    db = sqlite3.connect(":memory:")
    try:
        db.deserialize(gzip.decompress((ROOT / "app/src/main/assets/cangjie.dbz").read_bytes()))
        # Require both CJ3 and CJ5. Don't reject 雲/云, 台, 里 etc. by collapsing
        # different uses of the same written form to a single conversion rule.
        return {chr(cp) for cp, in db.execute(
            "SELECT cp FROM chars WHERE tier>0 AND p3<>'' AND p5<>''"
        )}
    finally:
        db.close()


def hong_kong(han: set[str]) -> dict[str, int]:
    # words.hk counts substring matches without segmentation. A count for 香港
    # already contributes to both 香 and 港, so never add overlapping counts.
    singles, lower_bound = {}, Counter()
    rows = (DATA / "frequency-hk.csv").read_text(encoding="utf-8-sig").splitlines()
    for row in rows[1:]:
        word, value = row.rsplit(",", 1)
        for ch in word:
            if ch in han:
                if len(word) == 1:
                    singles[ch] = int(value)
                else:
                    lower_bound[ch] = max(lower_bound[ch], int(value))
    if len(rows) != 36_909 or len(singles) != 4_117:
        raise ValueError("Unexpected words.hk coverage")
    return dict(lower_bound) | singles


def taiwan(han: set[str]) -> Counter:
    # COCT: written and spoken counts per million words, given equal weight.
    # Exclude the separate news column. Count both copies in repeated words.
    counts = Counter()
    with ZipFile(DATA / "frequency-coct.xlsx") as z:
        strings = ["".join(e.itertext()) for e in ET.fromstring(z.read("xl/sharedStrings.xml"))]
        with z.open("xl/worksheets/sheet1.xml") as stream:
            row_count = 0
            for _, row in ET.iterparse(stream):
                if not row.tag.endswith("}row"):
                    continue
                cells = {e.get("r")[0]: e[0].text for e in row if len(e)}
                row.clear()
                if row_count == 0:
                    headings = [strings[int(cells[col])].replace("\n", "") for col in "BDG"]
                    if headings != ["詞", "書面語每百萬詞頻", "口語每百萬詞頻"]:
                        raise ValueError(f"Unexpected COCT headings {headings}")
                else:
                    word = strings[int(cells["B"])]
                    weight = float(cells["D"]) + float(cells["G"])
                    for ch in word:
                        if ch in han:
                            counts[ch] += weight
                row_count += 1
    if row_count != 163_702:
        raise ValueError("Unexpected COCT record count")
    return counts


def tw_school_counts() -> dict[str, int]:
    # Use the 常用字 column itself. Row A02149 displays 汨 but the adjacent
    # Unicode column points at 汩. See dict.variants.moe.edu.tw/dictView.jsp?ID=23423.
    with ZipFile(DATA / "frequency-4808.ods") as z:
        rows = ET.fromstring(z.read("content.xml")).findall(".//{*}table-row")
    common = {"".join(row[3].itertext()) for row in rows[1:4809]}
    if len(common) != 4808 or "汨" not in common:
        raise ValueError("Unexpected MOE character set")
    with ZipFile(DATA / "frequency-moe.zip") as z:
        dbf = z.read("SHREST1.DBF")
    size = int.from_bytes(dbf[4:8], "little")
    start = int.from_bytes(dbf[8:10], "little")
    step = int.from_bytes(dbf[10:12], "little")
    if (size, start, step) != (5021, 321, 52):
        raise ValueError("Unexpected SHREST1.DBF layout")
    totals = Counter()
    for offset in range(start, start + size * step, step):
        record = dbf[offset:offset+step]
        # DWORD and DPIWN only. Unmapped Big5 private codes cannot pass the
        # MOE 4,808-character membership check. Never emit replacement glyphs.
        char = record[7:9].decode("cp950", errors="replace")
        totals[char] += int(record[13:20])
    if sum(totals.values()) != 1_206_977:
        raise ValueError("School survey frequency checksum mismatch")
    return {ch: n for ch, n in totals.items() if ch in common}


def ranked(counts: dict) -> list[str]:
    return sorted(counts, key=lambda c: (-counts[c], c))


def positions(order: list[str]) -> dict[str, int]:
    return {ch: i for i, ch in enumerate(order, 1)}


def render(hk: str, tw: str, school: str) -> str:
    def const(name, chars):
        chunks = [chars[i:i+100] for i in range(0, len(chars), 100)]
        return f'    private const val {name} =\n' + ' +\n'.join(f'        "{s}"' for s in chunks)

    return """package com.cangjie.practice.data

// Generated by tools/regional_frequency.py. Method and credits in docs/REGIONAL-FREQUENCY.md.
// words.hk (public domain), 國家教育研究院《通用詞頻表》(CC BY, transformed),
// 教育部《國小學童常用字詞調查報告》統計及《常用國字標準字體表》收字參考。
object RegionalFrequency {
    private class Index(raw: String) {
        val chars = raw.practiceCharacters()
        val ranks = chars.withIndex().associate { (i, cp) -> cp to i + 1 }
    }

    private val hk by lazy { Index(HK) }
    private val tw by lazy { Index(TW) }
    private fun index(region: Region) = if (region == Region.HK) hk else tw

    /** Regional practice order, by Unicode code point (including 𨋢). */
    fun ranked(region: Region): List<Int> = index(region).chars

    /** 1..3000, or null outside this selection. Missing data does not mean rare. */
    fun rank(region: Region, cp: Int): Int? = index(region).ranks[cp]

    /** App-selected reference list. Cumulative recognition targets 1000, 1800, 2700. */
    val taiwanPrimary: List<Int> by lazy { TW_PRIMARY.practiceCharacters() }

""" + "\n\n".join([const("HK", hk), const("TW", tw), const("TW_PRIMARY", school)]) + "\n}\n"


def generate() -> str:
    han = eligible()
    hk, tw = hong_kong(han), taiwan(han)
    # Avoid ambiguous standalone vulgar prompts in the default learning pool.
    # Dictionary and broader, explicitly selected scopes are unaffected.
    hk_order = "".join(ch for ch in ranked(hk) if ch not in "屌撚鳩閪")[:3000]
    tw_order = ranked(tw)
    tw_rank = positions(tw_order)
    school = tw_school_counts()
    school_rank = positions(ranked(school))
    intersection = school.keys() & tw_rank.keys()
    primary = sorted(intersection, key=lambda ch: (3 * school_rank[ch] + tw_rank[ch], ch))
    tw_order = "".join(tw_order[:3000])
    primary = "".join(primary[:2700])
    if (len(set(hk_order)), len(set(tw_order)), len(set(primary))) != (3000, 3000, 2700):
        raise ValueError("Too few distinct eligible characters")
    for region, order, counts in (("HK", hk_order, hk), ("TW", tw_order, tw)):
        coverage = [sum(counts[c] for c in order[:n]) / sum(counts.values()) for n in (1000, 3000)]
        print(region, len(counts), f"weighted shares {coverage[0]:.2%}, {coverage[1]:.2%}")
    print("Shared first 1000:", len(set(hk_order[:1000]) & set(tw_order[:1000])))
    print("TW primary candidates:", len(intersection))
    return render(hk_order, tw_order, primary)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--fetch", action="store_true", help="download missing pinned files")
    parser.add_argument("--write", action="store_true", help="replace the generated Kotlin file")
    args = parser.parse_args()
    verify_inputs(args.fetch)
    output = generate()
    if args.write:
        TARGET.write_text(output, encoding="utf-8", newline="\n")
    elif TARGET.read_text(encoding="utf-8") != output:
        sys.exit("RegionalFrequency.kt differs. Inspect sources and rerun with --write.")
