"""Offline release check for forward/reverse assignments and teaching splits."""
import argparse
import hashlib
from collections import Counter
from contextlib import closing
import json
from pathlib import Path
import re
import sqlite3
import tempfile

from blocks import block_of, is_han, HAN_RANGES
import code_tables
from build_split import SPLIT_PROFILE, is_comp

UNICODE_DATA_SHA256 = "0736451de439ae7baf1425136617da495e09ee5afbe6e394374db7009ea08950"


def assigned_ideographs(lines):
    """Read individual compatibility ideographs and the UCD First/Last ranges."""
    result = set()
    pending = None
    for line in lines:
        number, name, _ = line.split(";", 2)
        if name.startswith("CJK COMPATIBILITY IDEOGRAPH-"):
            result.add(int(number, 16))
        elif name.startswith("<CJK Ideograph"):
            label, kind = name.split(", ")
            cp = int(number, 16)
            if kind == "First>" and pending is None:
                pending = (label, cp)
            elif kind == "Last>" and pending and label == pending[0] and cp >= pending[1]:
                result.update(range(pending[1], cp + 1))
                pending = None
            else:
                raise ValueError(f"Inconsistent UCD range {name}")
    if pending:
        raise ValueError(f"Incomplete UCD range {pending[0]}")
    return result


def verify_unicode(source):
    raw = source.read_bytes()
    if hashlib.sha256(raw).hexdigest() != UNICODE_DATA_SHA256:
        raise ValueError("Expected UnicodeData.txt for Unicode 18.0.0")
    official = assigned_ideographs(raw.decode("utf-8").splitlines())
    coded = {cp for start, end in HAN_RANGES for cp in range(start, end + 1)}
    if official != coded:
        raise ValueError(f"Unexpected ideograph ranges at U+{min(official ^ coded):04X}")
    return {"unicode_version": "18.0.0", "unicode_data_sha256": UNICODE_DATA_SHA256,
            "unicode_assigned_han": len(official)}


PACKED = re.compile(r"(.)([1-5])([FHTDSEL])")
OPS = "⿰⿱⿲⿳⿴⿵⿶⿷⿸⿹⿺⿻"


def validate_parts(parts, code, gen, primary):
    """L denotes an inferred shape, so only its segment length is constrained."""
    pos = 0
    count = 0
    for match in PACKED.finditer(parts):
        if match.start() != count * 3:
            raise ValueError("Invalid packed component")
        comp, length, take = match.groups()
        piece = code[pos:pos + int(length)]
        if len(piece) != int(length):
            raise ValueError("Truncated segment")
        count += 1
        pos += int(length)
        if not is_comp(comp):
            raise ValueError(f"Invalid component {comp}")
        if take == "L":
            continue
        own = primary.get((gen, ord(comp)), "")
        if not own:
            raise ValueError(f"No primary code for {comp}")
        selected = {"F": own, "H": own[0] + own[-1], "T": own[:2] + own[-1],
                    "D": own[:2], "S": own[0], "E": own[-1]}[take]
        if selected != piece or len(selected) > len(own):
            raise ValueError(f"Invalid take {comp}/{take} {piece} from {own}")
    if not (2 <= count <= 5 and pos == len(code) and len(parts) == 3 * count):
        raise ValueError("Incomplete decomposition")


def audit(db):
    expected = set()
    primary = {}
    han = set()
    chars = set()
    for cp, cj3, cj5, p3, p5, tier, block in db.execute("SELECT cp,cj3,cj5,p3,p5,tier,blk FROM chars"):
        if block != block_of(cp) or (tier > 0) != is_han(cp):
            raise ValueError(f"Wrong Unicode block or practice tier U+{cp:X}")
        chars.add(cp)
        if tier > 0:
            han.add(cp)
        for gen, value, first in ((3, cj3, p3), (5, cj5, p5)):
            codes = code_tables.codes_for(cp, gen)
            if value != " ".join(codes) or (tier > 0 and not codes) or first != (codes[0] if codes else ""):
                raise ValueError(f"Table mismatch U+{cp:X} generation {gen}")
            primary[(gen, cp)] = first
            expected.update((gen, code, cp, int(i == 0)) for i, code in enumerate(codes))
    if {chr(cp) for cp in chars} != (code_tables.load()[3].keys() | code_tables.load()[5].keys()):
        raise ValueError("Incomplete code-point coverage")
    if han != {cp for start, end in HAN_RANGES for cp in range(start, end + 1)}:
        raise ValueError("Missing or unexpected Unicode 18 Han characters")
    reverse = Counter()
    for row in db.execute("SELECT gen,code,cp,pri FROM codes"):
        if row not in expected:
            raise ValueError(f"Duplicate or wrong reverse mapping {row!r}")
        expected.remove(row)
        reverse[row[0]] += 1
    if expected:
        raise ValueError(f"Missing reverse mapping {next(iter(expected))!r}")
    seen = set()
    splits = Counter()
    alternatives = Counter()
    for cp, gen, op, code, parts in db.execute("SELECT cp,gen,op,code,parts FROM split"):
        if op not in OPS or len(op) != 1 or gen not in (0, 3, 5):
            raise ValueError(f"Invalid split header U+{cp:X}")
        for g in ((3, 5) if gen == 0 else (gen,)):
            if (g, cp) in seen or code not in code_tables.codes_for(cp, g):
                raise ValueError(f"Conflicting or stale decomposition U+{cp:X} generation {g}")
            seen.add((g, cp))
            validate_parts(parts, code, g, primary)
            splits[g] += 1
            alternatives[g] += int(primary[(g, cp)] != code)
    metadata = dict(db.execute("SELECT k,v FROM meta"))
    if metadata.get("split_profile") != SPLIT_PROFILE or any(
            metadata.get(f"split{g}") != str(splits[g]) for g in (3, 5)):
        raise ValueError("Invalid teaching split metadata")
    return {"assigned_han": len(han), "reverse_rows": dict(reverse),
            "splits_by_generation": dict(splits), "alternate_splits": dict(alternatives),
            "local_cj3_extensions": ["U+2B81E"], "mismatches": 0}


if __name__ == "__main__":
    from commercial_data import BUNDLE, unpack
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, default=BUNDLE)
    parser.add_argument("--unicode-data", type=Path, help="Verify assigned ranges against UnicodeData.txt 18.0.0")
    args = parser.parse_args()
    ucd = verify_unicode(args.unicode_data) if args.unicode_data else {}
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / "data.db"
        unpack(args.input, path)
        with closing(sqlite3.connect(path)) as connection:
            print(json.dumps({**ucd, **audit(connection)}, indent=2))
