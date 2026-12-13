"""Compare complete SQLite records independently of layout and rowids."""
import argparse
import hashlib
import itertools
import json
from pathlib import Path
import sqlite3
import tempfile
from contextlib import closing
from commercial_data import unpack, sha256

ORDER = {"chars":"cp", "meta":"k", "codes":"gen,code,cp,pri",
         "split":"cp,gen", "cw":"cp,r", "words":"w"}


def compare(left, right):
    result = {}
    for name, order in ORDER.items():
        sql = f"SELECT * FROM {name} ORDER BY {order}"
        diff, count, samples = 0, 0, []
        rows = left.execute(sql)
        other = right.execute(sql)
        columns = [r[0] for r in rows.description]
        if columns != [r[0] for r in other.description]:
            raise ValueError(f"Different column order in {name}")
        digest = hashlib.sha256()
        for a, b in itertools.zip_longest(rows, other):
            count += 1
            if a != b:
                diff += 1
                if len(samples) < 4:
                    if a is None or b is None:
                        samples.append("Different row counts")
                    else:
                        samples.append({"id": a[0], "changes": {
                            key: [x, y] for key,x,y in zip(columns, a, b) if x != y}})
            digest.update((json.dumps(a, ensure_ascii=False, separators=(",", ":"))+"\n").encode())
        result[name] = {"rows": count, "different_rows": diff, "logical_sha256": digest.hexdigest()}
        if diff:
            result[name]["examples"] = samples
    return result


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("first", type=Path)
    ap.add_argument("second", type=Path)
    ap.add_argument("--report", type=Path)
    args = ap.parse_args()
    if args.report and args.report.resolve() in {args.first.resolve(), args.second.resolve()}:
        ap.error("Report path cannot overwrite either database")
    with tempfile.TemporaryDirectory() as tmp:
        a, b = (Path(tmp) / name for name in ("a.db", "b.db"))
        unpack(args.first, a)
        unpack(args.second, b)
        with closing(sqlite3.connect(a)) as db1, closing(sqlite3.connect(b)) as db2:
            tables = compare(db1, db2)
    result = {"first_sha256": sha256(args.first), "second_sha256": sha256(args.second), "tables": tables}
    if args.report:
        args.report.write_text(json.dumps(result, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    print(json.dumps(result, ensure_ascii=False, indent=2))
    if any(t["different_rows"] for t in tables.values()):
        raise SystemExit(1)
